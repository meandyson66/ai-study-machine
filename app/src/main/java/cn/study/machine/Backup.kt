package cn.study.machine

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

@Composable fun Backup(db:Records,onChange:()->Unit) {
 val ctx=LocalContext.current
 val scope=rememberCoroutineScope()
 var status by remember {mutableStateOf("")}
 val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
 if(uri!=null)scope.launch{
 try{withContext(Dispatchers.IO){
 val rows=JSONArray()
 for(e in db.list())rows.put(JSONObject().put("q",e.question).put("a",e.answer).put("topic",e.topic).put("mark",e.mark).put("saved",e.saved).put("mastered",e.mastered).put("due",e.due))
 val times=JSONObject()
 db.readableDatabase.rawQuery("SELECT day,millis FROM study_time",null).use{while(it.moveToNext())times.put(it.getString(0),it.getLong(1))}
 val stream=ctx.contentResolver.openOutputStream(uri,"wt")?:error("无法打开文件")
 stream.bufferedWriter(Charsets.UTF_8).use{it.write(JSONObject().put("format","study-v2").put("entries",rows).put("times",times).toString())}
 };status="已导出学习记录"}catch(e:Exception){status="导出失败"}
 }}
 val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
 if(uri!=null)scope.launch{
 try{val count=withContext(Dispatchers.IO){
 val input=ctx.contentResolver.openInputStream(uri)?:error("文件不可读")
 val bytes=input.use{val out=java.io.ByteArrayOutputStream();val buf=ByteArray(16384);while(true){val n=it.read(buf);if(n<0)break;require(out.size()+n<=4*1024*1024);out.write(buf,0,n)};out.toByteArray()}
 val obj=JSONObject(String(bytes,Charsets.UTF_8));require(obj.getString("format") in setOf("study-v1","study-v2"))
 val rows=obj.getJSONArray("entries");require(rows.length()<=20000)
 val sql=db.writableDatabase;sql.beginTransaction()
 try{
 val existing=db.list().groupingBy{listOf(it.question,it.answer,it.topic,it.mark,it.saved,it.mastered,it.due)}.eachCount().toMutableMap()
 var added=0
 for(i in 0 until rows.length()){
 val r=rows.getJSONObject(i);val q=r.getString("q");val a=r.getString("a");val topic=r.getString("topic");val m=r.getInt("mark");val s=r.getBoolean("saved");val ok=r.getBoolean("mastered")
 require(q.length<=100000&&a.length<=524288&&topic.length<=4096&&m in -1..1)
 val due=r.optLong("due",0);require(due in 0L..3652059L)
 val key=listOf(q,a,topic,m,s,ok,due);val present=existing[key]?:0
 if(present>0)existing[key]=present-1 else {val id=db.add(q,a,topic,m);if(s)db.save(id);if(ok)db.master(id);db.review(id,due);added++}
 }
 obj.optJSONObject("times")?.let{times->for(day in times.keys()){
 java.time.LocalDate.parse(day);val ms=times.getLong(day);require(ms in 0L..90000000L)
 db.addTime(day,(ms-db.time(day)).coerceAtLeast(0))
 }}
 sql.setTransactionSuccessful();added
 }finally{sql.endTransaction()}
 };status="已导入 $count 条新记录";onChange()}catch(e:Exception){status="导入失败，请检查备份格式和文件大小（限 4 MB）"}
 }}
 TextButton(onClick={export.launch("学习记录.json")}){Text("导出本机记录")}
 TextButton(onClick={import.launch(arrayOf("application/json","text/plain"))}){Text("合并导入备份")}
 if(status.isNotBlank())Text(status)
}
