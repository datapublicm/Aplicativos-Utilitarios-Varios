package com.datapublicm.zcast;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.jmdns.*;

public class ZeroconfTest {
 public static void main(String[] args)throws Exception{
  InetAddress ip=null;
  outer:for(NetworkInterface ni:Collections.list(NetworkInterface.getNetworkInterfaces()))if(ni.isUp()&&!ni.isLoopback()&&ni.supportsMulticast())for(InetAddress a:Collections.list(ni.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress()){ip=a;break outer;}
  if(ip==null)throw new AssertionError("Private multicast interface required");
  CountDownLatch resolved=new CountDownLatch(1);
  try(JmDNS publisher=JmDNS.create(ip,"ZCast-Fixture");ZeroconfDiscovery receiver=new ZeroconfDiscovery(names->{if(names.containsValue("Fixture Cast"))resolved.countDown();})){
   receiver.start(ip);
   ServiceInfo info=ServiceInfo.create(ZeroconfDiscovery.TYPE,"zcast-test-receiver",8009,0,0,Map.of("fn","Fixture Cast"));
   publisher.registerService(info);
   if(!resolved.await(25,TimeUnit.SECONDS))throw new AssertionError("JmDNS did not resolve advertised Cast service");
   publisher.unregisterService(info);
  }
  System.out.println("JmDNS: multicast DNS-SD, friendly name TXT and closure passed");
 }
}
