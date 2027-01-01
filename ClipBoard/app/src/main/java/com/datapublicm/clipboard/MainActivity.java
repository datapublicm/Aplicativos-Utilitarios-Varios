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
    final int BG=0xfff1f7f3, PURPLE=0xff087a39, INK=0xff173528, GREEN=0xff168638, MUTED=0xff53645a;
    ClipboardManager clipboard;
    SharedPreferences prefs;
    Store store;
    boolean active, history, listening; Organizer organizer; Transfer transfer; ScrollView visibleScroll; String visiblePage="";
    String latest="";
    long started;
    final ClipboardManager.OnPrimaryClipChangedListener listener=()->capture();
    static class Store extends SQLiteOpenHelper {
        Store(Context context){super(context,"clipboard.db",null,2);}
        public void onCreate(SQLiteDatabase db){db.execSQL("CREATE TABLE clips (id INTEGER PRIMARY KEY AUTOINCREMENT, copied_at INTEGER NOT NULL, body TEXT NOT NULL)");Groups.create(db);}
        public void onUpgrade(SQLiteDatabase db,int a,int b){if(a<2)Groups.create(db);}
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff075a2b); getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        prefs=getSharedPreferences("settings",MODE_PRIVATE);store=new Store(this);
        active=prefs.getBoolean("active",false); started=prefs.getLong("started",0); organizer=new Organizer(this);transfer=new Transfer(this);
        try(Cursor c=store.getReadableDatabase().rawQuery("SELECT body FROM clips ORDER BY id DESC LIMIT 1",null)){if(c.moveToFirst())latest=c.getString(0);}
        render();if(state==null)getWindow().getDecorView().post(()->transfer.receive(getIntent()));
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);transfer.receive(intent);}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);transfer.result(request,result,data);}
    @Override protected void onResume(){super.onResume();if(!listening){clipboard.addPrimaryClipChangedListener(listener);listening=true;}active=prefs.getBoolean("active",false);if(active)startMonitor();}
    @Override protected void onPause(){if(listening){clipboard.removePrimaryClipChangedListener(listener);listening=false;}super.onPause();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused && store!=null&&organizer!=null){active=prefs.getBoolean("active",false);capture();refreshLatest();if(organizer.canRefresh())render();}}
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
        if(saved){if(!history||organizer.canRefresh())render();Toast.makeText(this,"Texto copiado detectado y guardado",Toast.LENGTH_SHORT).show();}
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
    void showHistory(boolean h){history=h;if(h)organizer.open("history");refreshLatest();render();}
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
            .setMessage("¿Eliminar todos los registros del historial inicial? Los registros guardados en grupos y subgrupos se conservarán, así como el portapapeles actual.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Limpiar",(dialog,which)->{
                store.getWritableDatabase().delete("clips",null,null);
                organizer.selected.clear();latest="";started=System.currentTimeMillis()+1;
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
        actions.setBackground(bg(0xffe4f2e8,12));
        String[] labels={"Limpiar","Copiar","Compartir"};
        Runnable[] tasks={this::clearHistory,this::copyHistory,this::shareHistory};
        for(int i=0;i<3;i++){
            if(i>0){View sep=new View(this);sep.setBackgroundColor(0xffc2d8c8);actions.addView(sep,new LinearLayout.LayoutParams(dp(1),dp(28)));}
            TextView action=button(labels[i],14,i==0?0xff951c29:PURPLE,tasks[i]);
            action.setEnabled(enabled);action.setAlpha(enabled?1f:0.4f);
            actions.addView(action,new LinearLayout.LayoutParams(0,dp(50),1));
        }
        add(body,actions,12);
    }
    void render(){
        String screen=history?organizer.page+":"+organizer.group:"home";
        int scrollY=visibleScroll!=null&&screen.equals(visiblePage)?visibleScroll.getScrollY():0;
        FrameLayout frame=new FrameLayout(this);frame.setBackgroundColor(BG);
        LinearLayout layout=vertical();layout.setPadding(dp(18),dp(8),dp(18),dp(12));frame.addView(layout,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setBackground(bg(0xff075a2b,12));
        TextView menu=button(history?"‹":"☰",26,Color.WHITE,()->{if(history&&!organizer.back())showHistory(false);else if(!history)showHistory(true);});menu.setContentDescription(history?"Volver":"Abrir historial");bar.addView(menu,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView title=text(history?organizer.screenTitle():"ClipBoard · V01.01.07",19,Color.WHITE,true);bar.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView more=button("⋮",24,Color.WHITE,organizer::openSettings);if(history&&organizer.page.equals("settings"))more.setVisibility(View.GONE);more.setContentDescription(history?"Configuración":"Ver historial");bar.addView(more,new LinearLayout.LayoutParams(dp(44),dp(48)));layout.addView(bar);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);layout.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout body=vertical();scroll.addView(body);
        if(history){
            organizer.render(body);
        }else{
            home(body);
        }
        setContentView(frame);visibleScroll=scroll;visiblePage=screen;scroll.post(()->scroll.scrollTo(0,scrollY));
    }
    int count(String sql){try(Cursor c=store.getReadableDatabase().rawQuery(sql,null)){return c.moveToFirst()?c.getInt(0):0;}}
    void go(String page){history=true;organizer.open(page);render();}
    LinearLayout homeCard(){LinearLayout l=vertical();l.setPadding(dp(12),dp(12),dp(12),dp(12));l.setBackground(bg(Color.WHITE,14));l.setElevation(dp(1));return l;}
    void tiles(LinearLayout b,String[] labels,Runnable[] tasks,boolean primary){LinearLayout r=new LinearLayout(this);for(int i=0;i<labels.length;i++){TextView t=button(labels[i],14,primary?Color.WHITE:PURPLE,tasks[i]);t.setBackground(bg(primary?0xff087a39:0xffe4f2e8,12));t.setPadding(dp(3),dp(7),dp(3),dp(7));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(72),1);p.setMargins(dp(3),0,dp(3),0);r.addView(t,p);}add(b,r,9);}
    void home(LinearLayout b){
        LinearLayout status=homeCard(),line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout labels=vertical();add(labels,text(active?"Monitoreo activado":"Monitoreo desactivado",19,active?GREEN:0xff951c29,true),0);add(labels,text("Captura automática de textos y enlaces",12,MUTED,false),3);line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));Switch sw=new Switch(this);sw.setChecked(active);sw.setOnCheckedChangeListener((v,c)->toggle());line.addView(sw);add(status,line,0);
        boolean keyboard=ClipCapture.isDefault(this);add(status,center(keyboard?"Teclado ClipBoard: activo":"Teclado ClipBoard: no seleccionado",14,keyboard?GREEN:MUTED,true),12);
        if(!keyboard){add(status,button("Habilitar teclado ClipBoard",13,PURPLE,()->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))),2);add(status,button("Seleccionar teclado",13,PURPLE,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker()),0);}
        else add(status,button("Cambiar teclado",13,PURPLE,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker()),0);
        add(status,text("Servicio: "+(ClipMonitor.running?"activo":"inactivo"),12,MUTED,true),3);add(b,status,12);
        LinearLayout stats=new LinearLayout(this);String[] nums={""+historyCount(),""+count("SELECT COUNT(*) FROM clip_groups WHERE parent=0"),""+count("SELECT COUNT(*) FROM clip_groups WHERE parent<>0")},titles={"Registros","Grupos","Subgrupos"};for(int i=0;i<3;i++){LinearLayout tile=homeCard();add(tile,center(nums[i],25,PURPLE,true),0);add(tile,center(titles[i],12,MUTED,true),2);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);stats.addView(tile,lp);}add(b,stats,12);
        LinearLayout last=homeCard();add(last,text("Último texto guardado",16,INK,true),0);java.util.ArrayList<Organizer.Item> items=organizer.load(false,0,false,null);if(items.isEmpty())add(last,text("Sin registros",14,MUTED,false),8);else{Organizer.Item item=items.get(0);LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);organizer.icon(r,Platform.detect(item.body),PURPLE,40);LinearLayout col=vertical();TextView val=text(item.body,14,INK,false);val.setMaxLines(3);val.setEllipsize(android.text.TextUtils.TruncateAt.END);add(col,val,0);add(col,text(new SimpleDateFormat("dd/MM/yyyy HH:mm:ss",Locale.getDefault()).format(new Date(item.date)),11,MUTED,false),4);r.addView(col,new LinearLayout.LayoutParams(0,-2,1));add(last,r,10);java.util.ArrayList<Organizer.Item> one=new java.util.ArrayList<>();one.add(item);organizer.actions(last,new String[]{"Copiar","Guardar","Agrupar"},new Runnable[]{()->clipboard.setPrimaryClip(ClipData.newPlainText("ClipBoard:historial",item.body)),()->organizer.saveDialog(one),()->organizer.saveDialog(one)});}add(b,last,12);
        tiles(b,new String[]{"Historial","Grupos","Exportar"},new Runnable[]{()->go("history"),()->go("groups"),()->transfer.source()},true);
        tiles(b,new String[]{"Importar","Buscar","Configuración"},new Runnable[]{()->transfer.importMenu(-1),()->go("search"),organizer::openSettings},false);
        add(b,button("Diagnóstico del monitoreo",13,PURPLE,()->new AlertDialog.Builder(this).setTitle("Diagnóstico").setMessage(diagnostic()).setPositiveButton("Cerrar",null).show()),6);
        if(active&&!ClipMonitor.running)add(b,button("Activar servicio de monitoreo",13,PURPLE,()->{if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);else startMonitor();}),4);
        add(b,center("Datos locales. No se registran pulsaciones ni clips marcados como sensibles.",12,MUTED,false),8);
    }
    void row(LinearLayout table,String date,String hour,String value,boolean header){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.TOP);
        row.setBackgroundColor(header?0xffe4f2e8:Color.WHITE);
        String[] values={date,hour,value};float[] weights={1.1f,0.9f,2.1f};
        for(int i=0;i<3;i++){
            TextView t=text(values[i],header?13:12,INK,header);t.setPadding(dp(6),dp(10),dp(6),dp(10));
            if(i==2&&!header)t.setTextIsSelectable(true);
            row.addView(t,new LinearLayout.LayoutParams(0,-2,weights[i]));
        }
        table.addView(row,new LinearLayout.LayoutParams(-1,-2));View line=new View(this);line.setBackgroundColor(0xffdfeae2);table.addView(line,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    @Override public void onBackPressed(){if(history){if(!organizer.back())showHistory(false);}else super.onBackPressed();}
}
