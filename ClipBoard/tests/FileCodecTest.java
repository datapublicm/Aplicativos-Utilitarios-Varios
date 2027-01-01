package com.datapublicm.clipboard;
import java.util.*;
import java.nio.file.*;
public class FileCodecTest {
 public static void main(String[] args)throws Exception{
  List<String[]> rows=Arrays.asList(FileCodec.HEAD,new String[]{"15/12/2026","13:36:48","https://vt.tiktok.com/x/\nLínea, \"ñ\" & <texto>","TikTok","Serie Dragon","Saga Z","[{\"name\":\"Saga Z\"}]","1797340000000"},new String[]{"15/12/2026","13:36:49","=1+1","Textos","","","[]","1797340001000"});
  for(char sep:new char[]{',','\t'}){List<String[]> actual=FileCodec.parse(FileCodec.utf(FileCodec.delimited(rows,sep)),sep);for(int i=0;i<rows.size();i++)if(!Arrays.equals(rows.get(i),actual.get(i)))throw new AssertionError("Delimited round trip");}
  byte[] x=FileCodec.xlsx(rows);Files.write(Paths.get("/tmp/clipboard-test.xlsx"),x);
  List<String[]> y=FileCodec.readXlsx(x);for(int i=0;i<rows.size();i++)if(!Arrays.equals(rows.get(i),y.get(i)))throw new AssertionError("Excel round trip");
  FileCodec.validateRows(rows,false);
  bad(()->FileCodec.validateRows(Arrays.asList(new String[]{"Texto","Otra"},new String[]{"a","b"}),true));
  bad(()->FileCodec.validateRows(Arrays.asList(FileCodec.HEAD,new String[]{"15/12/2026","13:36:48","a"}),false));
  bad(()->FileCodec.readXlsx(Arrays.copyOf(x,x.length-10)));
  java.io.ByteArrayOutputStream zip=new java.io.ByteArrayOutputStream();
  try(java.util.zip.ZipOutputStream z=new java.util.zip.ZipOutputStream(zip)){z.putNextEntry(new java.util.zip.ZipEntry("Gym/Ejercicios/Fotos/Registros.xlsx"));z.write(x);z.closeEntry();z.putNextEntry(new java.util.zip.ZipEntry("Trabajo/Registros.csv"));z.write(FileCodec.delimited(rows,','));z.closeEntry();}
  Map<String,byte[]> entries=FileCodec.archive(zip.toByteArray());if(entries.size()!=2)throw new AssertionError("ZIP structure");FileCodec.validateRows(FileCodec.readXlsx(entries.get("Gym/Ejercicios/Fotos/Registros.xlsx")),false);FileCodec.validateRows(FileCodec.parse(FileCodec.utf(entries.get("Trabajo/Registros.csv")),','),true);
  zip.reset();try(java.util.zip.ZipOutputStream z=new java.util.zip.ZipOutputStream(zip)){z.putNextEntry(new java.util.zip.ZipEntry("../evil.txt"));z.write(65);z.closeEntry();}bad(()->FileCodec.archive(zip.toByteArray()));
  System.out.println("Strict headers, corrupt ZIP, recursive paths and traversal rejection passed");
  System.out.println("TXT, CSV, XLSX round-trip passed (multiline, accents, quotes, hierarchy, formula-like text)");
 }
 interface Task{void run()throws Exception;}
 static void bad(Task t)throws Exception{try{t.run();}catch(Exception expected){return;}throw new AssertionError("Invalid input accepted");}
}