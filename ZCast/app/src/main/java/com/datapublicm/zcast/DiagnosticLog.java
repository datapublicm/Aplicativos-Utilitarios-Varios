package com.datapublicm.zcast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
final class DiagnosticLog {
 private static File file; private static boolean enabled;
 static synchronized void init(File f,boolean on){file=f;enabled=on;}
 static synchronized void enable(boolean on){if(!on)event("diagnostic disabled");enabled=on;if(on)event("diagnostic enabled V01.01.10");}
 static synchronized void event(String action){if(!enabled||file==null)return;try{if(file.length()>1024*1024){try(RandomAccessFile r=new RandomAccessFile(file,"rw")){r.seek(r.length()-512*1024);r.readLine();byte[] rest=new byte[(int)(r.length()-r.getFilePointer())];r.readFully(rest);r.seek(0);r.write(rest);r.setLength(rest.length);}}try(OutputStream out=new FileOutputStream(file,true)){out.write((new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z",Locale.ROOT).format(new Date())+" | "+action.replaceAll("[\\r\\n]"," ")+"\n").getBytes(StandardCharsets.UTF_8));}}catch(IOException ignored){}}
 static void failure(String action,Exception e){event(action+" exception="+e.getClass().getSimpleName()+(e instanceof Dlna.SoapException?" "+e.getMessage():""));}
 static synchronized void copy(OutputStream out)throws IOException{if(file!=null&&file.exists())try(InputStream in=new FileInputStream(file)){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);}}
 static synchronized void clear()throws IOException{if(file!=null&&file.exists()&&!file.delete())throw new IOException("No se pudo limpiar");}
}
