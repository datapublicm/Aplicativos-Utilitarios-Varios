package com.datapublicm.zcast;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import org.json.JSONObject;
final class Signal {
 static final ExecutorService worker=Executors.newSingleThreadExecutor();
 static volatile String URL="https://jasuqnxrskhqfobsazwd.supabase.co/functions/v1/screencast-signal";
 static JSONObject call(String action,String code,String token,String sdp)throws Exception{
  JSONObject b=new JSONObject().put("action",action);if(code!=null)b.put("code",code);if(token!=null)b.put("token",token);if(sdp!=null)b.put("sdp",sdp);
  HttpURLConnection c=(HttpURLConnection)new URL(URL).openConnection(); c.setInstanceFollowRedirects(false);c.setRequestMethod("POST");c.setConnectTimeout(10000);c.setReadTimeout(10000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("Cache-Control","no-store");
  try{try(OutputStream out=c.getOutputStream()){out.write(b.toString().getBytes(StandardCharsets.UTF_8));}int status=c.getResponseCode();InputStream input=status<400?c.getInputStream():c.getErrorStream();if(input==null)throw new IOException("Servidor no disponible");
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=input){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){out.write(buf,0,n);if(out.size()>100000)throw new IOException("Respuesta demasiado grande");}}
   JSONObject result=new JSONObject(out.toString("UTF-8"));if(result.has("error"))throw new Rejected(result.getString("error"));if(status>=400)throw new IOException("Error del servidor");return result;
  }finally{c.disconnect();}
 }
 static class Rejected extends IOException{Rejected(String s){super(s);}}
 static void close(String code,String token){if(code!=null&&token!=null)worker.execute(()->{try{call("close",code,token,null);}catch(Exception ignored){}});}
}
