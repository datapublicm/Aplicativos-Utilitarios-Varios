package com.datapublicm.apkextractor;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;

final class ExportEngine {
 interface Progress {void update(long done,long total)throws IOException;}
 static final class Result {final File file;final byte[] digest; Result(File file,byte[] digest){this.file=file;this.digest=digest;}}
 static MessageDigest sha(){try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
 static byte[] copy(InputStream in,OutputStream out,Progress progress,long offset,long total)throws IOException{
  MessageDigest d=sha(); byte[] buffer=new byte[65536];long done=offset;for(int n;(n=in.read(buffer))!=-1;){out.write(buffer,0,n);d.update(buffer,0,n);done+=n;progress.update(done,total);}return d.digest();
 }
 static byte[] digest(InputStream in)throws IOException{return copy(in,new OutputStream(){public void write(int b){}public void write(byte[] b,int o,int n){}},(a,b)->{},0,0);}
 static void verifyZip(File file)throws IOException{
  try(ZipFile z=new ZipFile(file)){Set<String> names=new HashSet<>();Enumeration<? extends ZipEntry> all=z.entries();byte[] buf=new byte[65536];while(all.hasMoreElements()){ZipEntry e=all.nextElement();if(!names.add(e.getName()))throw new IOException("Entrada duplicada");if(e.isDirectory())continue;CRC32 crc=new CRC32();long size=0;try(InputStream in=z.getInputStream(e)){for(int n;(n=in.read(buf))!=-1;){crc.update(buf,0,n);size+=n;}}if(size!=e.getSize()||crc.getValue()!=e.getCrc())throw new IOException("CRC incorrecto");}if(!names.contains("AndroidManifest.xml"))throw new IOException("APK inválido");}
 }
 static Result export(File base,List<File> splits,boolean bundle,File target,Progress progress)throws IOException{
  if(!bundle&&!splits.isEmpty())throw new IOException("Esta aplicación contiene splits. Usa APKS.");
  LinkedHashMap<String,File> files=new LinkedHashMap<>();files.put("base.apk",base);for(File f:splits){String n=f.getName();if(!n.matches("[A-Za-z0-9_.-]+\\.apk")||files.putIfAbsent(n,f)!=null)throw new IOException("Nombre de split inválido o duplicado");}
  long total=0;for(File f:files.values()){if(!f.isFile()||f.length()==0)throw new IOException("APK no disponible");total+=f.length();}
  File temp=File.createTempFile("export-", ".tmp",target.getParentFile());boolean success=false;try{
   Map<String,byte[]> expected=new LinkedHashMap<>();
   if(bundle){try(ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))){out.setLevel(Deflater.NO_COMPRESSION);long pos=0;for(Map.Entry<String,File> e:files.entrySet()){verifyZip(e.getValue());out.putNextEntry(new ZipEntry(e.getKey()));try(InputStream in=new FileInputStream(e.getValue())){expected.put(e.getKey(),copy(in,out,progress,pos,total));}out.closeEntry();pos+=e.getValue().length();}}
    try(ZipFile z=new ZipFile(temp)){if(z.size()!=expected.size())throw new IOException("Faltan componentes");for(Map.Entry<String,byte[]> e:expected.entrySet()){ZipEntry part=z.getEntry(e.getKey());if(part==null)throw new IOException("Falta un split");try(InputStream in=z.getInputStream(part)){if(!Arrays.equals(e.getValue(),digest(in)))throw new IOException("Split dañado");}}}
   }else{verifyZip(base);byte[] original;try(InputStream in=new FileInputStream(base);OutputStream out=new FileOutputStream(temp)){original=copy(in,out,progress,0,total);}try(InputStream in=new FileInputStream(temp)){if(!Arrays.equals(original,digest(in)))throw new IOException("APK dañado");}verifyZip(temp);}
   progress.update(total,total);byte[] hash;try(InputStream in=new FileInputStream(temp)){hash=digest(in);}if(target.exists()||!temp.renameTo(target))throw new IOException("No se pudo guardar el archivo");success=true;return new Result(target,hash);
  }finally{if(!success)temp.delete();}
 }
 static String safeName(String label,String packageName,String version){String s=(label+"_"+packageName+"_"+version).replaceAll("[^\\p{L}\\p{N}._-]+","_");return s.length()>150?s.substring(0,150):s;}
}
