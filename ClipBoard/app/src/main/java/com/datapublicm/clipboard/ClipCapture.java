package com.datapublicm.clipboard;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.PersistableBundle;
import android.provider.Settings;

final class ClipCapture {
    static boolean isDefault(Context context){
        String name=Settings.Secure.getString(context.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName component=name==null?null:ComponentName.unflattenFromString(name);
        return component!=null && component.equals(new ComponentName(context,ClipKeyboard.class));
    }
    static synchronized boolean save(Context context,ClipboardManager clipboard,MainActivity.Store store){
        SharedPreferences prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
        if(!prefs.getBoolean("active",false))return false;
        ClipData clip=clipboard.getPrimaryClip();
        if(clip==null||clip.getItemCount()==0)return false;
        ClipDescription desc=clip.getDescription();
        if("ClipBoard:historial".contentEquals(desc.getLabel()==null?"":desc.getLabel()))return false;
        PersistableBundle extras=desc.getExtras();
        if(extras!=null && extras.getBoolean("android.content.extra.IS_SENSITIVE",false))return false;
        CharSequence raw=clip.getItemAt(0).getText();
        if(raw==null||raw.length()==0)return false;
        long time=desc.getTimestamp();
        if(time<prefs.getLong("started",0))return false;
        String value=raw.toString();
        SQLiteDatabase db=store.getWritableDatabase();
        db.beginTransaction();
        try{
            try(Cursor c=db.rawQuery("SELECT body,copied_at FROM clips ORDER BY id DESC LIMIT 1",null)){
                if(c.moveToFirst()&&(value.equals(c.getString(0))||time<c.getLong(1)))return false;
            }
            ContentValues row=new ContentValues();row.put("copied_at",time);row.put("body",value);
            boolean saved=db.insert("clips",null,row)!=-1;
            if(saved)db.setTransactionSuccessful();
            return saved;
        }finally{db.endTransaction();}
    }
}
