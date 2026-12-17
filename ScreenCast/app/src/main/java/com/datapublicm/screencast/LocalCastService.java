package com.datapublicm.screencast;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.util.*;

public class LocalCastService extends Service {
 static volatile boolean running=false,bluetooth=false;
 static volatile String status="Sin conexión",url="";
 static volatile int viewers=0;
 static final String STOP="com.datapublicm.screencast.LOCAL_STOP",CHANNEL="screencast_local";
 final Handler main=new Handler(Looper.getMainLooper());
 HandlerThread captureThread;Handler capture;MediaProjection projection;VirtualDisplay display;ImageReader reader;LocalServer server;BtSender bt;
 volatile boolean closing=false;long lastFrame=0;Bitmap clean;ByteBuffer packed;
 static ArrayList<String> addresses(){
  ArrayList<String> out=new ArrayList<>();try{Enumeration<NetworkInterface> all=NetworkInterface.getNetworkInterfaces();while(all.hasMoreElements()){NetworkInterface n=all.nextElement();String name=n.getName().toLowerCase(Locale.ROOT);if(!n.isUp()||n.isLoopback()||!(name.startsWith("wlan")||name.startsWith("ap")||name.startsWith("swlan")||name.startsWith("softap")||name.startsWith("p2p")||name.startsWith("eth")||name.startsWith("wifi")))continue;for(Enumeration<InetAddress> e=n.getInetAddresses();e.hasMoreElements();){InetAddress a=e.nextElement();if(a instanceof Inet4Address&&a.isSiteLocalAddress()&&!out.contains(a.getHostAddress()))out.add(a.getHostAddress());}}}catch(Exception ignored){}return out;
 }
 @Override public void onCreate(){super.onCreate();getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"ScreenCast Wi-Fi local",NotificationManager.IMPORTANCE_LOW));}
 Notification notice(){PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,5,new Intent(this,LocalCastService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_cast).setContentTitle(bluetooth?"ScreenCast · Bluetooth":"ScreenCast · Proyección local").setContentText(bluetooth?"Proyección a computadora emparejada.":"La pantalla se comparte en tu red local.").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Detener",stop).build()).build();}
 final Runnable tick=new Runnable(){public void run(){if(closing)return;if(bluetooth){if(bt!=null&&bt.connected)status="Transmitiendo por Bluetooth";}else{if(server==null)return;viewers=server.viewers();status=viewers>0?"Transmitiendo por Wi-Fi local":"Esperando navegador";}main.postDelayed(this,500);}};
 @Override public int onStartCommand(Intent i,int flags,int id){if(i==null||STOP.equals(i.getAction())){stopSelf();return START_NOT_STICKY;}if(running)return START_NOT_STICKY;
  try{Intent data=i.getParcelableExtra("permission");String ip=i.getStringExtra("ip"),address=i.getStringExtra("btAddress");bluetooth=address!=null;if(data==null||CastService.running||(!bluetooth&&(ip==null||!addresses().contains(ip))))throw new IOException("Red local o autorización no disponible");
   startForeground(23,notice(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);running=true;status="Preparando proyección local";
   if(bluetooth){BluetoothAdapter adapter=getSystemService(BluetoothManager.class).getAdapter();BluetoothDevice device=adapter.getRemoteDevice(address);if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Computadora no emparejada");status="Conectando por Bluetooth";bt=new BtSender(device,i.getStringExtra("btCode"),()->status="Transmitiendo por Bluetooth",message->{status=message;stopSelf();});}else{server=new LocalServer(InetAddress.getByName(ip),0);url=server.url();}captureThread=new HandlerThread("ScreenCast frames");captureThread.start();capture=new Handler(captureThread.getLooper());
   projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,data);if(projection==null)throw new IOException("Android no autorizó la captura");
   projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){main.post(()->{if(!closing){status="Captura detenida por Android";stopSelf();}});}@Override public void onCapturedContentResize(int w,int h){if(Build.VERSION.SDK_INT>=34&&capture!=null)capture.post(()->resize(w,h));}},capture);
   DisplayMetrics dm=new DisplayMetrics();getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(dm);int[] sz=size(dm.widthPixels,dm.heightPixels);reader=makeReader(sz[0],sz[1]);display=projection.createVirtualDisplay("ScreenCast local",sz[0],sz[1],dm.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,capture);
   if(display==null)throw new IOException("No se pudo iniciar la captura");main.post(tick);
  }catch(Exception e){status="No se pudo iniciar: "+e.getMessage();stopSelf();}return START_NOT_STICKY;
 }
 int[] size(int w,int h){float scale=Math.min(1f,(bluetooth?480f:1280f)/Math.max(w,h));return new int[]{Math.max(2,Math.round(w*scale)/2*2),Math.max(2,Math.round(h*scale)/2*2)};}
 ImageReader makeReader(int w,int h){ImageReader r=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);r.setOnImageAvailableListener(this::image,capture);return r;}
 void resize(int w,int h){if(closing||display==null||reader==null||w<=0||h<=0)return;int[] s=size(w,h);if(reader.getWidth()==s[0]&&reader.getHeight()==s[1])return;ImageReader old=reader;try{reader=makeReader(s[0],s[1]);display.resize(s[0],s[1],getResources().getDisplayMetrics().densityDpi);display.setSurface(reader.getSurface());old.close();}catch(Exception e){old.close();main.post(()->{status="Error al cambiar orientación";stopSelf();});}}
 void image(ImageReader r){try(Image img=r.acquireLatestImage()){if(img==null||closing||(bluetooth?(bt==null||!bt.connected):server==null))return;long now=SystemClock.elapsedRealtime();if(now-lastFrame<(bluetooth?333:125))return;lastFrame=now;Image.Plane plane=img.getPlanes()[0];int w=img.getWidth(),h=img.getHeight(),stride=plane.getRowStride();ByteBuffer buffer=plane.getBuffer();if(plane.getPixelStride()!=4)return;if(packed==null||packed.capacity()!=w*h*4)packed=ByteBuffer.allocateDirect(w*h*4);packed.clear();for(int y=0;y<h;y++){int offset=y*stride;if(offset+w*4>buffer.capacity())return;buffer.limit(buffer.capacity());buffer.position(offset);buffer.limit(offset+w*4);packed.put(buffer);}packed.flip();if(clean==null||clean.getWidth()!=w||clean.getHeight()!=h){if(clean!=null)clean.recycle();clean=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);}clean.copyPixelsFromBuffer(packed);ByteArrayOutputStream bytes=new ByteArrayOutputStream();clean.compress(Bitmap.CompressFormat.JPEG,bluetooth?45:72,bytes);if(bluetooth)bt.publish(bytes.toByteArray());else server.publish(bytes.toByteArray());}catch(Exception ignored){}}
 @Override public void onConfigurationChanged(Configuration cfg){super.onConfigurationChanged(cfg);if(Build.VERSION.SDK_INT<34&&capture!=null){DisplayMetrics dm=new DisplayMetrics();getSystemService(android.view.WindowManager.class).getDefaultDisplay().getRealMetrics(dm);capture.post(()->resize(dm.widthPixels,dm.heightPixels));}}
 @Override public void onDestroy(){closing=true;main.removeCallbacksAndMessages(null);if(server!=null)server.close();if(bt!=null)bt.close();if(capture!=null){capture.post(()->{if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();if(clean!=null)clean.recycle();});captureThread.quitSafely();}running=false;bluetooth=false;url="";viewers=0;if(status.startsWith("Transmitiendo")||status.startsWith("Esperando")||status.startsWith("Preparando"))status="Proyección detenida";stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
 @Override public IBinder onBind(Intent i){return null;}
}
