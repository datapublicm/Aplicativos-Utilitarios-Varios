package com.datapublicm.zcast;
import java.net.*;
import java.io.*;
import java.util.Arrays;
public class MediaServerTest {
 static void check(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  check(MediaServer.validLink("https://www.youtube.com/playlist?list=PL123"));check(!MediaServer.validLink("javascript:alert(1)"));check(!MediaServer.validLink("https://user:pass@example.com"));check(Arrays.equals(MediaServer.range("bytes=2-4",10),new long[]{2,4}));check(Arrays.equals(MediaServer.range("bytes=-3",10),new long[]{7,9}));check(MediaServer.range("bytes=10-",10)==null);
  check(MediaServer.extractLink("Mira esta lista https://www.youtube.com/playlist?list=PL123&index=2").equals("https://www.youtube.com/playlist?list=PL123&index=2"));check(MediaServer.extractLink("Texto sin enlaces").isEmpty());check(MediaServer.extractLink("https://user:pass@example.com").isEmpty());
  File f=File.createTempFile("zcast-test",".bin");try{try(FileOutputStream o=new FileOutputStream(f)){o.write(new byte[]{0,1,2,3,4,5,6,7,8,9});}
  try(MediaServer s=new MediaServer(InetAddress.getLoopbackAddress(),0)){
   s.select(f,"video/mp4");HttpURLConnection c=(HttpURLConnection)new URL(s.media()).openConnection();c.setRequestProperty("Range","bytes=2-4");check(c.getResponseCode()==206);check(Arrays.equals(c.getInputStream().readAllBytes(),new byte[]{2,3,4}));c.disconnect();
   c=(HttpURLConnection)new URL(s.media()).openConnection();c.setRequestMethod("HEAD");check(c.getResponseCode()==200);check(c.getContentLengthLong()==10);c.disconnect();
   c=(HttpURLConnection)new URL(s.url()+"state").openConnection();check(new String(c.getInputStream().readAllBytes()).startsWith("video/mp4"));c.disconnect();
   s.setFill(true);c=(HttpURLConnection)new URL(s.url()+"aspect").openConnection();check(new String(c.getInputStream().readAllBytes()).equals("fill"));c.disconnect();s.setFill(false);c=(HttpURLConnection)new URL(s.url()+"aspect").openConnection();check(new String(c.getInputStream().readAllBytes()).equals("contain"));c.disconnect();
   s.selectLink("https://www.youtube.com/playlist?list=PL123");c=(HttpURLConnection)new URL(s.url()+"state").openConnection();check(new String(c.getInputStream().readAllBytes()).contains("playlist?list=PL123"));c.disconnect();
   c=(HttpURLConnection)new URL(s.url().replaceFirst("/[a-f0-9]{32}/","/wrong/")+"state").openConnection();check(c.getResponseCode()==404);c.disconnect();
  }}finally{f.delete();}System.out.println("ZCast media: range, HEAD, session path, URL validation and playlist links passed");
 }
}

