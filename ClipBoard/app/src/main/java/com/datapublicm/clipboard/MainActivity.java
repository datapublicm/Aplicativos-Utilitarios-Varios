package com.datapublicm.clipboard;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Build;
import android.content.pm.PackageManager;
import android.provider.Settings;
import android.view.inputmethod.InputMethodManager;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    final int BG=0xfff5f2ff, PURPLE=0xff4932a3, INK=0xff221b39, GREEN=0xff168638, MUTED=0xff554f69;
    ClipboardManager clipboard;
    SharedPreferences prefs;
    Store store;
    boolean active, history, listening;
    String latest="";
    long started;
    final ClipboardManager.OnPrimaryClipChangedListener listener=()->capture();
    static class Store extends SQLiteOpenHelper {
        Store(Context context){super(context,"clipboard.db",null,1);}
        public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE clips (id INTEGER PRIMARY KEY AUTOINCREMENT, copied_at INTEGER NOT NULL, body TEXT NOT NULL)");}
        public void onUpgrade(SQLiteDatabase db,int a,int b){}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        prefs=getSharedPreferences("settings",MODE_PRIVATE);store=new Store(this);
        active=prefs.getBoolean("active",false); started=prefs.getLong("started",0);
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT body FROM clips ORDER BY id DESC LIMIT 1",null)){if(c.moveToFirst())latest=c.getString(0);}
        render();
    }
    @Override protected void onResume(){super.onResume();if(!listening){clipboard.addPrimaryClipChangedListener(listener);listening=true;}active=prefs.getBoolean("active",false);if(active)startMonitor();}
    @Override protected void onPause(){if(listening){clipboard.removePrimaryClipChangedListener(listener);listening=false;}super.onPause();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused && store!=null){active=prefs.getBoolean("active",false);capture();refreshLatest();render();}}
    @Override protected void onDestroy(){if(listening)clipboard.removePrimaryClipChangedListener(listener);store.close();super.onDestroy();}
    void refreshLatest(){
        latest="";
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT body FROM clips ORDER BY id DESC LIMIT 1",null)){
            if(c.moveToFirst())latest=c.getString(0);
        }
    }
    void capture(){
        if(!active || !hasWindowFocus())return;
        boolean saved=ClipCapture.save(this,clipboard,store,"app");
        refreshLatest();
        if(saved){render();Toast.makeText(this,"Texto copiado detectado y guardado",Toast.LENGTH_SHORT).show();}
    }
    void toggle(){
        active=!active;
        if(active){started=System.currentTimeMillis();getSharedPreferences("diagnostics",MODE_PRIVATE).edit().clear().apply();}
        prefs.edit().putBoolean("active",active).putLong("started",started).apply();
        if(active){
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);
            else startMonitor();
        }else stopService(new Intent(this,ClipMonitor.class));
        render();
    }
    void startMonitor(){
        if(!prefs.getBoolean("active",false))return;
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        try{startForegroundService(new Intent(this,ClipMonitor.class));}catch(RuntimeException e){ClipCapture.note(this,"service_error");}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==42){startMonitor();render();}
    }
    int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    TextView text(String s,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    TextView button(String s,int size,int color,Runnable click){TextView v=text(s,size,color,true);v.setGravity(Gravity.CENTER);v.setOnClickListener(w->click.run());v.setMinimumHeight(dp(48));return v;}
    LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
    TextView center(String s,int size,int color,boolean bold){TextView v=text(s,size,color,bold);v.setGravity(Gravity.CENTER);return v;}
    void showHistory(boolean h){history=h;refreshLatest();render();}
    String exportHistory(){
        StringBuilder out=new StringBuilder();
        SimpleDateFormat format=new SimpleDateFormat("dd/MM/yyyy HH:mm:ss",Locale.getDefault());
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT copied_at,body FROM clips ORDER BY id DESC",null)){
            while(c.moveToNext()){
                if(out.length()>0)out.append("\n\n────────────────────\n\n");
                out.append(format.format(new Date(c.getLong(0)))).append("\n").append(c.getString(1));
            }
        }
        return out.toString();
    }
    void copyHistory(){
        String value=exportHistory();
        if(value.isEmpty())return;
        clipboard.setPrimaryClip(ClipData.newPlainText("ClipBoard:historial",value));
        Toast.makeText(this,"Historial copiado",Toast.LENGTH_SHORT).show();
    }
    void shareHistory(){
        String value=exportHistory();
        if(value.isEmpty())return;
        Intent send=new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");send.putExtra(Intent.EXTRA_TEXT,value);
        startActivity(Intent.createChooser(send,"Compartir historial"));
    }
    void clearHistory(){
        new AlertDialog.Builder(this).setTitle("Limpiar historial")
            .setMessage("¿Eliminar todos los registros del historial? El portapapeles actual se conservará.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Limpiar",(dialog,which)->{
                store.getWritableDatabase().delete("clips",null,null);
                latest="";started=System.currentTimeMillis()+1;
                prefs.edit().putLong("started",started).apply();
                render();
                Toast.makeText(this,"Historial eliminado",Toast.LENGTH_SHORT).show();
            }).show();
    }
    String diagnostic(){
        SharedPreferences d=getSharedPreferences("diagnostics",MODE_PRIVATE);
        return "Servicio: "+(ClipMonitor.running?"activo":"inactivo")+"\nEventos recibidos: "+d.getLong("event",0)+"\nComprobaciones: "+d.getLong("poll",0)+"\nGuardados: "+d.getLong("saved",0)+"\nRepeticiones del mismo evento: "+d.getLong("duplicate",0)+"\nSin texto accesible: "+d.getLong("unavailable",0)+"\nOmitidos (sensibles, antiguos o propios): "+d.getLong("skipped",0)+"\nErrores: "+d.getLong("error",0)+"\nErrores de servicio: "+d.getLong("service_error",0);
    }
    int historyCount(){
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM clips",null)){return c.moveToFirst()?c.getInt(0):0;}
    }
    void historyActions(LinearLayout body){
        boolean enabled;
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT 1 FROM clips LIMIT 1",null)){enabled=c.moveToFirst();}
        LinearLayout actions=new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        actions.setPadding(dp(4),dp(4),dp(4),dp(4));
        actions.setBackground(bg(0xffe7e0ff,12));
        String[] labels={"Limpiar","Copiar","Compartir"};
        Runnable[] tasks={this::clearHistory,this::copyHistory,this::shareHistory};
        for(int i=0;i<3;i++){
            if(i>0){View sep=new View(this);sep.setBackgroundColor(0xffc8bfdf);actions.addView(sep,new LinearLayout.LayoutParams(dp(1),dp(28)));}
            TextView action=button(labels[i],14,i==0?0xff951c29:PURPLE,tasks[i]);
            action.setEnabled(enabled);action.setAlpha(enabled?1f:0.4f);
            actions.addView(action,new LinearLayout.LayoutParams(0,dp(50),1));
        }
        add(body,actions,12);
    }
    void render(){
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(BG);
        LinearLayout layout=vertical();layout.setPadding(dp(18),dp(8),dp(18),dp(12));frame.addView(layout,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView menu=button(history?"‹":"☰",26,INK,()->showHistory(!history));menu.setContentDescription(history?"Volver":"Abrir historial");bar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text(history?"Historial del portapapeles":"",19,INK,true);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=button("⋮",24,INK,()->showHistory(!history));more.setContentDescription(history?"Volver al inicio":"Ver historial");bar.addView(more,new LinearLayout.LayoutParams(dp(44),dp(48)));layout.addView(bar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=vertical();scroll.addView(body);
        if(history){
            TextView info=text("Cada texto nuevo se agrega al historial. Pegar no elimina los registros.",14,INK,false);info.setPadding(dp(14),dp(12),dp(14),dp(12));info.setBackground(bg(0xffe7e0ff,15));add(body,info,8);
            historyActions(body);
            add(body,text("Registros: "+historyCount(),14,INK,true),8);
            LinearLayout table=vertical();table.setBackground(bg(Color.WHITE,12));table.setClipToOutline(true);add(body,table,18);
            row(table,"Fecha","Hora","Texto",true);
            try(Cursor c=store.getReadableDatabase().rawQuery("SELECT copied_at,body FROM clips ORDER BY id DESC",null)){
                SimpleDateFormat date=new SimpleDateFormat("dd/MM/yyyy",Locale.getDefault()),hour=new SimpleDateFormat("HH:mm:ss",Locale.getDefault());
                while(c.moveToNext()){Date d=new Date(c.getLong(0));row(table,date.format(d),hour.format(d),c.getString(1),false);}
                if(c.getCount()==0){TextView empty=center("Sin registros",14,MUTED,false);empty.setPadding(0,dp(20),0,dp(20));table.addView(empty);}
            }
        }else{
            ImageView logo=new ImageView(this);logo.setImageResource(com.datapublicm.clipboard.R.drawable.ic_clipboard);logo.setBackground(bg(0xffe5ddff,28));logo.setClipToOutline(true);
            LinearLayout.LayoutParams icon=new LinearLayout.LayoutParams(dp(88),dp(88));icon.gravity=Gravity.CENTER_HORIZONTAL;icon.topMargin=dp(38);body.addView(logo,icon);
            add(body,center("ClipBoard",34,INK,true),20);add(body,center("Monitoreo del portapapeles",17,MUTED,false),4);
            TextView state=center(active?"⏻  Monitoreo activado":"⏻  Monitoreo desactivado",18,active?0xff126329:0xff951c29,true);
            state.setPadding(dp(8),dp(15),dp(8),dp(15));state.setBackground(bg(active?0xffd9f5de:0xfffbe1e6,24));add(body,state,26);
            boolean keyboard=ClipCapture.isDefault(this);
            add(body,center(active?(keyboard?"Teclado ClipBoard seleccionado. Se registran las copias accesibles con detector y comprobación complementaria.":"Monitoreo parcial: selecciona el teclado ClipBoard para intentar registrar copias de otras aplicaciones."):"Activa el monitoreo para guardar nuevos textos. El teclado ClipBoard es opcional.",15,MUTED,false),16);
            add(body,center(keyboard?"Teclado ClipBoard activo":"Teclado ClipBoard no seleccionado",14,keyboard?GREEN:MUTED,true),12);
            if(!keyboard){
                add(body,button("1. Habilitar teclado ClipBoard",14,PURPLE,()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))),6);
                add(body,button("2. Seleccionar teclado",14,PURPLE,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker()),0);
            }else add(body,button("Cambiar teclado",14,PURPLE,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker()),4);
            add(body,center("Solo guarda texto copiado, no las teclas pulsadas. Datos locales; se omiten clips marcados como sensibles.",12,MUTED,false),4);
            if(active){
                LinearLayout card=vertical();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(0xffe9e3fb,12));
                add(card,text("Último texto guardado",15,INK,true),0);
                TextView current=text(latest.isEmpty()?"Sin registros":latest,15,INK,false);current.setTextIsSelectable(true);add(card,current,8);
                if(!latest.isEmpty())add(card,button("Copiar",14,PURPLE,()->clipboard.setPrimaryClip(ClipData.newPlainText("ClipBoard:historial",latest))),4);
                add(body,card,20);
            }
            add(body,center("Registros: "+historyCount()+" · Servicio: "+(ClipMonitor.running?"activo":"inactivo"),14,INK,true),10);
            add(body,button("Diagnóstico del monitoreo",14,PURPLE,()->new AlertDialog.Builder(this).setTitle("Diagnóstico").setMessage(diagnostic()).setPositiveButton("Cerrar",null).show()),4);
            if(active&&!ClipMonitor.running)add(body,button("Activar servicio de monitoreo",14,PURPLE,()->{
                if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);else startMonitor();
            }),4);
            add(body,button("Ver historial",16,PURPLE,()->showHistory(true)),18);
            body.setPadding(0,0,0,dp(86));
            TextView fab=button("⏻",38,Color.WHITE,this::toggle);fab.setContentDescription(active?"Desactivar monitoreo":"Activar monitoreo");fab.setBackground(bg(active?GREEN:PURPLE,36));fab.setElevation(dp(5));
            FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(66),dp(66),Gravity.BOTTOM|Gravity.END);fp.setMargins(dp(16),dp(16),dp(22),dp(22));frame.addView(fab,fp);
        }
        setContentView(frame);
    }
    void row(LinearLayout table,String date,String hour,String value,boolean header){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);
        row.setBackgroundColor(header?0xffe6dfff:Color.WHITE);
        String[] values={date,hour,value};float[] weights={1.1f,0.9f,2.1f};
        for(int i=0;i<3;i++){
            TextView t=text(values[i],header?13:12,INK,header);t.setPadding(dp(6),dp(10),dp(6),dp(10));
            if(i==2&&!header)t.setTextIsSelectable(true);
            row.addView(t,new LinearLayout.LayoutParams(0,-2,weights[i]));
        }
        table.addView(row,new LinearLayout.LayoutParams(-1,-2));View line=new View(this);line.setBackgroundColor(0xffe9e5f3);table.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    @Override public void onBackPressed(){if(history)showHistory(false);else super.onBackPressed();}
}
