package com.datapublicm.screencast;
import java.io.*;
import java.nio.charset.StandardCharsets;
final class BtProtocol {
 static final int MAX=512*1024;
 static void hello(OutputStream out,String code)throws IOException{
  if(!code.matches("[0-9]{6}"))throw new IOException("Codigo invalido");
  out.write(("SCBT1"+code).getBytes(StandardCharsets.US_ASCII));out.flush();
 }
 static void frame(DataOutputStream out,byte[] jpeg)throws IOException{
  if(jpeg==null||jpeg.length<4||jpeg.length>MAX)throw new IOException("Imagen invalida");
  out.writeInt(jpeg.length);out.write(jpeg);out.flush();
 }
}
