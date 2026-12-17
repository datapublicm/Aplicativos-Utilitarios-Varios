package com.datapublicm.screencast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

final class LocalServer implements Closeable {
 private final ServerSocket server;
 private final Set<Socket> clients=Collections.synchronizedSet(new HashSet<>());
 private final ExecutorService workers=Executors.newFixedThreadPool(4);
 private final String token;
 private volatile boolean running=true;
 private volatile byte[] frame;
 private volatile int viewers=0;
 private final Object lock=new Object();
 LocalServer(InetAddress address,int port)throws IOException{
  byte[] random=new byte[16];new SecureRandom().nextBytes(random);StringBuilder b=new StringBuilder();for(byte v:random)b.append(String.format(Locale.ROOT,"%02x",v&255));token=b.toString();
  server=new ServerSocket();server.bind(new InetSocketAddress(address,port),8);
  Thread thread=new Thread(this::accept,"ScreenCast HTTP");thread.setDaemon(true);thread.start();
 }
 String url(){return "http://"+server.getInetAddress().getHostAddress()+":"+server.getLocalPort()+"/"+token+"/";}
 int viewers(){return viewers;}
 void publish(byte[] jpeg){frame=jpeg;synchronized(lock){lock.notifyAll();}}
 void accept(){while(running){try{Socket s=server.accept();s.setSoTimeout(5000);s.setTcpNoDelay(true);synchronized(clients){if(!running||clients.size()>=4){s.close();continue;}clients.add(s);}try{workers.execute(()->serve(s));}catch(RejectedExecutionException e){clients.remove(s);s.close();}}catch(IOException e){if(running)close();}}}
 static String line(InputStream in)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();int c;while((c=in.read())!=-1){if(c=='\n')break;if(c!='\r')b.write(c);if(b.size()>4096)throw new IOException("Header too long");}return c==-1&&b.size()==0?null:b.toString("US-ASCII");}
 static void write(OutputStream out,String s)throws IOException{out.write(s.getBytes(StandardCharsets.UTF_8));}
 static void response(OutputStream out,String status,String type,byte[] body)throws IOException{write(out,"HTTP/1.1 "+status+"\r\nContent-Type: "+type+"\r\nContent-Length: "+body.length+"\r\nCache-Control: no-store\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\nX-Frame-Options: DENY\r\n\r\n");out.write(body);out.flush();}
 void serve(Socket s){try(Socket client=s;InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=new BufferedOutputStream(s.getOutputStream())){
  String first=line(in);if(first==null)return;String[] a=first.split(" ");if(a.length!=3||!a[0].equals("GET")){response(out,"405 Method Not Allowed","text/plain",new byte[0]);return;}
  for(int i=0;i<50;i++){String h=line(in);if(h==null)return;if(h.isEmpty())break;if(i==49)return;}
  String path="/"+token+"/";
  if(a[1].equals(path)){String page="<!doctype html><html lang='es'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>ScreenCast local</title><style>*{box-sizing:border-box}body{margin:0;background:#111a2a;color:white;font:16px Arial;text-align:center}header{padding:12px}button{padding:9px 15px;border:0;border-radius:8px;background:#0769e8;color:white;font:inherit}img{display:block;margin:auto;max-width:100%;height:calc(100vh - 100px);object-fit:contain}#screen:fullscreen{background:#111a2a;display:grid;place-items:center}#screen:fullscreen img{height:100vh}</style><header><strong>ScreenCast · Wi-Fi local</strong> <button onclick=\"document.getElementById('screen').requestFullscreen()\">Pantalla completa</button><p id='msg'>Esperando pantalla del celular…</p></header><div id='screen'><img id='video' alt='Pantalla compartida' src='stream'></div><script>const v=document.getElementById('video'),m=document.getElementById('msg');v.onload=()=>m.textContent='Proyección local activa';v.onerror=()=>{m.textContent='Conexión interrumpida. Comprueba el APK y recarga la página.'};</script></html>";response(out,"200 OK","text/html; charset=utf-8",page.getBytes(StandardCharsets.UTF_8));}
  else if(a[1].equals(path+"stream")){synchronized(lock){if(viewers>=1){response(out,"409 Conflict","text/plain","Ya existe un receptor conectado".getBytes(StandardCharsets.UTF_8));return;}viewers++;}try{write(out,"HTTP/1.1 200 OK\r\nContent-Type: multipart/x-mixed-replace; boundary=frame\r\nCache-Control: no-store\r\nConnection: close\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\n\r\n");out.flush();byte[] last=null;while(running){byte[] f=frame;if(f==null||f==last){synchronized(lock){lock.wait(1000);}continue;}last=f;write(out,"--frame\r\nContent-Type: image/jpeg\r\nContent-Length: "+f.length+"\r\n\r\n");out.write(f);write(out,"\r\n");out.flush();}}finally{synchronized(lock){viewers--;}}}
  else response(out,"404 Not Found","text/plain","Enlace no válido".getBytes(StandardCharsets.UTF_8));
 }catch(Exception ignored){}finally{clients.remove(s);}}
 @Override public void close(){running=false;try{server.close();}catch(IOException ignored){}synchronized(clients){for(Socket s:clients)try{s.close();}catch(IOException ignored){}clients.clear();}synchronized(lock){lock.notifyAll();}workers.shutdownNow();frame=null;}
}
