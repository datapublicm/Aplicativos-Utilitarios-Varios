package com.datapublicm.zcast;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MulticastDiscoveryTest {
 static void check(boolean result,String message){if(!result)throw new AssertionError(message);}
 static void send(DatagramSocket socket,String message,SocketAddress dest)throws Exception{byte[] b=message.getBytes(StandardCharsets.US_ASCII);socket.send(new DatagramPacket(b,b.length,dest));}
 public static void main(String[] args)throws Exception{
  check(SsdpDiscovery.kind("HTTP/1.0  200 OK\r\n").equals("response"),"HTTP 1.0 and spacing");
  check(SsdpDiscovery.kind("M-SEARCH * HTTP/1.1\r\n").equals("query"),"Own search is not a response");
  check(SsdpDiscovery.kind("notify  * HTTP/1.1\r\n").equals("notify"),"Case and spacing");
  check(SsdpDiscovery.kind("HTTP/1.1 2000 invalid").equals("unknown"),"Reject malformed status");
  NetworkInterface iface=null;InetAddress ip=null;
  outer:for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))if(ni.isUp()&&!ni.isLoopback()&&ni.supportsMulticast())for(InetAddress a:Collections.list(ni.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress()){iface=ni;ip=a;break outer;}
  check(ip!=null,"Private multicast interface required");final InetAddress local=ip;final NetworkInterface ni=iface;
  HttpServer http=HttpServer.create(new InetSocketAddress(ip,0),0);String base="http://"+ip.getHostAddress()+":"+http.getAddress().getPort();
  for(String name:new String[]{"active","passive"})http.createContext("/"+name,x->{byte[] b=("<root>"+DlnaDiscoveryTest.renderer("uuid:"+name,name,"/"+name+"/av")+"</root>").getBytes(StandardCharsets.UTF_8);x.sendResponseHeaders(200,b.length);try(OutputStream out=x.getResponseBody()){out.write(b);}});http.start();
  int port;try(DatagramSocket temp=new DatagramSocket(0)){port=temp.getLocalPort();}
  InetSocketAddress group=new InetSocketAddress("239.255.255.249",port);CountDownLatch seen=new CountDownLatch(2);Set<String> found=ConcurrentHashMap.newKeySet();
  try(MulticastSocket mock=new MulticastSocket(null)){mock.setReuseAddress(true);mock.bind(new InetSocketAddress(port));mock.setNetworkInterface(ni);mock.joinGroup(group,ni);mock.setSoTimeout(1500);
   AtomicInteger binds=new AtomicInteger();
   try(SsdpDiscovery d=new SsdpDiscovery(local,ni,group,socket->{binds.incrementAndGet();},url->(HttpURLConnection)url.openConnection(),devices->{for(Dlna.Device v:devices)if(found.add(v.name))seen.countDown();})){
    check(binds.get()==2,"Both sockets bound to network");
    Thread responder=new Thread(()->{try{while(!mock.isClosed()){DatagramPacket p=new DatagramPacket(new byte[8192],8192);mock.receive(p);String msg=new String(p.getData(),0,p.getLength(),StandardCharsets.US_ASCII);if(!msg.startsWith("M-SEARCH"))continue;send(mock,"HTTP/1.0  200 OK\r\nLOCATION: "+base+"/active\r\n\r\n",p.getSocketAddress());break;}}catch(Exception ignored){}});responder.setDaemon(true);responder.start();d.start();
    try(MulticastSocket sender=new MulticastSocket()){sender.setNetworkInterface(ni);for(int k=0;k<3;k++){send(sender,"NOTIFY * HTTP/1.1\r\nNTS: ssdp:alive\r\nLOCATION: "+base+"/passive\r\n\r\n",group);Thread.sleep(200);}}
    check(seen.await(7,TimeUnit.SECONDS),"Expected both unicast search response and multicast advertisement: "+found);check(found.equals(Set.of("active","passive")),"Two distinct renderers");check(d.queries.get()>0,"Search packets classified separately");
   }
  }finally{http.stop(0);}
  System.out.println("Multicast SSDP: live discovery, active unicast response, passive NOTIFY, two renderers and closure passed");
 }
}
