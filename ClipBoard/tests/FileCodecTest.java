package com.datapublicm.clipboard;
import java.util.*;
import java.nio.file.*;
public class FileCodecTest {
 public static void main(String[] args)throws Exception{
  List<String[]> rows=Arrays.asList(FileCodec.HEAD,new String[]{"15/12/2026","13:36:48","https://vt.tiktok.com/x/\nLínea, \"ñ\" & <texto>","TikTok","Serie Dragon","Saga Z","[{\"name\":\"Saga Z\"}]","1797340000000"},new String[]{"15/12/2026","13:36:49","=1+1","Textos","","","[]","1797340001000"});
  for(char sep:new char[]{',','\t'}){List<String[]> actual=FileCodec.parse(FileCodec.utf(FileCodec.delimited(rows,sep)),sep);for(int i=0;i<rows.size();i++)if(!Arrays.equals(rows.get(i),actual.get(i)))throw new AssertionError("Delimited round trip");}
  byte[] x=FileCodec.xlsx(rows);Files.write(Paths.get("/tmp/clipboard-test.xlsx"),x);
  List<String[]> y=FileCodec.readXlsx(x);for(int i=0;i<rows.size();i++)if(!Arrays.equals(rows.get(i),y.get(i)))throw new AssertionError("Excel round trip");
  System.out.println("TXT, CSV, XLSX round-trip passed (multiline, accents, quotes, hierarchy, formula-like text)");
 }
}