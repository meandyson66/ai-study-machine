package cn.study.machine

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Entry(val id: Long, val question:String, val answer:String, val topic:String, val mark:Int, val saved:Boolean, val mastered:Boolean,val due:Long)
class Records(context:Context): SQLiteOpenHelper(context,"learning.db",null,2) {
 override fun onCreate(db:SQLiteDatabase) { db.execSQL("CREATE TABLE entry(id INTEGER PRIMARY KEY, question TEXT NOT NULL, answer TEXT NOT NULL, topic TEXT NOT NULL, mark INTEGER NOT NULL, saved INTEGER NOT NULL, mastered INTEGER NOT NULL DEFAULT 0, due INTEGER NOT NULL DEFAULT 0)");createTimeTable(db) }
 private fun createTimeTable(db:SQLiteDatabase){db.execSQL("CREATE TABLE study_time(day TEXT PRIMARY KEY, millis INTEGER NOT NULL)")}
 override fun onUpgrade(db:SQLiteDatabase, old:Int, new:Int) {if(old<2){db.execSQL("ALTER TABLE entry ADD COLUMN due INTEGER NOT NULL DEFAULT 0");createTimeTable(db)}}
 fun time(day:String):Long=readableDatabase.rawQuery("SELECT millis FROM study_time WHERE day=?",arrayOf(day)).use{if(it.moveToFirst())it.getLong(0)else 0L}
 fun addTime(day:String,ms:Long){if(ms<=0)return;val db=writableDatabase;db.beginTransaction();try{db.execSQL("INSERT OR IGNORE INTO study_time(day,millis) VALUES(?,0)",arrayOf(day));db.execSQL("UPDATE study_time SET millis=millis+? WHERE day=?",arrayOf(ms,day));db.setTransactionSuccessful()}finally{db.endTransaction()}}
 fun review(id:Long,day:Long){writableDatabase.execSQL("UPDATE entry SET due=? WHERE id=?",arrayOf(day,id))}
 fun add(q:String,a:String,topic:String,mark:Int=-1):Long = writableDatabase.insertOrThrow("entry",null,ContentValues().apply{
 put("question",q);put("answer",a);put("topic",topic);put("mark",mark);put("saved",if(mark==0) 1 else 0)
 })
 fun list(saved:Boolean=false):List<Entry> = readableDatabase.rawQuery("SELECT * FROM entry "+(if(saved)"WHERE saved=1 " else "")+"ORDER BY id DESC",null).use { cursor ->
 buildList { while(cursor.moveToNext()) add(Entry(cursor.getLong(0),cursor.getString(1),cursor.getString(2),cursor.getString(3),cursor.getInt(4),cursor.getInt(5)!=0,cursor.getInt(6)!=0,cursor.getLong(7))) } }
 fun save(id:Long) { writableDatabase.execSQL("UPDATE entry SET saved=1 WHERE id=?",arrayOf(id)) }
 fun master(id:Long) { writableDatabase.execSQL("UPDATE entry SET mastered=1-mastered WHERE id=?",arrayOf(id)) }
 fun clear() {val db=writableDatabase;db.beginTransaction();try{db.delete("entry",null,null);db.delete("study_time",null,null);db.setTransactionSuccessful()}finally{db.endTransaction()}}
}
