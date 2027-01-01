package com.datapublic.fileorganizer;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;
public class ArchiveTest{
 public static void main(String[] args)throws Exception{
  File f=File.createTempFile("foto",".jpg");Files.write(f.toPath(),new byte[]{1,2,3});
  List<Archive.Entry> entries=Arrays.asList(new Archive.Entry("Fotos diciembre/",null,""),new Archive.Entry("Fotos diciembre/foto.jpg",f,"Pectoral"),new Archive.Entry("Rutinas/",null,""),new Archive.Entry("Rutinas/plan.pdf",f,"Plan"));
  ByteArrayOutputStream out=new ByteArrayOutputStream();Archive.write(out,entries);
  Map<String,byte[]> found=new HashMap<>();
  try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry e;while((e=z.getNextEntry())!=null)found.put(e.getName(),z.readAllBytes());}
  String notes=new String(found.get("Comentarios.txt"),StandardCharsets.UTF_8);
  if(found.size()!=5||!Arrays.equals(found.get("Fotos diciembre/foto.jpg"),new byte[]{1,2,3})||!notes.contains("Fotos diciembre/foto.jpg\nComentario: Pectoral")||!notes.contains("Rutinas/plan.pdf\nComentario: Plan"))throw new AssertionError();
  out.reset();Archive.write(out,Collections.singletonList(new Archive.Entry("foto.jpg",f,"Pectoral")));
  try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))){ZipEntry e;while((e=z.getNextEntry())!=null)if(e.getName().equals("Comentarios.txt")){String n=new String(z.readAllBytes(),StandardCharsets.UTF_8);if(n.contains("Rutinas")||!n.contains("foto.jpg"))throw new AssertionError();}}
  f.delete();System.out.println("ZIP recursive and subtree tests passed");
 }
}
