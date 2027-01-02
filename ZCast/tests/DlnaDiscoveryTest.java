package com.datapublicm.zcast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.sun.net.httpserver.HttpServer;

public class DlnaDiscoveryTest {
 static void check(boolean result,String message){if(!result)throw new AssertionError(message);}
 static String renderer(String id,String name,String path){return "<device><deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType><friendlyName>"+name+"</friendlyName><UDN>"+id+"</UDN><serviceList><service><serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType><controlURL>"+path+"</controlURL></service></serviceList></device>";}
 public static void main(String[] args)throws Exception{
  InetAddress ip=null;for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))for(InetAddress address:Collections.list(ni.getInetAddresses()))if(address instanceof Inet4Address&&address.isSiteLocalAddress()&&!address.isLoopbackAddress()){ip=address;break;}check(ip!=null,"Test requires a private IPv4");
  final InetAddress peer=ip;String host=peer.getHostAddress();
  HttpServer http=HttpServer.create(new InetSocketAddress(peer,0),0);int port=http.getAddress().getPort();String base="http://"+host+":"+port;
  String root="<root xmlns='urn:schemas-upnp-org:device-1-0'><URLBase>"+base+"/control/</URLBase><device><deviceType>urn:schemas-upnp-org:device:Basic:1</deviceType><friendlyName>Parent</friendlyName><deviceList>"+renderer("uuid:a","Smart TV","a")+renderer("uuid:b","Second TV","b")+"</deviceList></device></root>";
  http.createContext("/desc",e->{byte[] bytes=root.getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(200,bytes.length);try(OutputStream out=e.getResponseBody()){out.write(bytes);}});
  http.createContext("/bad",e->{byte[] bytes="<not-a-device/>".getBytes(StandardCharsets.UTF_8);e.sendResponseHeaders(200,bytes.length);try(OutputStream out=e.getResponseBody()){out.write(bytes);}});http.start();
  try(DatagramSocket receiver=new DatagramSocket(new InetSocketAddress(peer,0));DatagramSocket sender=new DatagramSocket(new InetSocketAddress(peer,0))){
   Thread mock=new Thread(()->{try{while(!receiver.isClosed()){byte[] b=new byte[4096];DatagramPacket req=new DatagramPacket(b,b.length);receiver.receive(req);String q=new String(b,0,req.getLength(),StandardCharsets.US_ASCII);if(!q.contains("ST: urn:schemas-upnp-org:service:AVTransport:1"))continue;for(String url:new String[]{base+"/desc",base+"/bad",base+"/desc","http://192.0.2.1/other"}){byte[] reply=("HTTP/1.1 200 OK\r\nLOCATION: "+url+"\r\n\r\n").getBytes(StandardCharsets.US_ASCII);receiver.send(new DatagramPacket(reply,reply.length,req.getSocketAddress()));}}}catch(IOException ignored){}});
   mock.setDaemon(true);mock.start();
   List<Dlna.Device> devices=Dlna.discover(sender,new InetSocketAddress(peer,receiver.getLocalPort()),1400,u->(HttpURLConnection)u.openConnection());
   check(devices.size()==2,"Expected exactly two renderers, got "+devices.size());
   check(devices.stream().anyMatch(d->d.name.equals("Smart TV")&&d.av.getPath().equals("/control/a")),"First TV and URLBase");
   check(devices.stream().anyMatch(d->d.name.equals("Second TV")&&d.av.getPath().equals("/control/b")),"Second TV and URLBase");
   check(!Dlna.safe(new URL("http://192.0.2.1/other"),peer),"Reject foreign endpoint");
   String legacyRoot="<root xmlns='urn:schemas-upnp-org:device-1-0'>"+renderer("uuid:legacy","Legacy TV","/legacy")+"</root>";
   Dlna.Device legacy=Dlna.parseLegacy(new URL(base+"/desc"),peer,new ByteArrayInputStream(legacyRoot.getBytes(StandardCharsets.UTF_8)));
   check(legacy!=null&&legacy.name.equals("Legacy TV")&&legacy.av.getPath().equals("/legacy"),"Original parser");
   ArrayList<Dlna.Device> previous=new ArrayList<>(Arrays.asList(legacy));
   check(Dlna.updateDiscovered(previous,Collections.emptyList())&&previous.get(0)==legacy,"Empty scan preserves prior device");
   List<Dlna.Device> combined=Dlna.merge(Arrays.asList(legacy),devices);
   check(combined.size()==3&&combined.get(0)==legacy,"Original results first; extended scan adds devices");
   check(Dlna.merge(Arrays.asList(legacy),Arrays.asList(legacy)).size()==1,"Duplicate removed");
   check(!Dlna.updateDiscovered(previous,combined)&&previous.size()==3,"Fresh scan updates cache");
   System.out.println("Original parser, primary/expanded merge, empty scan retention passed");
   System.out.println("DLNA discovery: alternative SSDP target, two renderers, embedded devices, duplicate replies and invalid descriptions passed");
  }finally{http.stop(0);}
 }
}
