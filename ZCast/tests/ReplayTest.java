package com.datapublicm.zcast;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;
public class ReplayTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  File log=File.createTempFile("zcast-log",".txt"), media=File.createTempFile("zcast-media",".mp4");Files.write(media.toPath(),new byte[]{1,2,3});
  DiagnosticLog.init(log,true);
  List<String> actions=new ArrayList<>(),uris=new ArrayList<>();
  HttpServer tv=HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
  tv.createContext("/av",x->{String action=x.getRequestHeaders().getFirst("SOAPACTION");actions.add(action.substring(action.indexOf('#')+1,action.length()-1));String body=new String(x.getRequestBody().readAllBytes());if(action.contains("SetAVTransportURI"))uris.add(body);boolean error=action.contains("Seek");byte[] result=(error?"<Fault><errorCode>710</errorCode></Fault>":"<ok/>").getBytes();x.sendResponseHeaders(error?500:200,result.length);x.getResponseBody().write(result);x.close();});tv.start();
  try(MediaServer s=new MediaServer(InetAddress.getLoopbackAddress(),0)){
   Dlna.Device d=new Dlna.Device("test","TV",new URL("http://127.0.0.1:"+tv.getAddress().getPort()+"/av"),null,Dlna.AV+"1","");
   s.select(media,"video/mp4");String first=s.media();java.util.concurrent.atomic.AtomicInteger requests=new java.util.concurrent.atomic.AtomicInteger();d.network=u->{requests.incrementAndGet();return (HttpURLConnection)u.openConnection();};Dlna.play(d,first,"video/mp4");s.select(media,"video/mp4");String second=s.media();Dlna.play(d,second,"video/mp4");
   check(!first.equals(second)&&!uris.get(0).equals(uris.get(1)));check(!new URL(first).getPath().equals(new URL(second).getPath())&&second.endsWith(".mp4"));check(Dlna.endReached(9800,0,10000,"STOPPED"));check(!Dlna.endReached(2000,0,10000,"STOPPED"));check(!Dlna.formatError(new Dlna.SoapException(500,"710"))&&Dlna.formatError(new Dlna.SoapException(500,"714")));check(((HttpURLConnection)new URL(s.url()+"media").openConnection()).getResponseCode()==200);check(requests.get()==6);check(actions.equals(Arrays.asList("Stop","SetAVTransportURI","Play","Stop","SetAVTransportURI","Play")));check(((HttpURLConnection)new URL(first).openConnection()).getResponseCode()==410);check(((HttpURLConnection)new URL(second).openConnection()).getResponseCode()==200);
   try{Dlna.control(d,"Seek","");throw new AssertionError();}catch(Dlna.SoapException e){check(e.status==500&&e.code.equals("710"));}
   DiagnosticLog.enable(false);DiagnosticLog.event("OFF_MARKER");DiagnosticLog.init(log,true);DiagnosticLog.event("REOPEN_MARKER");ByteArrayOutputStream out=new ByteArrayOutputStream();DiagnosticLog.copy(out);String contents=out.toString("UTF-8");check(contents.contains("UPnP 710")&&contents.contains("REOPEN_MARKER")&&!contents.contains("OFF_MARKER")&&!contents.contains(first));DiagnosticLog.clear();check(!log.exists());check(Dlna.seconds("00:00:02.500")==2500);
  }finally{tv.stop(0);log.delete();media.delete();}
  System.out.println("Repeated same file, new URI, SOAP error, log persistence and privacy passed");
 }
}
