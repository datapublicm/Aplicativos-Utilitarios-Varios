package com.datapublicm.clipboard;
import android.content.Context;
import android.graphics.*;
import android.view.View;
final class PlatformIcon extends View {
 final String kind;final int tint;final Paint p=new Paint(3);
 PlatformIcon(Context c,String k,int color){super(c);kind=k;tint=color;setContentDescription(k);}
 void fill(Canvas c,int color,float x,float y,float r){p.setColor(color);c.drawCircle(x,y,r,p);}
 void rect(Canvas c,int color,float x,float y,float w,float h,float r){p.setColor(color);c.drawRoundRect(x,y,x+w,y+h,r,r,p);}
 void label(Canvas c,String s,int color,float size,float x,float y){p.setColor(color);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y,p);}
 void poly(Canvas c,int color,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);a.close();p.setColor(color);c.drawPath(a,p);}
 @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.scale(getWidth()/48f,getHeight()/48f);
 switch(kind){
 case "TikTok":rect(c,0xff101014,2,2,44,44,11);label(c,"♪",0xff25f4ee,40,22,36);label(c,"♪",0xfffe2c55,40,26,37);label(c,"♪",Color.WHITE,40,24,36);break;
 case "Instagram":p.setShader(new LinearGradient(3,45,45,3,new int[]{0xffffd45b,0xffed307a,0xff7632cc},null,Shader.TileMode.CLAMP));c.drawRoundRect(2,2,46,46,11,11,p);p.setShader(null);p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);c.drawRoundRect(10,10,38,38,8,8,p);c.drawCircle(24,24,7,p);p.setStyle(Paint.Style.FILL);fill(c,Color.WHITE,33,15,2);break;
 case "Facebook":rect(c,0xff1877f2,2,2,44,44,10);label(c,"f",Color.WHITE,44,25,43);break;
 case "YouTube":rect(c,0xffff0000,2,8,44,32,8);poly(c,Color.WHITE,19,16,19,32,33,24);break;
 case "Google Drive":poly(c,0xff0f9d58,17,4,29,4,9,40,3,29);poly(c,0xffffc107,17,4,30,4,46,31,33,31);poly(c,0xff4285f4,9,40,16,28,46,28,39,40);break;
 case "WhatsApp":fill(c,0xff25d366,24,24,21);label(c,"☎",Color.WHITE,29,24,34);break;
 case "Telegram":fill(c,0xff229ed9,24,24,21);poly(c,Color.WHITE,9,22,39,10,32,38,23,29,18,34,18,25);break;
 case "Textos":rect(c,0xff9165d9,5,2,38,44,8);for(int y=13;y<=32;y+=6)rect(c,Color.WHITE,13,y,22,3,1);break;
 case "Otros enlaces":label(c,"↗",tint,38,24,36);break;
 case "folder":rect(c,tint,4,8,20,12,3);rect(c,tint,4,15,40,26,5);break;
 default:label(c,kind,tint,31,24,35);
 }c.restore();}
}
