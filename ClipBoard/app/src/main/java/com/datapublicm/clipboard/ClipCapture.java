package com.datapublicm.clipboard;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.PersistableBundle;
import android.provider.Settings;

final class ClipCapture {
    static boolean privateField;
    static boolean isDefault(Context context){
        String name=Settings.Secure.getString(context.getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);
        ComponentName component=name==null?null:ComponentName.unflattenFromString(name);
        return component!=null && component.equals(new ComponentName(context,ClipKeyboard.class));
    }
    static synchronized void note(Context c,String key){
        SharedPreferences d=c.getSharedPreferences("diagnostics",Context.MODE_PRIVATE);
        d.edit().putLong(key,d.getLong(key,0)+1).apply();
    }
    static boolean reject(Context c,String reason){note(c,reason);return false;}
    static synchronized boolean save(Context context,ClipboardManager clipboard,MainActivity.Store store,String source){
        SharedPreferences prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
        if(!prefs.getBoolean("active",false))return false;
        if(!"app".equals(source)&&(!isDefault(context)||privateField))return false;
        note(context,"poll".equals(source)?"poll":"event");
        try{
            ClipDescription metadata=clipboard.getPrimaryClipDescription();
            if(metadata==null)return reject(context,"unavailable");
            long stamp=metadata.getTimestamp();
            if(stamp<prefs.getLong("started",0))return reject(context,"skipped");
            if("ClipBoard:historial".contentEquals(metadata.getLabel()==null?"":metadata.getLabel()))return reject(context,"skipped");
            PersistableBundle flags=metadata.getExtras();
            if(flags!=null&&flags.getBoolean("android.content.extra.IS_SENSITIVE",false))return reject(context,"skipped");
            if("poll".equals(source)&&stamp==prefs.getLong("last_observed",Long.MIN_VALUE))return false;
            ClipData clip=clipboard.getPrimaryClip();
            if(clip==null||clip.getItemCount()==0)return reject(context,"unavailable");
            ClipDescription desc=clip.getDescription();
            if("ClipBoard:historial".contentEquals(desc.getLabel()==null?"":desc.getLabel()))return reject(context,"skipped");
            PersistableBundle extras=desc.getExtras();
            if(extras!=null&&extras.getBoolean("android.content.extra.IS_SENSITIVE",false))return reject(context,"skipped");
            CharSequence raw=clip.getItemAt(0).getText();
            if(raw==null||raw.length()==0)return reject(context,"unavailable");
            long time=desc.getTimestamp();
            if(time<prefs.getLong("started",0))return reject(context,"skipped");
            String value=raw.toString();
            SQLiteDatabase db=store.getWritableDatabase();
            db.beginTransaction();
            try{
                try(Cursor c=db.rawQuery("SELECT 1 FROM clips WHERE copied_at=? AND body=? LIMIT 1",new String[]{Long.toString(time),value})){
                    if(c.moveToFirst()){prefs.edit().putLong("last_observed",time).apply();return reject(context,"duplicate");}
                }
                ContentValues row=new ContentValues();row.put("copied_at",time);row.put("body",value);
                long sourceId=db.insert("clips",null,row);boolean saved=sourceId!=-1;
                if(saved&&prefs.getBoolean("auto_group",false))Groups.save(db,sourceId,time,value,Groups.autoGroup(db,value));
                int max=prefs.getInt("history_limit",0);if(saved&&max>0)db.execSQL("DELETE FROM clips WHERE id IN (SELECT id FROM clips ORDER BY id DESC LIMIT -1 OFFSET ?)",new Object[]{max});
                if(saved){db.setTransactionSuccessful();prefs.edit().putLong("last_observed",time).apply();note(context,"saved");}
                else note(context,"error");
                return saved;
            }finally{db.endTransaction();}
        }catch(RuntimeException e){return reject(context,"error");}
    }
}
