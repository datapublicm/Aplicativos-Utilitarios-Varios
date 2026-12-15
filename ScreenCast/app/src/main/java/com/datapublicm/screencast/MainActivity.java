package com.datapublicm.screencast;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final String PORTAL="https://utilitarios-two.vercel.app/proyectar/";
    final int BLUE=0xff0769e8, INK=0xff0b1638, BG=0xfff6f9fe, MUTED=0xff53627a;
    EditText offer; TextView answer,status; Button start,stop,copy,share,paste; String pending;
    final Handler ui=new Handler(Looper.getMainLooper());
    final Runnable ticker=new Runnable(){public void run(){refresh();ui.postDelayed(this,400);}};
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(size);return t;}
    GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    void add(LinearLayout l,View v,int margin){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(margin);l.addView(v,p);}
    Button button(String title,Runnable fn){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));b.setMinHeight(dp(48));b.setOnClickListener(v->fn.run());return b;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(20),dp(16),dp(20),dp(24));scroll.addView(body);setContentView(scroll);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_cast);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(68),dp(68));lp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(logo,lp);
        TextView title=text("ScreenCast",32,INK);title.setGravity(Gravity.CENTER);title.setTypeface(null,Typeface.BOLD);add(body,title,12);
        TextView sub=text("Proyectar pantalla del celular",17,MUTED);sub.setGravity(Gravity.CENTER);add(body,sub,4);
        status=text("Sin conexión",16,INK);status.setPadding(dp(12),dp(14),dp(12),dp(14));status.setBackground(bg(0xffe2ebfc,12));add(body,status,18);
        add(body,button("Abrir portal receptor",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(PORTAL)))),12);
        add(body,text("1. En la computadora, prepara el receptor en el portal. Copia su oferta y envíala a este celular.",15,MUTED),18);
        offer=new EditText(this);offer.setHint("Pegar oferta JSON del portal");offer.setTextSize(13);offer.setMinLines(3);offer.setMaxLines(5);offer.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(body,offer,6);
        paste=button("Pegar oferta",()->{ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);ClipData d=c.getPrimaryClip();if(d!=null&&d.getItemCount()>0)offer.setText(d.getItemAt(0).coerceToText(this));});add(body,paste,4);
        add(body,text("2. Inicia y autoriza la captura de pantalla de Android.",15,MUTED),14);
        start=button("Iniciar proyección",this::begin);add(body,start,4);
        add(body,text("3. Envía la respuesta al portal, pégala y pulsa Conectar.",15,MUTED),14);
        answer=text("",13,INK);answer.setTextIsSelectable(true);answer.setPadding(dp(12),dp(10),dp(12),dp(10));answer.setMaxLines(5);answer.setEllipsize(android.text.TextUtils.TruncateAt.END);answer.setBackground(bg(Color.WHITE,8));add(body,answer,6);
        copy=button("Copiar respuesta",()->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("ScreenCast respuesta",CastService.answer));Toast.makeText(this,"Respuesta copiada",Toast.LENGTH_SHORT).show();});add(body,copy,6);
        share=button("Compartir respuesta",()->startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,CastService.answer),"Enviar respuesta al receptor")));add(body,share,4);
        stop=button("Detener proyección",()->{stopService(new Intent(this,CastService.class));refresh();});stop.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffa52535));add(body,stop,16);
        add(body,text("Versión 01.01.01 · Video sin audio ni grabación. Solo transmite después de tu autorización; puedes detener la sesión desde la notificación.",12,MUTED),14);
        refresh();
    }
    void begin(){
        try{JSONObject o=new JSONObject(offer.getText().toString().trim());if(!"offer".equals(o.optString("type"))||!o.optString("sdp").startsWith("v=0")||!o.optString("sdp").contains("m=video"))throw new Exception();pending=o.toString();}
        catch(Exception e){Toast.makeText(this,"Pega una oferta WebRTC válida del portal",Toast.LENGTH_LONG).show();return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);return;}
        consent();
    }
    void consent(){startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),43);}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==42){if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)consent();else Toast.makeText(this,"Permite notificaciones para mantener visible el control de proyección.",Toast.LENGTH_LONG).show();}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==43){if(result==RESULT_OK&&data!=null&&pending!=null){CastService.status="Preparando proyección";startForegroundService(new Intent(this,CastService.class).putExtra("offer",pending).putExtra("permission",data));}else Toast.makeText(this,"Captura cancelada",Toast.LENGTH_SHORT).show();pending=null;}}
    void refresh(){status.setText(CastService.status);if(!answer.getText().toString().equals(CastService.answer))answer.setText(CastService.answer);boolean busy=CastService.running;start.setEnabled(!busy);paste.setEnabled(!busy);offer.setEnabled(!busy);copy.setEnabled(!CastService.answer.isEmpty());share.setEnabled(!CastService.answer.isEmpty());stop.setEnabled(busy);}
    @Override protected void onResume(){super.onResume();ui.removeCallbacks(ticker);ui.post(ticker);}
    @Override protected void onPause(){ui.removeCallbacks(ticker);super.onPause();}
}
