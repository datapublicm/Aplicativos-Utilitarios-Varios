package com.datapublicm.clipboard;
public class PlatformTest {
 public static void main(String[] args){
  String[][] cases={{"https://vt.tiktok.com/ZS1/","TikTok"},{"https://www.instagram.com/reel/x/","Instagram"},{"https://fb.watch/a/","Facebook"},{"https://drive.google.com/file/d/a/view","Google Drive"},{"https://youtu.be/abc","YouTube"},{"https://wa.me/123","WhatsApp"},{"https://t.me/abc","Telegram"},{"https://tiktok.com.evil.example/a","Otros enlaces"},{"https://evil.example/tiktok.com","Otros enlaces"},{"Texto simple","Textos"},{"Mira esto https://www.youtube.com/watch?v=x","YouTube"},{"https://www.facebook.com/share/x","Facebook"}};
  for(String[] test:cases)if(!Platform.detect(test[0]).equals(test[1]))throw new AssertionError(test[0]+" != "+test[1]);
  System.out.println("Platform classification: "+cases.length+" tests passed");
 }
}