package com.datapublicm.screencast;
import android.bluetooth.*;
import android.os.*;
import java.io.*;
import java.util.*;
final class BtSender implements Closeable {
 static final UUID SPP=UUID.fromString("8bb4d6a1-7d2d-4d8c-8ed0-6bc8341e9d74");
 final Handler main=new Handler(Looper.getMainLooper());
 final Object lock=new Object();final BluetoothSocket socket;final Runnable ready;final java.util.function.Consumer<String> failed;
 volatile boolean closed=false,connected=false;volatile byte[] frame;
 final Runnable timeout=this::expire;
 void expire(){if(!connected&&!closed){failed.accept("Bluetooth: tiempo de conexion agotado");close();}}
 BtSender(BluetoothDevice device,String code,Runnable ok,java.util.function.Consumer<String> err)throws IOException{
  ready=ok;failed=err;socket=device.createRfcommSocketToServiceRecord(SPP);main.postDelayed(timeout,30000);
  new Thread(()->run(code),"ScreenCast Bluetooth").start();
 }
 void run(String code){try{socket.connect();DataOutputStream out=new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));BtProtocol.hello(out,code);
  if(socket.getInputStream().read()!=6)throw new IOException("Codigo incorrecto o receptor no disponible");
  if(closed)return;connected=true;main.removeCallbacks(timeout);main.post(()->{if(!closed)ready.run();});
  byte[] last=null;while(!closed){byte[] f=frame;if(f==null||f==last){synchronized(lock){lock.wait(500);}continue;}BtProtocol.frame(out,f);last=f;}
 }catch(Exception e){if(!closed)main.post(()->{if(!closed)failed.accept("Bluetooth: "+(e.getMessage()==null?"conexion interrumpida":e.getMessage()));});}finally{try{socket.close();}catch(IOException ignored){}connected=false;}}
 void publish(byte[] data){if(!closed){frame=data;synchronized(lock){lock.notifyAll();}}}
 public void close(){closed=true;connected=false;main.removeCallbacks(timeout);try{socket.close();}catch(IOException ignored){}synchronized(lock){lock.notifyAll();}frame=null;}
}
