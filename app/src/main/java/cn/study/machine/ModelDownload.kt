package cn.study.machine

import android.content.Context
import android.os.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val SIZE=546660344L
private const val SHA="e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2"
private const val URL="https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/49bfd323c25c9dae2118906e1f3ffd16e0729b13/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task"
private val downloader=OkHttpClient.Builder().followSslRedirects(false).connectTimeout(20,TimeUnit.SECONDS).readTimeout(30,TimeUnit.SECONDS).build()

@Composable fun ModelDownload(ctx:Context,onChange:()->Unit){
 val scope=rememberCoroutineScope()
 var job by remember{mutableStateOf<Job?>(null)}
 var progress by remember{mutableIntStateOf(-1)}
 var status by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf(false)}
 val target=File(ctx.filesDir,"qwen-q8.task")
 val part=File(ctx.filesDir,"qwen-q8.partial")
 val settings=ctx.prefs()
 var selected by remember{mutableStateOf(settings.getString("local","teacher.task"))}
 Text("Qwen2.5 · 0.5B 中文指令模型",style=MaterialTheme.typography.titleMedium)
 Text("下载 521.3 MiB，Apache 2.0。发布者报告 S24 Ultra 的 INT8 峰值内存约 1.36 GB。需要兼容的 64 位运行时，以本机加载结果为准。")
 if(target.isFile){
 TextButton(enabled=selected!=target.name,onClick={selected=target.name;settings.edit().putString("local",selected).apply();onChange()}){Text(if(selected==target.name)"已选择 Qwen" else "使用 Qwen")}
 TextButton(onClick={if(modelLock.tryLock()){try{if(target.delete()){selected="teacher.task";settings.edit().putString("local",selected).apply();status="已删除 Qwen";onChange()}}finally{modelLock.unlock()}}}){Text("删除 Qwen")}
 }else if(progress<0) OutlinedButton(onClick={confirm=true}){Text(if(part.length()>0)"续传 Qwen 模型" else "下载 Qwen 模型")}
 if(File(ctx.filesDir,"teacher.task").exists())TextButton(onClick={selected="teacher.task";settings.edit().putString("local",selected).apply();onChange()}){Text("使用手动导入的模型")}
 if(progress>=0){Text("已下载 $progress%");TextButton(onClick={job?.cancel()}){Text("暂停下载")}}
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("从 Hugging Face 下载模型？")},text={Text("下载会使用网络流量，文件仅保存在本机。Apache 2.0 允许按许可证条件使用与分发。下载后会校验完整文件。")},dismissButton={TextButton(onClick={confirm=false}){Text("取消")}},confirmButton={TextButton(onClick={
 confirm=false;progress=0
 job=scope.launch{
 try{withContext(Dispatchers.IO){
 require(Build.SUPPORTED_64_BIT_ABIS.any{it=="arm64-v8a"||it=="x86_64"}){"当前设备不支持此模型的运行架构"}
 require(modelLock.tryLock()){"模型正在使用"}
 try{
 var offset=part.length()
 if(offset>SIZE){part.delete();offset=0}
 require(ctx.filesDir.usableSpace>SIZE-offset+67108864L){"可用存储不足"}
 if(offset<SIZE){
 val request=Request.Builder().url(URL).apply{if(offset>0)header("Range","bytes=$offset-")}.build()
 downloader.newCall(request).execute().use{r->
 require(r.code==200||r.code==206){"下载服务返回 HTTP ${r.code}"}
 val append=r.code==206
 if(append)require(r.header("Content-Range").orEmpty().startsWith("bytes $offset-")){"服务器返回了不匹配的续传位置"}
 var count=if(append)offset else 0L
 val input=r.body?.byteStream()?:throw IOException("文件流不可用")
 java.io.FileOutputStream(part,append).use{out->val buf=ByteArray(131072);var last=-1
 while(true){ensureActive();val n=input.read(buf);if(n<0)break;count+=n;require(count<=SIZE){"下载超出声明大小"};out.write(buf,0,n)
 val pct=(count*100/SIZE).toInt();if(pct!=last){last=pct;withContext(Dispatchers.Main){progress=pct}}}
 }
 }}
 require(part.length()==SIZE){"传输中断，可继续下载"}
 val digest=MessageDigest.getInstance("SHA-256")
 part.inputStream().use{val buf=ByteArray(131072);while(true){ensureActive();val n=it.read(buf);if(n<0)break;digest.update(buf,0,n)}}
 if(digest.digest().joinToString(""){"%02x".format(it)}!=SHA){part.delete();error("校验失败，请重新下载")}
 android.system.Os.rename(part.absolutePath,target.absolutePath)
 }finally{modelLock.unlock()}
 };selected=target.name;settings.edit().putString("local",selected).apply();status="已校验并选择 Qwen";onChange()
 }catch(e:CancellationException){status="已暂停，保留已下载的数据";throw e}catch(e:Exception){status=e.message?:"下载失败"}finally{progress=-1}
 }
 }){Text("确认下载")}})
 if(status.isNotBlank())Text(status)
}
