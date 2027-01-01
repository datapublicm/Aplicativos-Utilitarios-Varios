package com.datapublicm.clipboard;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import java.util.*;
final class Groups {
 static final String[] SCHEMA={
 "CREATE TABLE clip_groups (id INTEGER PRIMARY KEY AUTOINCREMENT,parent INTEGER NOT NULL DEFAULT 0,name TEXT NOT NULL COLLATE NOCASE,platform TEXT UNIQUE,icon TEXT NOT NULL DEFAULT 'folder',color INTEGER NOT NULL DEFAULT -11980125,UNIQUE(parent,name))",
 "CREATE TABLE saved_clips (id INTEGER PRIMARY KEY AUTOINCREMENT,source_id INTEGER NOT NULL UNIQUE,copied_at INTEGER NOT NULL,body TEXT NOT NULL,group_id INTEGER NOT NULL REFERENCES clip_groups(id) ON DELETE CASCADE)",
 "CREATE INDEX saved_group_idx ON saved_clips(group_id)",
 "CREATE INDEX group_parent_idx ON clip_groups(parent)"};
 static void create(SQLiteDatabase db){for(String sql:SCHEMA)db.execSQL(sql);for(String name:Platform.NAMES){ContentValues v=new ContentValues();v.put("name",name);v.put("platform",name);db.insertOrThrow("clip_groups",null,v);}}
 static long autoGroup(SQLiteDatabase db,String body){try(Cursor c=db.rawQuery("SELECT id FROM clip_groups WHERE platform=?",new String[]{Platform.detect(body)})){if(c.moveToFirst())return c.getLong(0);throw new IllegalStateException("Grupo no encontrado");}}
 static void save(SQLiteDatabase db,long source,long date,String body,long group){ContentValues v=new ContentValues();v.put("source_id",source);v.put("copied_at",date);v.put("body",body);v.put("group_id",group);long id=db.insertWithOnConflict("saved_clips",null,v,SQLiteDatabase.CONFLICT_IGNORE);if(id==-1){ContentValues move=new ContentValues();move.put("group_id",group);db.update("saved_clips",move,"source_id=?",new String[]{""+source});}}
 static void moveHistory(SQLiteDatabase d,long source,long date,String body,long dest){
  long existing=-1;try(Cursor c=d.rawQuery("SELECT group_id FROM saved_clips WHERE source_id=?",args(source))){if(c.moveToFirst())existing=c.getLong(0);}
  if(existing!=dest){long key=source;if(existing>=0)try(Cursor c=d.rawQuery("SELECT MIN(0,COALESCE(MIN(source_id),0))-1 FROM saved_clips",null)){if(c.moveToFirst())key=c.getLong(0);}save(d,key,date,body,dest);}
  d.delete("clips","id=?",args(source));
 }
 static String[] args(long id){return new String[]{""+id};}
 static long count(SQLiteDatabase db,long id){try(Cursor c=db.rawQuery("WITH RECURSIVE tree(id) AS (SELECT ? UNION ALL SELECT g.id FROM clip_groups g JOIN tree t ON g.parent=t.id) SELECT COUNT(*) FROM saved_clips WHERE group_id IN (SELECT id FROM tree)",args(id))){return c.moveToFirst()?c.getLong(0):0;}}
 static void remove(SQLiteDatabase db,long id){db.beginTransaction();try{String tree="WITH RECURSIVE tree(id) AS (SELECT ? UNION ALL SELECT g.id FROM clip_groups g JOIN tree t ON g.parent=t.id) ";db.execSQL(tree+"DELETE FROM saved_clips WHERE group_id IN (SELECT id FROM tree)",new Object[]{id});db.execSQL(tree+"DELETE FROM clip_groups WHERE id IN (SELECT id FROM tree)",new Object[]{id});db.setTransactionSuccessful();}finally{db.endTransaction();}}
}
