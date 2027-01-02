package com.datapublicm.zcast;

import java.io.Closeable;
import java.net.InetAddress;
import java.util.*;
import java.util.function.Consumer;
import javax.jmdns.*;

/** Independent DNS-SD on the selected Wi-Fi interface; Cast SDK alone opens sessions. */
final class ZeroconfDiscovery implements Closeable {
 static final String TYPE="_googlecast._tcp.local.";
 final Consumer<Map<String,String>> result;
 final Map<String,String> names=new LinkedHashMap<>();
 volatile boolean closed; JmDNS dns;
 ZeroconfDiscovery(Consumer<Map<String,String>> result){this.result=result;}
 void start(InetAddress ip){new Thread(()->{
  try{
   JmDNS instance=JmDNS.create(ip,"ZCast");
   synchronized(this){if(closed){instance.close();return;}dns=instance;}
   instance.addServiceListener(TYPE,new ServiceListener(){
    public void serviceAdded(ServiceEvent e){try{if(!closed)e.getDNS().requestServiceInfo(e.getType(),e.getName(),true);}catch(Exception ex){DiagnosticLog.failure("JmDNS request",ex);}}
    public void serviceResolved(ServiceEvent e){String n=e.getInfo().getPropertyString("fn");update(e.getName(),n==null||n.isEmpty()?e.getName():n);}
    public void serviceRemoved(ServiceEvent e){update(e.getName(),null);}
   });
   if(!closed)DiagnosticLog.event("JmDNS started on Wi-Fi");
  }catch(Exception|LinkageError e){if(!closed)DiagnosticLog.event("JmDNS start error="+e.getClass().getSimpleName());}
 },"ZCast JmDNS").start();}
 synchronized void update(String id,String name){if(closed)return;if(name==null)names.remove(id);else names.put(id,name);DiagnosticLog.event("JmDNS resolved count="+names.size());result.accept(new LinkedHashMap<>(names));}
 @Override public void close(){JmDNS instance;synchronized(this){closed=true;instance=dns;dns=null;names.clear();}if(instance!=null)new Thread(()->{try{instance.close();}catch(Exception e){DiagnosticLog.failure("JmDNS close",e);}},"ZCast JmDNS close").start();}
}
