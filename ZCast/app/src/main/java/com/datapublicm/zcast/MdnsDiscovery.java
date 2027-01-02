package com.datapublicm.zcast;
import android.content.Context;
import android.net.Network;
import android.net.nsd.*;
import android.os.*;
import java.util.*;
import java.util.function.Consumer;

/** Android DNS-SD for independent Chromecast visibility; only the Cast SDK starts sessions. */
final class MdnsDiscovery {
 final NsdManager nsd;final Handler ui=new Handler(Looper.getMainLooper());final Consumer<Map<String,String>> result;
 final Map<String,String> devices=new LinkedHashMap<>();final ArrayDeque<NsdServiceInfo> pending=new ArrayDeque<>();final Set<String> present=new HashSet<>();boolean active,resolving; NsdManager.DiscoveryListener discovery;
 MdnsDiscovery(Context c,Consumer<Map<String,String>> listener){nsd=(NsdManager)c.getSystemService(Context.NSD_SERVICE);result=listener;}
 void start(Network wifi){if(active||nsd==null)return;active=true;discovery=new NsdManager.DiscoveryListener(){
  public void onDiscoveryStarted(String t){DiagnosticLog.event("mDNS discovery started");}
  public void onDiscoveryStopped(String t){DiagnosticLog.event("mDNS discovery stopped");}
  public void onStartDiscoveryFailed(String t,int code){ui.post(()->{if(discovery!=this)return;DiagnosticLog.event("mDNS start error="+code);stop();if(wifi!=null)start(null);});}
  public void onStopDiscoveryFailed(String t,int code){DiagnosticLog.event("mDNS stop error="+code);}
  public void onServiceFound(NsdServiceInfo info){ui.post(()->{if(!active||discovery!=this||!present.add(info.getServiceName()))return;devices.put(info.getServiceName(),info.getServiceName());publish();pending.add(info);resolve();});}
  public void onServiceLost(NsdServiceInfo info){ui.post(()->{if(!active||discovery!=this)return;present.remove(info.getServiceName());devices.remove(info.getServiceName());publish();});}
 };try{if(Build.VERSION.SDK_INT>=33&&wifi!=null)nsd.discoverServices("_googlecast._tcp.",NsdManager.PROTOCOL_DNS_SD,wifi,ui::post,discovery);else nsd.discoverServices("_googlecast._tcp.",NsdManager.PROTOCOL_DNS_SD,discovery);}catch(Exception e){DiagnosticLog.failure("mDNS start",e);stop();if(wifi!=null)start(null);}}
 void resolve(){if(!active||resolving||pending.isEmpty())return;NsdServiceInfo info=pending.remove();if(!present.contains(info.getServiceName())){resolve();return;}resolving=true;try{nsd.resolveService(info,new NsdManager.ResolveListener(){public void onResolveFailed(NsdServiceInfo s,int error){ui.post(()->{DiagnosticLog.event("mDNS resolve error="+error);resolving=false;resolve();});}public void onServiceResolved(NsdServiceInfo s){ui.post(()->{resolving=false;if(active&&present.contains(info.getServiceName())){byte[] name=s.getAttributes().get("fn");devices.put(info.getServiceName(),name==null?info.getServiceName():new String(name,java.nio.charset.StandardCharsets.UTF_8));DiagnosticLog.event("mDNS Chromecast resolved");publish();}resolve();});}});}catch(Exception e){resolving=false;DiagnosticLog.failure("mDNS resolve",e);}}
 void publish(){if(active)result.accept(new LinkedHashMap<>(devices));}
 void stop(){active=false;resolving=false;pending.clear();present.clear();devices.clear();if(discovery!=null&&nsd!=null)try{nsd.stopServiceDiscovery(discovery);}catch(Exception ignored){}discovery=null;}
}
