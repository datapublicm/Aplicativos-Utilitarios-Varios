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
    boolean shift,numbers,privateField,emoji,moreSymbols;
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
        numbers=cls==InputType.TYPE_CLASS_NUMBER||cls==InputType.TYPE_CLASS_PHONE;shift=false;emoji=false;moreSymbols=false;capture();
    }
    @Override public void onStartInputView(EditorInfo info,boolean restarting){super.onStartInputView(info,restarting);if(keys!=null)draw();}
    @Override public void onFinishInput(){super.onFinishInput();privateField=false;ClipCapture.privateField=false;}
    @Override public void onDestroy(){clipboard.removePrimaryClipChangedListener(listener);store.close();store=null;ClipCapture.privateField=false;super.onDestroy();}
    @Override public View onCreateInputView(){keys=new LinearLayout(this);keys.setOrientation(LinearLayout.VERTICAL);keys.setBackgroundColor(0xffe5e9e7);keys.setPadding(dp(3),dp(6),dp(3),dp(7));draw();return keys;}
    int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    void write(String value){InputConnection c=getCurrentInputConnection();if(c!=null)c.commitText(value,1);if(shift&&!numbers){shift=false;draw();}}
    void erase(){InputConnection c=getCurrentInputConnection();if(c==null)return;CharSequence selected=c.getSelectedText(0);if(selected!=null&&selected.length()>0)c.commitText("",1);else c.deleteSurroundingTextInCodePoints(1,0);}
    void enter(){InputConnection c=getCurrentInputConnection();if(c==null)return;if(!sendDefaultEditorAction(true))c.commitText("\n",1);}
    LinearLayout row(){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER);keys.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
    void key(LinearLayout r,String label,float weight,Runnable task){key(r,label,weight,task,false,null);}
    void key(LinearLayout r,String label,float weight,Runnable task,boolean special,String alternate){
        FrameLayout box=new FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();
        bg.setColor(special?0xffcbdad3:Color.WHITE);bg.setCornerRadius(dp(8));box.setBackground(bg);
        TextView b=new TextView(this);b.setGravity(Gravity.CENTER);b.setText(label);b.setTextSize(label.length()>4?15:21);b.setTextColor(0xff20332b);
        box.addView(b,new FrameLayout.LayoutParams(-1,-1));
        if(alternate!=null){TextView hint=new TextView(this);hint.setText(alternate);hint.setTextSize(10);hint.setTextColor(0xff64736e);FrameLayout.LayoutParams hp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);hp.setMargins(0,dp(2),dp(5),0);box.addView(hint,hp);box.setOnLongClickListener(v->{write(alternate);return true;});}
        box.setOnClickListener(v->task.run());box.setContentDescription(label);
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(47),weight);p.setMargins(dp(2),dp(3),dp(2),dp(3));r.addView(box,p);
    }
    void letterKeys(LinearLayout r,String chars,boolean hints){for(int i=0;i<chars.length();i++){String s=String.valueOf(chars.charAt(i));if(shift&&!numbers&&!emoji)s=s.toUpperCase(Locale.ROOT);final String value=s;key(r,value,1,()->write(value),false,hints?String.valueOf("1234567890".charAt(i)):null);}}
    void letters(String chars){letterKeys(row(),chars,false);}
    void draw(){
        keys.removeAllViews();
        if(emoji){for(String line:new String[]{"😀 😃 😂 😊 😍 😎 😢 😡","👍 👎 🙏 👏 ❤️ 💚 🔥 🎉","✅ ❌ ⭐ 💪 📌 📁 🎵 🤔"}){LinearLayout r=row();for(String e:line.split(" "))key(r,e,1,()->write(e));}}
        else if(numbers){letters("1234567890");letters(moreSymbols?"~`|•√π÷×¶":"@#%&*-+()");LinearLayout r=row();key(r,moreSymbols?"?123":"=\\<",1.4f,()->{moreSymbols=!moreSymbols;draw();},true,null);letterKeys(r,moreSymbols?"^°{}[]":"!?/:;=",false);key(r,"⌫",1.4f,this::erase,true,null);}
        else{letterKeys(row(),"qwertyuiop",true);letters("asdfghjklñ");LinearLayout r=row();key(r,shift?"⬆":"⇧",1.4f,()->{shift=!shift;draw();},true,null);letterKeys(r,"zxcvbnm",false);key(r,"⌫",1.4f,this::erase,true,null);}
        LinearLayout r=row();
        key(r,numbers||emoji?"ABC":"?123",1.3f,()->{numbers=!numbers&&!emoji;emoji=false;shift=false;draw();},true,null);
        key(r,"☺",0.85f,()->{emoji=!emoji;numbers=false;shift=false;draw();},true,null);
        key(r,"🌐",0.85f,()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(),true,null);
        key(r,",",0.8f,()->write(","));
        key(r,"Español",4,()->write(" "));
        key(r,".",0.8f,()->write("."));
        key(r,"↵",1.3f,this::enter,true,null);
    }
}
