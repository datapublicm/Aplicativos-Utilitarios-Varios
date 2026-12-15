package com.datapublicm.clipboard;
import java.net.URI;
import java.util.Locale;
import java.util.regex.*;
final class Platform {
 static final String[] NAMES={"TikTok","Instagram","Facebook","Google Drive","YouTube","WhatsApp","Telegram","Otros enlaces","Textos"};
 static final Pattern URL=Pattern.compile("(?i)https?://[^\\s<>\\\"\\u0000-\\u001f]+");
 static boolean host(String h,String d){return h.equals(d)||h.endsWith("."+d);}
 static String detect(String text){
  Matcher m=URL.matcher(text);boolean link=false;
  while(m.find()){link=true;try{String h=URI.create(m.group()).getHost();if(h==null)continue;h=h.toLowerCase(Locale.ROOT);
   if(host(h,"tiktok.com"))return NAMES[0];if(host(h,"instagram.com")||host(h,"instagr.am"))return NAMES[1];
   if(host(h,"facebook.com")||host(h,"fb.com")||host(h,"fb.watch")||host(h,"fb.me"))return NAMES[2];
   if(host(h,"drive.google.com"))return NAMES[3];if(host(h,"youtube.com")||host(h,"youtu.be"))return NAMES[4];
   if(host(h,"whatsapp.com")||host(h,"wa.me"))return NAMES[5];if(host(h,"t.me")||host(h,"telegram.me")||host(h,"telegram.org"))return NAMES[6];
  }catch(IllegalArgumentException ignored){}}
  return link?NAMES[7]:NAMES[8];
 }
}
