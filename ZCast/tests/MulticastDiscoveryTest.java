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
  for(String name:new String[]{"active","passive","dial"})http.createContext("/"+name,x->{byte[] b=("<root>"+DlnaDiscoveryTest.renderer("uuid:"+name,name,"/"+name+"/av")+"</root>").getBytes(StandardCharsets.UTF_8);x.sendResponseHeaders(200,b.length);try(OutputStream out=x.getResponseBody()){out.write(b);}});http.start();
  int port;try(DatagramSocket temp=new DatagramSocket(0)){port=temp.getLocalPort();}
  InetSocketAddress group=new InetSocketAddress("239.255.255.249",port);CountDownLatch seen=new CountDownLatch(3);Set<String> found=ConcurrentHashMap.newKeySet();
  try(MulticastSocket mock=new MulticastSocket(null)){mock.setReuseAddress(true);mock.bind(new InetSocketAddress(port));mock.setNetworkInterface(ni);mock.joinGroup(group,ni);mock.setSoTimeout(1500);
   AtomicInteger oldQueries=new AtomicInteger(),dlnaPort=new AtomicInteger(),dialPort=new AtomicInteger();
   try(SsdpDiscovery d=new SsdpDiscovery(local,ni,group,url->(HttpURLConnection)url.openConnection(),devices->{for(Dlna.Device v:devices)if(found.add(v.name))seen.countDown();})){
    check(d.replies.getClass()==DatagramSocket.class&&d.dial.getClass()==DatagramSocket.class,"Native UDP sockets");check(d.replies.getLocalAddress().equals(local)&&d.dial.getLocalAddress().equals(local),"Both sockets bind to the local Wi-Fi IP");
    Thread responder=new Thread(()->{try{while(!mock.isClosed()){DatagramPacket p=new DatagramPacket(new byte[8192],8192);mock.receive(p);String msg=new String(p.getData(),0,p.getLength(),StandardCharsets.US_ASCII);if(!msg.startsWith("M-SEARCH"))continue;String st=Dlna.header(msg,"ST"),mx=Dlna.header(msg,"MX");
      if(st.equals(SsdpDiscovery.DIAL)&&mx.equals("2")){dialPort.set(p.getPort());send(mock,"HTTP/1.1 200 OK\r\nLOCATION: "+base+"/dial\r\n\r\n",p.getSocketAddress());}
      else if(st.equals("urn:schemas-upnp-org:device:MediaRenderer:1")&&mx.equals("5")&&msg.indexOf("ST:")<msg.indexOf("MX:")){dlnaPort.set(p.getPort());send(mock,"HTTP/1.0  200 OK\r\nLOCATION: "+base+"/active\r\n\r\n",p.getSocketAddress());}
      else if(st.equals("urn:schemas-upnp-org:device:MediaRenderer:1")&&mx.equals("2"))oldQueries.incrementAndGet();
      if(dlnaPort.get()!=0&&dialPort.get()!=0)break;}}catch(Exception ignored){}});responder.setDaemon(true);responder.start();
    try(DatagramSocket previous=new DatagramSocket(new InetSocketAddress(local,0))){send(previous,"M-SEARCH * HTTP/1.1\r\nHOST: "+group.getAddress().getHostAddress()+":"+group.getPort()+"\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n\r\n",group);for(int i=0;i<20&&oldQueries.get()==0;i++)Thread.sleep(50);}
    check(oldQueries.get()>0,"V10 request is insufficient for compatibility fixture");d.start();
    try(MulticastSocket sender=new MulticastSocket()){sender.setNetworkInterface(ni);for(int k=0;k<3;k++){send(sender,"NOTIFY * HTTP/1.1\r\nNTS: ssdp:alive\r\nLOCATION: "+base+"/passive\r\n\r\n",group);Thread.sleep(200);}}
    check(seen.await(7,TimeUnit.SECONDS),"Expected DLNA, separate DIAL, multicast advertisement: "+found);check(found.equals(Set.of("active","passive","dial")),"Three distinct renderers");check(d.queries.get()>0,"Search packets classified separately");check(dlnaPort.get()!=dialPort.get(),"DLNA and DIAL use separate source ports");
   }
  }finally{http.stop(0);}
  System.out.println("Multicast SSDP: live discovery, V10 vs MX5 profile, separate DIAL UDP, passive NOTIFY, three renderers and closure passed");
 }
}
