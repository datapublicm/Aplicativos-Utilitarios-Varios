package com.datapublicm.clipboard;

import android.app.*;
import android.content.*;
import android.os.*;
import android.content.pm.ServiceInfo;

public class ClipMonitor extends Service {
    static boolean running;
    static final String CHANNEL="clipboard_monitor", STOP="com.datapublicm.clipboard.STOP";
    final Handler handler=new Handler(Looper.getMainLooper());
    ClipboardManager clipboard;
    MainActivity.Store store;
    boolean listening;
    final ClipboardManager.OnPrimaryClipChangedListener listener=()->sample("service");
    final Runnable poll=new Runnable(){public void run(){if(!running)return;sample("poll");handler.postDelayed(this,500);}};
    void sample(String source){
        if(running&&store!=null&&ClipCapture.isDefault(this)&&!ClipCapture.privateField)ClipCapture.save(this,clipboard,store,source);
    }
    @Override public void onCreate(){
        super.onCreate();clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);store=new MainActivity.Store(this);
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Monitoreo ClipBoard",NotificationManager.IMPORTANCE_LOW));
    }
    Notification notification(){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,ClipMonitor.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_clipboard).setContentTitle("ClipBoard · monitoreo activado").setContentText("Historial local. Acceso únicamente autorizado por Android.").setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true).addAction(new Notification.Action.Builder(null,"Desactivar",stop).build()).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        SharedPreferences prefs=getSharedPreferences("settings",MODE_PRIVATE);
        if(intent!=null&&STOP.equals(intent.getAction())){prefs.edit().putBoolean("active",false).apply();stopSelf();return START_NOT_STICKY;}
        if(!prefs.getBoolean("active",false)){stopSelf();return START_NOT_STICKY;}
        if(Build.VERSION.SDK_INT>=33&&!getSystemService(NotificationManager.class).areNotificationsEnabled()){stopSelf();return START_NOT_STICKY;}
        if(!running){
            try{
                if(Build.VERSION.SDK_INT>=34)startForeground(19,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);else startForeground(19,notification());
                running=true;clipboard.addPrimaryClipChangedListener(listener);listening=true;handler.post(poll);
            }catch(RuntimeException e){ClipCapture.note(this,"service_error");stopSelf();}
        }
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){running=false;handler.removeCallbacksAndMessages(null);if(listening)clipboard.removePrimaryClipChangedListener(listener);if(store!=null)store.close();stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy();}
    @Override public IBinder onBind(Intent intent){return null;}
}
