package com.datapublicm.clipboard;

import android.content.*;
import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Locale;

public class ClipKeyboard extends InputMethodService {
    ClipboardManager clipboard;
    MainActivity.Store store;
    boolean shift,numbers,privateField;
    LinearLayout keys;
    final ClipboardManager.OnPrimaryClipChangedListener listener=this::capture;
    @Override public void onCreate(){
        super.onCreate();
        clipboard=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        store=new MainActivity.Store(this);
        clipboard.addPrimaryClipChangedListener(listener);
    }
    void capture(){
        if(store!=null&&!privateField&&ClipCapture.isDefault(this))ClipCapture.save(this,clipboard,store,"ime");
    }
    @Override public void onStartInput(EditorInfo info,boolean restarting){
        super.onStartInput(info,restarting);
        int type=info==null?0:info.inputType, cls=type&InputType.TYPE_MASK_CLASS,v=type&InputType.TYPE_MASK_VARIATION;
        privateField=(cls==InputType.TYPE_CLASS_TEXT&&(v==InputType.TYPE_TEXT_VARIATION_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD||v==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))||(cls==InputType.TYPE_CLASS_NUMBER&&v==InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        ClipCapture.privateField=privateField;
        numbers=cls==InputType.TYPE_CLASS_NUMBER||cls==InputType.TYPE_CLASS_PHONE;shift=false;capture();
    }
    @Override public void onStartInputView(EditorInfo info,boolean restarting){super.onStartInputView(info,restarting);if(keys!=null)draw();}
    @Override public void onFinishInput(){super.onFinishInput();privateField=false;ClipCapture.privateField=false;}
    @Override public void onDestroy(){clipboard.removePrimaryClipChangedListener(listener);store.close();store=null;ClipCapture.privateField=false;super.onDestroy();}
    @Override public View onCreateInputView(){keys=new LinearLayout(this);keys.setOrientation(LinearLayout.VERTICAL);keys.setBackgroundColor(0xffe7e0ff);draw();return keys;}
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    void write(String value){InputConnection c=getCurrentInputConnection();if(c!=null)c.commitText(value,1);if(shift&&!numbers){shift=false;draw();}}
    void erase(){InputConnection c=getCurrentInputConnection();if(c==null)return;CharSequence selected=c.getSelectedText(0);if(selected!=null&&selected.length()>0)c.commitText("",1);else c.deleteSurroundingTextInCodePoints(1,0);}
    void enter(){InputConnection c=getCurrentInputConnection();if(c==null)return;if(!sendDefaultEditorAction(true))c.commitText("\n",1);}
    LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);keys.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
    void key(LinearLayout r,String label,float weight,Runnable task){
        TextView b=new TextView(this);b.setGravity(Gravity.CENTER);b.setText(label);b.setTextSize(19);b.setTextColor(0xff221b39);b.setBackgroundColor(Color.WHITE);b.setOnClickListener(v->task.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),weight);p.setMargins(dp(2),dp(2),dp(2),dp(2));r.addView(b,p);
    }
    void letters(String chars){
        LinearLayout r=row();for(int i=0;i<chars.length();i++){String s=String.valueOf(chars.charAt(i));if(shift&&!numbers)s=s.toUpperCase(Locale.ROOT);final String value=s;key(r,value,1,()->write(value));}
    }
    void draw(){
        keys.removeAllViews();TextView status=new TextView(this);boolean active=getSharedPreferences("settings",MODE_PRIVATE).getBoolean("active",false);status.setText(active?"ClipBoard · monitoreo activado":"ClipBoard · monitoreo desactivado");status.setTextColor(0xff4932a3);status.setGravity(Gravity.CENTER);status.setPadding(0,dp(4),0,dp(4));keys.addView(status);
        if(numbers){letters("1234567890");letters("@#%&*-+()");letters(".,!?/:;=");}else{letters("qwertyuiop");letters("asdfghjklñ");letters("zxcvbnm,.");}
        LinearLayout r=row();
        key(r,numbers?"ABC":"123",1.2f,()->{numbers=!numbers;shift=false;draw();});
        if(!numbers)key(r,"⇧",1,()->{shift=!shift;draw();});
        key(r,"🌐",1,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        key(r,"Espacio",3,()->write(" "));
        key(r,"⌫",1,this::erase);key(r,"↵",1,this::enter);
    }
}
