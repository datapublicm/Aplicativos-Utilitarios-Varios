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
import android.view.*;
import android.widget.*;
import org.json.JSONObject;

public class MainActivity extends Activity {
 static final String PORTAL="https://utilitarios-two.vercel.app/proyectar/";
 final int BLUE=0xff0769e8,INK=0xff0b1638,BG=0xfff6f9fe,MUTED=0xff53627a;
 EditText code;TextView status;Button start,stop;boolean busy=false;String pendingCode,pendingToken,pendingOffer;
 final Handler ui=new Handler(Looper.getMainLooper());
 final Runnable ticker=new Runnable(){public void run(){refresh();ui.postDelayed(this,400);}};
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
 GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
 void add(LinearLayout l,View v,int m){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(m);l.addView(v,p);}
 Button button(String s,Runnable r){Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(BLUE));b.setMinHeight(dp(54));b.setOnClickListener(v->r.run());return b;}
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(BG);LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(24),dp(22),dp(28));sc.addView(body);setContentView(sc);
  ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.ic_cast);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(68),dp(68));lp.gravity=Gravity.CENTER_HORIZONTAL;body.addView(logo,lp);
  TextView title=text("ScreenCast",32,INK);title.setGravity(Gravity.CENTER);title.setTypeface(null,Typeface.BOLD);add(body,title,14);
  TextView sub=text("Proyectar pantalla del celular",17,MUTED);sub.setGravity(Gravity.CENTER);add(body,sub,4);
  status=text("Sin conexión",16,INK);status.setPadding(dp(14),dp(16),dp(14),dp(16));status.setBackground(bg(0xffe2ebfc,12));add(body,status,24);
  add(body,text("1. Abre el portal en la computadora y pulsa Iniciar receptor.",15,MUTED),22);
  add(body,button("Abrir portal receptor",()->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(PORTAL)))),6);
  add(body,text("2. Ingresa el código de 6 dígitos que aparece en la computadora.",15,MUTED),22);
  code=new EditText(this);code.setSingleLine(true);code.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});code.setHint("000000");code.setTextSize(34);code.setGravity(Gravity.CENTER);code.setLetterSpacing(.18f);add(body,code,8);
  start=button("Proyectar",this::begin);add(body,start,10);
  stop=button("Detener proyección",()->stopService(new Intent(this,CastService.class)));stop.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffa52535));add(body,stop,8);
  add(body,text("Autoriza compartir pantalla cuando Android lo solicite. El código es de un solo uso y caduca a los 5 minutos.",13,MUTED),18);
  add(body,text("Versión 01.01.03 · Video sin audio ni grabación.",12,MUTED),10);refresh();
 }
 void begin(){
  String c=code.getText().toString().trim();if(!c.matches("[0-9]{6}")){Toast.makeText(this,"Ingresa los 6 dígitos",Toast.LENGTH_SHORT).show();return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},42);return;}
  busy=true;status.setText("Vinculando con el portal…");refresh();
  Signal.worker.execute(()->{try{JSONObject r=Signal.call("join",c,null,null);String token=r.getString("token"),offer=r.getString("offer");ui.post(()->{
    if(isFinishing()||isDestroyed()){Signal.close(c,token);return;}pendingCode=c;pendingToken=token;pendingOffer=offer;status.setText("Autoriza compartir pantalla");startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),43);
  });}catch(Exception e){ui.post(()->{busy=false;CastService.status=e.getMessage()==null?"No se pudo conectar":e.getMessage();refresh();});}});
 }
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==42){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)begin();else Toast.makeText(this,"Permite las notificaciones para proyectar",Toast.LENGTH_LONG).show();}}
 @Override protected void onActivityResult(int r,int result,Intent data){super.onActivityResult(r,result,data);if(r!=43)return;
  if(result==RESULT_OK&&data!=null&&pendingToken!=null){CastService.status="Preparando proyección";try{startForegroundService(new Intent(this,CastService.class).putExtra("offer",pendingOffer).putExtra("code",pendingCode).putExtra("token",pendingToken).putExtra("permission",data));}catch(RuntimeException e){Signal.close(pendingCode,pendingToken);CastService.status="No se pudo iniciar la proyección";}}
  else{Signal.close(pendingCode,pendingToken);CastService.status="Captura cancelada";}pendingCode=pendingToken=pendingOffer=null;busy=false;refresh();
 }
 void refresh(){boolean active=CastService.running;if(!busy)status.setText(CastService.status);start.setEnabled(!active&&!busy);code.setEnabled(!active&&!busy);stop.setEnabled(active);}
 @Override protected void onResume(){super.onResume();ui.removeCallbacks(ticker);ui.post(ticker);}
 @Override protected void onPause(){ui.removeCallbacks(ticker);super.onPause();}
 @Override protected void onDestroy(){if(pendingToken!=null)Signal.close(pendingCode,pendingToken);super.onDestroy();}
}
