package com.datapublicm.clipboard;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;
import java.util.*;
public final class ExportProvider extends ContentProvider {
 public boolean onCreate(){return true;}
 File file(Uri u)throws FileNotFoundException{List<String> p=u.getPathSegments();if(p.size()!=2||!p.get(0).matches("[a-f0-9-]{36}")||!p.get(1).matches("[A-Za-z0-9_.-]{1,120}"))throw new FileNotFoundException();File f=new File(new File(new File(getContext().getCacheDir(),"exports"),p.get(0)),p.get(1));if(!f.isFile())throw new FileNotFoundException();return f;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{if(!"r".equals(mode))throw new FileNotFoundException();return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);}
 public String getType(Uri u){String n=u.getLastPathSegment();if(n==null)return "application/octet-stream";if(n.endsWith(".zip"))return "application/zip";if(n.endsWith(".xlsx"))return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";if(n.endsWith(".csv"))return "text/csv";if(n.endsWith(".clipjson"))return "application/json";return "text/plain";}
 public Cursor query(Uri u,String[] projection,String s,String[] args,String order){try{File f=file(u);String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;MatrixCursor c=new MatrixCursor(cols);Object[] v=new Object[cols.length];for(int i=0;i<cols.length;i++)v[i]=OpenableColumns.DISPLAY_NAME.equals(cols[i])?f.getName():OpenableColumns.SIZE.equals(cols[i])?f.length():null;c.addRow(v);return c;}catch(FileNotFoundException e){return null;}}
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
