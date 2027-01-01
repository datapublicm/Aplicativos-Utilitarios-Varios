package com.datapublic.fileorganizer;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.charset.StandardCharsets;

final class Archive {
    static final class Entry {
        final String path, comment; final File file;
        Entry(String p, File f, String c){path=p;file=f;comment=c;}
    }
    static void write(OutputStream out,List<Entry> entries) throws IOException {
        Set<String> paths=new HashSet<>();
        for(Entry e:entries) {
            if(e.path.isEmpty()||e.path.startsWith("/")||e.path.contains("\\")||Arrays.asList(e.path.split("/")).contains("..")||!paths.add(e.path))
                throw new IOException("Ruta duplicada o no válida: "+e.path);
        }
        String notes="Comentarios.txt", alternate="Comentarios (archivo).txt"; int n=2;
        while(paths.contains(alternate)||paths.contains(alternate+"/")) alternate="Comentarios (archivo "+(n++)+").txt";
        StringBuilder comments=new StringBuilder();
        try(ZipOutputStream zip=new ZipOutputStream(out)) {
            byte[] buffer=new byte[65536];
            for(Entry e:entries){
                String path=e.path.equals(notes)||e.path.startsWith(notes+"/")?alternate+e.path.substring(notes.length()):e.path;
                zip.putNextEntry(new ZipEntry(path));
                if(e.file!=null){
                    try(InputStream in=new FileInputStream(e.file)){int count;while((count=in.read(buffer))!=-1)zip.write(buffer,0,count);}
                    comments.append("Archivo: ").append(path).append("\nComentario: ").append(e.comment.isEmpty()?"(Sin comentario)":e.comment).append("\n\n");
                }
                zip.closeEntry();
            }
            zip.putNextEntry(new ZipEntry(notes));zip.write(comments.toString().getBytes(StandardCharsets.UTF_8));zip.closeEntry();
        }
    }
}
