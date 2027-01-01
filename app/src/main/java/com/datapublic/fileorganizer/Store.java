package com.datapublic.fileorganizer;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;

final class Store extends SQLiteOpenHelper {
    static final long INBOX=-1, ROOT=0;
    final Context context;final File objects;
    static class Item {
        long id,parent,bytes,date; String name,comment,key,mime,source;boolean folder,favorite;
        Item(Cursor c){id=c.getLong(0);parent=c.getLong(1);name=c.getString(2);folder=c.getInt(3)==1;key=c.getString(4);mime=c.getString(5);bytes=c.getLong(6);comment=c.getString(7);date=c.getLong(8);favorite=c.getInt(9)==1;source=c.getString(10);}
    }
    Store(Context c){super(c,"organizer.db",null,1);context=c;objects=new File(c.getFilesDir(),"objects");objects.mkdirs();}
    public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE items(id INTEGER PRIMARY KEY,parent INTEGER NOT NULL,name TEXT NOT NULL,folder INTEGER NOT NULL,key TEXT NOT NULL DEFAULT '',mime TEXT NOT NULL DEFAULT '',bytes INTEGER NOT NULL DEFAULT 0,comment TEXT NOT NULL DEFAULT '',date INTEGER NOT NULL,favorite INTEGER NOT NULL DEFAULT 0,source TEXT NOT NULL DEFAULT '',UNIQUE(parent,name))");}
    public void onUpgrade(SQLiteDatabase db,int old,int v){}
    synchronized List<Item> list(String where,String...args){List<Item> a=new ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM items WHERE "+where+" ORDER BY folder DESC,name COLLATE NOCASE",args)){while(c.moveToNext())a.add(new Item(c));}return a;}
    List<Item> children(long p){return list("parent=?",Long.toString(p));}
    Item get(long id){List<Item> l=list("id=?",Long.toString(id));return l.isEmpty()?null:l.get(0);}
    static String clean(String name){name=name.replaceAll("[/\\\\\\p{Cntrl}]","_").trim();return name.isEmpty()||name.equals(".")||name.equals("..")?"Archivo":name;}
    String unique(long p,String name,long except){String base=clean(name),result=base;int x=2;while(true){List<Item> l=list("parent=? AND name=? AND id!=?",Long.toString(p),result,Long.toString(except));if(l.isEmpty())return result;int dot=base.lastIndexOf('.');result=dot>0?base.substring(0,dot)+" ("+(x++)+")"+base.substring(dot):base+" ("+(x++)+")";}}
    synchronized long folder(long parent,String name){ContentValues v=new ContentValues();v.put("parent",parent);v.put("name",unique(parent,name,-1));v.put("folder",1);v.put("date",System.currentTimeMillis());return getWritableDatabase().insertOrThrow("items",null,v);}
    synchronized void receive(Uri uri,String source)throws IOException{
        String name=null;try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}
        if(name==null)name=uri.getLastPathSegment();if(name==null)name="Archivo";
        String key=UUID.randomUUID().toString();File f=new File(objects,key);boolean done=false;
        try{try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){if(in==null)throw new IOException("No se puede leer");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
            ContentValues v=new ContentValues();v.put("parent",INBOX);v.put("name",unique(INBOX,name,-1));v.put("folder",0);v.put("key",key);String mime=context.getContentResolver().getType(uri);v.put("mime",mime==null?"application/octet-stream":mime);v.put("bytes",f.length());v.put("date",System.currentTimeMillis());v.put("source",source);getWritableDatabase().insertOrThrow("items",null,v);done=true;
        }finally{if(!done)f.delete();}
    }
    synchronized void set(long id,String col,String value){ContentValues v=new ContentValues();v.put(col,value);getWritableDatabase().update("items",v,"id=?",new String[]{Long.toString(id)});}
    boolean descendant(long target,long ancestor){while(target>0){if(target==ancestor)return true;Item i=get(target);if(i==null)break;target=i.parent;}return false;}
    synchronized void move(Collection<Long> ids,long p){SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{for(long id:ids){Item i=get(id);if(i==null)continue;if(i.folder&&(p==INBOX||descendant(p,id)))throw new IllegalArgumentException("Destino no válido");ContentValues v=new ContentValues();v.put("parent",p);v.put("name",unique(p,i.name,id));db.update("items",v,"id=?",new String[]{Long.toString(id)});}db.setTransactionSuccessful();}finally{db.endTransaction();}}
    synchronized void remove(long id){Item i=get(id);if(i==null)return;for(Item c:children(id))remove(c.id);getWritableDatabase().delete("items","id=?",new String[]{Long.toString(id)});if(!i.folder)new File(objects,i.key).delete();}
    String path(long id){if(id==INBOX)return "Bandeja";if(id==ROOT)return "";Item i=get(id);return i==null?"":path(i.parent)+"/"+i.name;}
    int count(long p){int n=0;for(Item i:children(p))n+=i.folder?count(i.id):1;return n;}
    synchronized void collect(long parent,String prefix,List<Archive.Entry> out){for(Item i:children(parent)){String name=prefix+i.name;if(i.folder){out.add(new Archive.Entry(name+"/",null,""));collect(i.id,name+"/",out);}else out.add(new Archive.Entry(name,new File(objects,i.key),i.comment));}}
    Uri uri(String key,String name,String mime){return new Uri.Builder().scheme("content").authority("com.datapublic.fileorganizer.files").appendPath(key).appendPath(name).appendQueryParameter("mime",mime).build();}
}
