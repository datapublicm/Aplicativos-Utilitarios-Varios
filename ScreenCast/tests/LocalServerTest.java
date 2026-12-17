package com.datapublicm.screencast;
import java.net.*;
import java.io.*;
public class LocalServerTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  try(LocalServer s=new LocalServer(InetAddress.getByName("127.0.0.1"),0)){
   URL u=new URL(s.url());HttpURLConnection page=(HttpURLConnection)u.openConnection();page.setReadTimeout(3000);check(page.getResponseCode()==200);check(new String(page.getInputStream().readAllBytes()).contains("ScreenCast"));page.disconnect();
   HttpURLConnection denied=(HttpURLConnection)new URL("http://127.0.0.1:"+u.getPort()+"/stream").openConnection();check(denied.getResponseCode()==404);denied.disconnect();
   HttpURLConnection stream=(HttpURLConnection)new URL(u,"stream").openConnection();stream.setReadTimeout(3000);check(stream.getResponseCode()==200);check(stream.getContentType().contains("multipart/x-mixed-replace"));s.publish(new byte[]{(byte)255,(byte)216,1,2,(byte)255,(byte)217});InputStream input=stream.getInputStream();byte[] b=input.readNBytes(59);check(new String(b).contains("--frame"));check(s.viewers()==1);s.close();stream.disconnect();
  }System.out.println("Local HTTP: page, private session, MJPEG stream and stop passed");
 }
}