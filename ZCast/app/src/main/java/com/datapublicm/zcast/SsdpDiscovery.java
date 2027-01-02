package com.datapublicm.zcast;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** UPnP SSDP active queries and passive announcements, independently implemented. */
final class SsdpDiscovery implements Closeable {
 interface Binder {void bind(DatagramSocket socket)throws IOException;}
 final InetAddress local; final NetworkInterface iface; final InetSocketAddress group;
 final Dlna.ConnectionFactory connections; final Consumer<List<Dlna.Device>> listener;
 final DatagramSocket replies; final MulticastSocket announcements;
 final ExecutorService descriptions=Executors.newFixedThreadPool(3);
 final Map<String,Long> requests=new HashMap<>(); final Map<String,List<Dlna.Device>> cache=new HashMap<>();
 volatile boolean running=true; volatile long nextSearch; int received,accepted;
 SsdpDiscovery(InetAddress ip,NetworkInterface ni,InetSocketAddress group,Binder binder,Dlna.ConnectionFactory connections,Consumer<List<Dlna.Device>> listener)throws IOException {
  this.local=ip;this.iface=ni;this.group=group;this.connections=connections;this.listener=listener;
  MulticastSocket events=null;DatagramSocket answers=null;
  try {
   MulticastSocket active=new MulticastSocket(null);answers=active;active.setReuseAddress(true);active.bind(new InetSocketAddress(ip,0));binder.bind(active);active.setNetworkInterface(ni);active.setTimeToLive(2);active.setSoTimeout(180);
   events=new MulticastSocket(null);events.setReuseAddress(true);events.bind(new InetSocketAddress(group.getPort()));events.setNetworkInterface(ni);events.joinGroup(group,ni);events.setSoTimeout(180);
  }catch(IOException|RuntimeException e){if(answers!=null)answers.close();if(events!=null)events.close();descriptions.shutdownNow();throw e;}
  replies=answers;announcements=events;
 }
 void start(){new Thread(this::loop,"ZCast SSDP multicast").start();}
 void refresh(){synchronized(cache){requests.clear();}nextSearch=0;}
 void search()throws IOException{
  for(String type:Dlna.SEARCH_TYPES){String q="M-SEARCH * HTTP/1.1\r\nHOST: "+group.getAddress().getHostAddress()+":"+group.getPort()+"\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: "+type+"\r\n\r\n";byte[] b=q.getBytes(StandardCharsets.US_ASCII);replies.send(new DatagramPacket(b,b.length,group));}
  DiagnosticLog.event("SSDP multicast search sent interface="+iface.getName()+" received="+received+" accepted="+accepted);
 }
 void loop(){
  DiagnosticLog.event("SSDP multicast listening interface="+iface.getName()+" local="+local.getHostAddress()+" unicastPort="+replies.getLocalPort());
  try{while(running){if(System.currentTimeMillis()>=nextSearch){nextSearch=System.currentTimeMillis()+15000;try{search();}catch(IOException e){DiagnosticLog.failure("SSDP multicast search",e);}}receive(replies);receive(announcements);}}finally{close();}
 }
 void receive(DatagramSocket socket){try{byte[] b=new byte[16384];DatagramPacket p=new DatagramPacket(b,b.length);socket.receive(p);received++;String msg=new String(b,0,p.getLength(),StandardCharsets.UTF_8);String first=msg.split("\r?\n",2)[0];if(!first.startsWith("HTTP/1.1 200")&&!first.equalsIgnoreCase("NOTIFY * HTTP/1.1"))return;if("ssdp:byebye".equalsIgnoreCase(Dlna.header(msg,"NTS"))){DiagnosticLog.event("SSDP byebye received");return;}String location=Dlna.header(msg,"location");if(location.isEmpty())return;URL url=new URL(location);if(!Dlna.safe(url,p.getAddress())){DiagnosticLog.event("SSDP ignored unsafe location");return;}accepted++;String key=url.toExternalForm();long now=System.currentTimeMillis();synchronized(cache){
  Long previous=requests.get(key);if(previous!=null&&now-previous<15000)return;if(requests.size()>=128&&!requests.containsKey(key)){requests.entrySet().removeIf(e->now-e.getValue()>120000);if(requests.size()>=128)return;}requests.put(key,now);
 }InetAddress peer=p.getAddress();try{descriptions.execute(()->describe(url,peer,key));}catch(RejectedExecutionException ignored){}}
 catch(SocketTimeoutException ignored){}catch(Exception e){if(running)DiagnosticLog.failure("SSDP receive",e);}}
 void describe(URL url,InetAddress peer,String key){if(!running)return;try{
  HttpURLConnection c=connections.open(url);c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setInstanceFollowRedirects(false);
  try(InputStream in=c.getInputStream()){List<Dlna.Device> devices=Dlna.parseDevices(url,peer,in);if(devices.isEmpty()){DiagnosticLog.event("SSDP multicast description has no renderer");return;}for(Dlna.Device d:devices){d.network=connections;d.local=local;}if(running){synchronized(cache){if(cache.size()>=128&&!cache.containsKey(key))cache.clear();cache.put(key,devices);}DiagnosticLog.event("SSDP multicast renderers="+devices.size());listener.accept(devices);}}
  finally{c.disconnect();}
 }catch(Exception e){DiagnosticLog.failure("SSDP multicast description",e);}}
 @Override public synchronized void close(){if(!running)return;running=false;replies.close();try{announcements.leaveGroup(group,iface);}catch(Exception ignored){}announcements.close();descriptions.shutdownNow();}
}
