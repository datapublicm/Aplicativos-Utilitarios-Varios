package com.datapublicm.apkextractor;
import java.io.*;import java.nio.file.*;import java.util.*;import java.util.zip.*;
public class ExportEngineTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static File fixture(File folder,String name,int value)throws Exception{File f=new File(folder,name);try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){for(String n:new String[]{"AndroidManifest.xml","classes.dex"}){z.putNextEntry(new ZipEntry(n));z.write(new byte[]{1,2,3,(byte)value});z.closeEntry();}}return f;}
 public static void main(String[] args)throws Exception{File dir=Files.createTempDirectory("test-export").toFile();File source=new File(dir,"source");source.mkdir();File base=fixture(source,"base.apk",1),s1=fixture(source,"split_config.arm64_v8a.apk",2),s2=fixture(source,"split_config.es.apk",3);ExportEngine.Progress progress=(a,b)->check(a<=b);File simple=new File(dir,"simple.apk");ExportEngine.export(base,Collections.emptyList(),false,simple,progress);check(Arrays.equals(Files.readAllBytes(base.toPath()),Files.readAllBytes(simple.toPath())));File multi=new File(dir,"all.apks");ExportEngine.export(base,Arrays.asList(s1,s2),true,multi,progress);try(ZipFile z=new ZipFile(multi)){check(z.size()==3);for(File f:new File[]{base,s1,s2})try(InputStream in=z.getInputStream(z.getEntry(f.getName()))){check(Arrays.equals(in.readAllBytes(),Files.readAllBytes(f.toPath())));}}
 File invalid=new File(dir,"invalid.apk");try{ExportEngine.export(base,Arrays.asList(s1),false,invalid,progress);throw new AssertionError();}catch(IOException expected){check(!invalid.exists());}
 File broken=new File(source,"broken.apk");Files.write(broken.toPath(),new byte[]{1,2,3});try{ExportEngine.export(base,Arrays.asList(broken),true,invalid,progress);throw new AssertionError();}catch(IOException expected){check(!invalid.exists());}
 try{ExportEngine.export(base,Collections.emptyList(),false,invalid,(a,b)->{throw new IOException("cancel");});throw new AssertionError();}catch(IOException expected){check(!invalid.exists());}
 check(dir.listFiles(f->f.getName().endsWith(".tmp")).length==0);check(!ExportEngine.safeName("a/b", "com.foo","1").contains("/"));System.out.println("APK byte-identical, APKS base and every split byte-identical, incomplete APK rejected, damaged input rejected, cancellation cleanup passed");
 }
}
