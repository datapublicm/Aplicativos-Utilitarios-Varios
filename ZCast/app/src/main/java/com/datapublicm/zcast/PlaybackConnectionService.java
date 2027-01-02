package com.datapublicm.zcast;
import android.app.*;
import android.content.*;
import android.os.*;
import android.net.wifi.WifiManager;
import android.content.pm.ServiceInfo;

/** Foreground connection protection while local audio/video is being served. */
public class PlaybackConnectionService extends Service {
 PowerManager.WakeLock cpu; WifiManager.WifiLock wifi;
 @Override public int onStartCommand(Intent intent,int flags,int id){
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("zcast_connection","Conexión ZCast",NotificationManager.IMPORTANCE_LOW));
   PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
   Notification n=new Notification.Builder(this,"zcast_connection").setSmallIcon(R.drawable.ic_cast).setContentTitle("ZCast conectado").setContentText("Manteniendo la transmisión multimedia").setContentIntent(open).setOngoing(true).build();
   if(Build.VERSION.SDK_INT>=29)startForeground(902,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);else startForeground(902,n);
   if(cpu==null){PowerManager pm=getSystemService(PowerManager.class);cpu=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"zcast:playback");cpu.setReferenceCounted(false);cpu.acquire();}
   if(wifi==null){WifiManager wm=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);if(wm!=null){wifi=wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF,"zcast:media");wifi.setReferenceCounted(false);wifi.acquire();}}
   DiagnosticLog.event("Playback foreground connection protection active");
  }catch(Exception e){DiagnosticLog.failure("Playback foreground",e);stopSelf();}
  return START_NOT_STICKY;
 }
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onDestroy(){if(cpu!=null&&cpu.isHeld())cpu.release();if(wifi!=null&&wifi.isHeld())wifi.release();DiagnosticLog.event("Playback foreground connection protection stopped");super.onDestroy();}
}
