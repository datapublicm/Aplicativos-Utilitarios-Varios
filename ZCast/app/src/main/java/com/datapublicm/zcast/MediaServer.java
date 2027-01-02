package com.datapublicm.zcast;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
final class MediaServer implements Closeable {
 private final ServerSocket server=new ServerSocket();
 private final ExecutorService workers=Executors.newFixedThreadPool(4);
 private final Set<Socket> clients=Collections.synchronizedSet(new HashSet<>());
 private final String token=UUID.randomUUID().toString().replace("-","");
 private volatile boolean running=true;
 private volatile File file;
 private volatile String mime="",link="";
 volatile long position=0,duration=0,lastReport=0; volatile boolean playing=false,ended=false; private volatile String command="0|none|0"; private long sequence=0;
 synchronized void command(String action,long arg){command=(++sequence)+"|"+action+"|"+arg;}
 MediaServer(InetAddress address,int port)throws IOException {server.bind(new InetSocketAddress(address,port),8);Thread thread=new Thread(this::accept,"ZCast content");thread.setDaemon(true);thread.start();}
 String url(){return "http://"+server.getInetAddress().getHostAddress()+":"+server.getLocalPort()+"/"+token+"/";}
 String media(){return url()+"media";}
 void select(File f,String type){file=f;mime=type;link="";position=duration=0;playing=ended=false;lastReport=0;}
 void selectLink(String url){if(!validLink(url))throw new IllegalArgumentException("Usa un enlace HTTP o HTTPS");link=url;file=null;mime="";}
 static boolean validLink(String s){try{URI u=new URI(s);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getUserInfo()==null;}catch(Exception e){return false;}}
 void accept(){while(running)try{Socket s=server.accept();s.setSoTimeout(10000);synchronized(clients){if(!running||clients.size()>=8){s.close();continue;}clients.add(s);}workers.execute(()->serve(s));}catch(Exception e){if(running)close();}}
 void serve(Socket s){try(Socket socket=s;InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=new BufferedOutputStream(s.getOutputStream())){
  String first=LocalServer.line(in);if(first==null)return;String[] a=first.split(" ");if(a.length!=3)return;String range=null;for(int i=0;i<50;i++){String h=LocalServer.line(in);if(h==null)return;if(h.isEmpty())break;if(h.toLowerCase(Locale.ROOT).startsWith("range:"))range=h.substring(6).trim();if(i==49)return;}
  String path="/"+token+"/";boolean head=a[0].equals("HEAD");if(!head&&!a[0].equals("GET")){LocalServer.response(out,"405 Method Not Allowed","text/plain",new byte[0]);return;}
  if(a[1].equals(path)){String html="<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'><title>ZCast</title><style>body{background:#031d17;color:white;text-align:center;font:20px Arial}main{min-height:80vh;display:grid;place-items:center}video,img{max-width:95vw;max-height:85vh}a,button{background:#0a9e5a;color:white;padding:14px;border-radius:8px}</style><h2>ZCast · Receptor</h2><main id='content'></main><button onclick='document.documentElement.requestFullscreen()'>Pantalla completa</button><script>let previous='';async function poll(){try{let r=await fetch('state',{cache:'no-store'}),v=await r.text();if(v===previous)return;previous=v;let m=document.getElementById('content');m.replaceChildren();let k=v.indexOf('\\n'),type=v.substring(0,k),url=v.substring(k+1);if(type==='link'){let a=document.createElement('a');a.href=url;a.target='_blank';a.rel='noopener noreferrer';a.textContent='Abrir contenido';m.append(a)}else if(type){let e=document.createElement(type.startsWith('image/')?'img':type.startsWith('audio/')?'audio':'video');e.src='media?v='+Date.now();e.controls=true;e.autoplay=true;m.append(e)}else m.textContent='Esperando contenido del celular…'}catch(e){document.getElementById('content').textContent='Conexión interrumpida'}}let last='';async function controls(){try{let e=document.querySelector('video,audio'),r=await fetch('command',{cache:'no-store'}),v=await r.text();if(e&&v!==last){last=v;let a=v.split('|'),n=Number(a[2]);if(a[1]==='play')e.play().catch(()=>{});if(a[1]==='pause')e.pause();if(a[1]==='seek')e.currentTime=n/1000;if(a[1]==='volume')e.volume=n/100;if(a[1]==='repeat')e.loop=n===1}if(e)await fetch('report?'+Math.round(e.currentTime*1000)+'&'+Math.round((Number.isFinite(e.duration)?e.duration:0)*1000)+'&'+(!e.paused?1:0)+'&'+(e.ended?1:0),{cache:'no-store'})}catch(e){}}setInterval(controls,800);setInterval(poll,1000);poll()</script>";LocalServer.response(out,"200 OK","text/html; charset=utf-8",html.getBytes(StandardCharsets.UTF_8));}
  else if(a[1].equals(path+"command")){LocalServer.response(out,"200 OK","text/plain",command.getBytes(StandardCharsets.UTF_8));}
  else if(a[1].startsWith(path+"report?")){try{String[] v=a[1].substring((path+"report?").length()).split("&");position=Math.max(0,Long.parseLong(v[0]));duration=Math.max(0,Long.parseLong(v[1]));playing="1".equals(v[2]);ended="1".equals(v[3]);lastReport=System.currentTimeMillis();}catch(Exception ignored){}LocalServer.response(out,"200 OK","text/plain",new byte[0]);}
  else if(a[1].equals(path+"state")){String content=link.isEmpty()?mime+"\n"+(file==null?"":file.getName()):"link\n"+link;LocalServer.response(out,"200 OK","text/plain; charset=utf-8",content.getBytes(StandardCharsets.UTF_8));}
  else if(a[1].split("\\?",2)[0].equals(path+"media")){File f=file;String type=mime;if(f==null||!f.isFile()){LocalServer.response(out,"404 Not Found","text/plain",new byte[0]);return;}
   try(RandomAccessFile rf=new RandomAccessFile(f,"r")){long length=rf.length();long[] bounds=range(range,length);if(bounds==null){LocalServer.write(out,"HTTP/1.1 416 Range Not Satisfiable\r\nContent-Range: bytes */"+length+"\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");out.flush();return;}long begin=bounds[0],end=bounds[1],count=end-begin+1;LocalServer.write(out,"HTTP/1.1 "+(range==null?"200 OK":"206 Partial Content")+"\r\nContent-Type: "+type+"\r\nContent-Length: "+count+"\r\nAccept-Ranges: bytes\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nConnection: close\r\n"+(range==null?"":"Content-Range: bytes "+begin+"-"+end+"/"+length+"\r\n")+"\r\n");if(!head){rf.seek(begin);byte[] buf=new byte[65536];while(count>0){int n=rf.read(buf,0,(int)Math.min(buf.length,count));if(n<0)break;out.write(buf,0,n);count-=n;}}out.flush();}}
  else LocalServer.response(out,"404 Not Found","text/plain",new byte[0]);
 }catch(Exception ignored){}finally{clients.remove(s);}}
 static long[] range(String r,long n){if(n<=0)return null;if(r==null)return new long[]{0,n-1};try{if(!r.matches("bytes=[0-9]*-[0-9]*"))return null;String[] p=r.substring(6).split("-",-1);long b,e;if(p[0].isEmpty()){long suffix=Long.parseLong(p[1]);if(suffix<=0)return null;b=Math.max(0,n-suffix);e=n-1;}else{b=Long.parseLong(p[0]);e=p[1].isEmpty()?n-1:Math.min(n-1,Long.parseLong(p[1]));}return b>=0&&b<=e&&b<n?new long[]{b,e}:null;}catch(Exception ex){return null;}}
 public void close(){running=false;try{server.close();}catch(IOException ignored){}synchronized(clients){for(Socket s:clients)try{s.close();}catch(IOException ignored){}clients.clear();}workers.shutdownNow();}
}

