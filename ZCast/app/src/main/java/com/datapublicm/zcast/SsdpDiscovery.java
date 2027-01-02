package com.datapublicm.zcast;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicInteger;

/** UPnP SSDP active queries and passive announcements, independently implemented. */
final class SsdpDiscovery implements Closeable {
 interface Binder {void bind(DatagramSocket socket)throws IOException;}
 final InetAddress local; final NetworkInterface iface; final InetSocketAddress group;
 final Dlna.ConnectionFactory connections; final Consumer<List<Dlna.Device>> listener;
 final DatagramSocket replies; final MulticastSocket announcements;
 final ExecutorService descriptions=Executors.newFixedThreadPool(3);
 final Map<String,Long> requests=new HashMap<>(); final Map<String,List<Dlna.Device>> cache=new HashMap<>();
 volatile boolean running=true; volatile long nextSearch; volatile boolean burst=true; final AtomicInteger received=new AtomicInteger(),accepted=new AtomicInteger(),queries=new AtomicInteger(),ignored=new AtomicInteger();
 SsdpDiscovery(InetAddress ip,NetworkInterface ni,InetSocketAddress group,Binder binder,Dlna.ConnectionFactory connections,Consumer<List<Dlna.Device>> listener)throws IOException {
  this.local=ip;this.iface=ni;this.group=group;this.connections=connections;this.listener=listener;
  MulticastSocket events=null;DatagramSocket answers=null;
  try {
   MulticastSocket active=new MulticastSocket(null);answers=active;active.setReuseAddress(true);binder.bind(active);active.bind(new InetSocketAddress(0));active.setNetworkInterface(ni);active.setTimeToLive(2);active.setSoTimeout(500);
  }catch(IOException|RuntimeException e){if(answers!=null)answers.close();descriptions.shutdownNow();throw e;}
  try{
   events=new MulticastSocket(null);events.setReuseAddress(true);try{binder.bind(events);}catch(IOException e){DiagnosticLog.failure("SSDP passive network bind",e);}
   events.bind(new InetSocketAddress(group.getPort()));events.setNetworkInterface(ni);events.joinGroup(group,ni);events.setSoTimeout(500);
  }catch(IOException|RuntimeException e){if(events!=null)events.close();events=null;DiagnosticLog.failure("SSDP passive setup",e);}
  replies=answers;announcements=events;
 }
 void start(){new Thread(()->listen(replies),"ZCast SSDP replies").start();if(announcements!=null)new Thread(()->listen(announcements),"ZCast SSDP announcements").start();new Thread(this::loop,"ZCast SSDP search").start();}
 void refresh(){synchronized(cache){requests.clear();}burst=true;nextSearch=0;}
 void search()throws IOException{
  for(String type:Dlna.SEARCH_TYPES){String q="M-SEARCH * HTTP/1.1\r\nHOST: "+group.getAddress().getHostAddress()+":"+group.getPort()+"\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: "+type+"\r\n\r\n";byte[] b=q.getBytes(StandardCharsets.US_ASCII);replies.send(new DatagramPacket(b,b.length,group));}
  DiagnosticLog.event("SSDP search interface="+iface.getName()+" received="+received+" accepted="+accepted+" queries="+queries+" ignored="+ignored);
 }
 void loop(){
  DiagnosticLog.event("SSDP listening interface="+iface.getName()+" local="+local.getHostAddress()+" unicastPort="+replies.getLocalPort()+" passive="+(announcements!=null));
  while(running){if(System.currentTimeMillis()>=nextSearch){nextSearch=System.currentTimeMillis()+(burst?1800:15000);burst=false;try{search();}catch(IOException e){if(running)DiagnosticLog.failure("SSDP search",e);}}try{Thread.sleep(150);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}}
 }
 void listen(DatagramSocket socket){while(running&&!socket.isClosed())receive(socket);}
 static String kind(String msg){String first=msg.split("\r?\n",2)[0].replace("\uFEFF","").trim().toUpperCase(Locale.ROOT);if(first.matches("HTTP/1\\.[01]\\s+200(?:\\s+.*)?"))return "response";if(first.matches("NOTIFY\\s+\\*\\s+HTTP/1\\.[01]"))return "notify";if(first.startsWith("M-SEARCH"))return "query";return "unknown";}
 void receive(DatagramSocket socket){try{byte[] b=new byte[16384];DatagramPacket p=new DatagramPacket(b,b.length);socket.receive(p);received.incrementAndGet();String msg=new String(b,0,p.getLength(),StandardCharsets.UTF_8);String kind=kind(msg);String channel=socket==replies?"reply":"passive";InetAddress peer=p.getAddress();if(kind.equals("query")){queries.incrementAndGet();return;}if(kind.equals("unknown")||"ssdp:byebye".equalsIgnoreCase(Dlna.header(msg,"NTS"))){ignored.incrementAndGet();return;}String location=Dlna.header(msg,"location");if(location.isEmpty()){ignored.incrementAndGet();DiagnosticLog.event("SSDP "+channel+" "+kind+" missing LOCATION peer="+peer.getHostAddress());return;}URL url;try{url=new URL(location);}catch(MalformedURLException e){ignored.incrementAndGet();DiagnosticLog.event("SSDP invalid LOCATION peer="+peer.getHostAddress());return;}if(!Dlna.safe(url,peer)){ignored.incrementAndGet();DiagnosticLog.event("SSDP unsafe LOCATION peer="+peer.getHostAddress());return;}accepted.incrementAndGet();String key=url.toExternalForm();long now=System.currentTimeMillis();synchronized(cache){
  Long previous=requests.get(key);if(previous!=null&&now-previous<15000)return;if(requests.size()>=128&&!requests.containsKey(key)){requests.entrySet().removeIf(e->now-e.getValue()>120000);if(requests.size()>=128)return;}requests.put(key,now);
 }DiagnosticLog.event("SSDP "+channel+" "+kind+" accepted peer="+peer.getHostAddress());try{descriptions.execute(()->describe(url,peer,key));}catch(RejectedExecutionException ignored){}}
 catch(SocketTimeoutException ignored){}catch(Exception e){if(running)DiagnosticLog.failure("SSDP receive",e);}}
 void describe(URL url,InetAddress peer,String key){if(!running)return;try{
  HttpURLConnection c=connections.open(url);c.setConnectTimeout(2500);c.setReadTimeout(2500);c.setInstanceFollowRedirects(false);
  try(InputStream in=c.getInputStream()){List<Dlna.Device> devices=Dlna.parseDevices(url,peer,in);if(devices.isEmpty()){DiagnosticLog.event("SSDP multicast description has no renderer");return;}for(Dlna.Device d:devices){d.network=connections;d.local=local;}if(running){synchronized(cache){if(cache.size()>=128&&!cache.containsKey(key))cache.clear();cache.put(key,devices);}DiagnosticLog.event("SSDP multicast renderers="+devices.size());listener.accept(devices);}}
  finally{c.disconnect();}
 }catch(Exception e){DiagnosticLog.failure("SSDP multicast description",e);}}
 @Override public synchronized void close(){if(!running)return;running=false;replies.close();if(announcements!=null){try{announcements.leaveGroup(group,iface);}catch(Exception ignored){}announcements.close();}descriptions.shutdownNow();}
}
