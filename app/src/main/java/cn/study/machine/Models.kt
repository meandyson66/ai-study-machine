package cn.study.machine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.OpenableColumns
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.KeyStore
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal fun Context.prefs()=getSharedPreferences("models",Context.MODE_PRIVATE)
internal val modelLock=kotlinx.coroutines.sync.Mutex()
private fun secret():SecretKey {
 val ks=KeyStore.getInstance("AndroidKeyStore").apply{load(null)}
 return ks.getKey("teacher-access",null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").apply {
 init(KeyGenParameterSpec.Builder("teacher-access",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
 }.generateKey()
}
internal fun encrypt(value:String):String {
 val c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,secret())
 return listOf(c.iv,c.doFinal(value.toByteArray())).joinToString("."){Base64.encodeToString(it,Base64.NO_WRAP)}
}
private fun decrypt(value:String):String{
 val p=value.split('.');val c=Cipher.getInstance("AES/GCM/NoPadding")
 c.init(Cipher.DECRYPT_MODE,secret(),GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)))
 return String(c.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),Charsets.UTF_8)
}
internal interface TeacherProvider { suspend fun answer(turns:List<Pair<String,String>>, partial:(String)->Unit):String }
internal class LocalProvider(val context:Context):TeacherProvider{
 override suspend fun answer(turns:List<Pair<String,String>>, partial:(String)->Unit):String=withContext(Dispatchers.IO) {
 require(modelLock.tryLock()){"模型正在使用，请稍后再试"}
 try {
 val f=File(context.filesDir,context.prefs().getString("local","teacher.task")?:"teacher.task");require(f.exists()){"请先导入兼容的 .task 文本模型"}
 require(Build.SUPPORTED_64_BIT_ABIS.any{it=="arm64-v8a"||it=="x86_64"}){"此模型需要兼容的 64 位运行时"}
 val power=context.getSystemService(PowerManager::class.java)
 require(power.currentThermalStatus<PowerManager.THERMAL_STATUS_SEVERE){"设备温度过高，请稍后再试"}
 val mem=ActivityManager.MemoryInfo();context.getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
 require(!mem.lowMemory && mem.availMem>f.length()+256L*1024*1024){"当前可用内存不足"}
 val options=LlmInference.LlmInferenceOptions.builder().setModelPath(f.absolutePath).setPreferredBackend(LlmInference.Backend.CPU).setMaxTokens(1024).build()
 val llm=LlmInference.createFromOptions(context,options)
 try {
 val session=LlmInferenceSession.createFromOptions(llm,LlmInferenceSession.LlmInferenceSessionOptions.builder().build())
 try {
 ensureActive()
 val prompt=turns.joinToString("\n"){it.first+"："+it.second}
 require(session.sizeInTokens(prompt)<800){"对话超出本机模型上下文，请缩短题目"}
 session.addQueryChunk(prompt)
 val future=session.generateResponseAsync { chunk,_->partial(chunk) }
 try {
 suspendCancellableCoroutine<String>{cont->
 cont.invokeOnCancellation{runCatching{session.cancelGenerateResponseAsync()}}
 future.addListener({try{val result=future.get();if(cont.isActive)cont.resume(result)}catch(e:Exception){if(cont.isActive)cont.resumeWithException(e)}},java.util.concurrent.Executor{it.run()})
 }
 }finally{withContext(NonCancellable+Dispatchers.IO){runCatching{future.get()}}}
 }finally{session.close()}
 } finally { llm.close() }
 }finally{modelLock.unlock()}
 }
}
private val client=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false).callTimeout(75,TimeUnit.SECONDS).build()
private class SelfHostedProvider(context:Context):RemoteProvider(context,"self")
private class FreeApiProvider(context:Context):RemoteProvider(context,"free")
private class PaidApiProvider(context:Context):RemoteProvider(context,"paid")
private const val ROUTER="https://openrouter.ai/api/v1/chat/completions"
internal open class RemoteProvider(val context:Context,val route:String,private val transport:OkHttpClient=client):TeacherProvider {
 override suspend fun answer(turns:List<Pair<String,String>>, partial:(String)->Unit):String {
 val prefs=context.prefs()
 require(prefs.getBoolean("self",false)){"完全离线模式已阻止网络请求"}
 require(prefs.getString("route","self")==route){"服务配置已更改，请重新打开对话"}
 val model=prefs.getString("name","").orEmpty()
 SpendPolicy.allowRoute(prefs.getString("mode","offline"),route,model)
 val url=prefs.getString("url","").orEmpty()
 require(url.startsWith("https://")){"请配置 HTTPS 自建服务地址"}
 val json=JSONObject().put("model",prefs.getString("name","")).put("stream",true).put("messages",JSONArray().apply{
 turns.forEach{(role,body)->put(JSONObject().put("role",role).put("content",body))}
 })
 val auth=decrypt(prefs.getString("token","").orEmpty())
 if(route=="free"||route=="paid"){
 require(url==ROUTER){"第三方令牌只可发送至配置的官方接口"}
 val provider=JSONObject().put("allow_fallbacks",false).put("data_collection","deny")
 if(route=="free")provider.put("max_price",JSONObject().put("prompt",0).put("completion",0).put("request",0).put("image",0))
 json.put("provider",provider).put("max_tokens",512).put("plugins",JSONArray())
 if(route=="paid")withContext(Dispatchers.IO){
 val check=Request.Builder().url("https://openrouter.ai/api/v1/key").header("Authorization","Bearer "+auth).get().build()
 transport.newCall(check).execute().use{r->
 require(r.isSuccessful){"无法验证服务端额度，已停止发送题目"}
 val data=JSONObject(r.peekBody(65536L).string()).getJSONObject("data")
 require(data.has("limit_reset") && !data.optBoolean("is_management_key",true)){"密钥类型或重置规则不可验证"}
 SpendPolicy.checkBudget(prefs.getString("budget",""),data.optString("limit"),data.optString("limit_remaining"),!data.isNull("limit_reset"),data.optBoolean("include_byok_in_limit",false))
 prefs.edit().putString("balance",data.optString("limit_remaining")).apply()
 }}
 }
 val call=transport.newCall(Request.Builder().url(url).header("Authorization","Bearer "+auth).post(json.toString().toRequestBody("application/json".toMediaType())).build())
 return suspendCancellableCoroutine { cont->
 cont.invokeOnCancellation{call.cancel()}
 call.enqueue(object:Callback{
 override fun onFailure(call:Call,e:IOException){if(cont.isActive)cont.resumeWithException(IOException("连接失败或请求超时"))}
 override fun onResponse(call:Call,response:Response){response.use{r->
 try{require(r.isSuccessful){"服务器返回 HTTP ${r.code}"}
 val content=if(r.header("Content-Type").orEmpty().contains("text/event-stream")){
 val output=StringBuilder()
 val source=r.body?.source()?:error("服务返回空内容")
 while(!source.exhausted()){
 val line=source.readUtf8LineStrict(65536)
 if(!line.startsWith("data:"))continue
 val payload=line.substring(5).trim()
 if(payload=="[DONE]")break
 val delta=JSONObject(payload).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")?.optString("content").orEmpty()
 require(output.length+delta.length<100000){"回复过长"}
 output.append(delta);if(delta.isNotEmpty())partial(delta)
 }
 output.toString()
 }else JSONObject(r.peekBody(512*1024L).string()).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
 require(content.isNotBlank()){"服务返回空内容"};if(cont.isActive)cont.resume(content)
 }catch(e:Exception){if(cont.isActive)cont.resumeWithException(e)}
 }}
 })
 }
 }
}
@Composable fun ModelPanel(chat:Boolean, initial:String="",db:Records?=null,ocrSource:String=""){
 val ctx=LocalContext.current.applicationContext
 val prefs=remember{ctx.prefs()}
 val scope=rememberCoroutineScope()
 var status by remember {mutableStateOf("")}
 var self by remember{mutableStateOf(prefs.getBoolean("self",false))}
 var route by remember{mutableStateOf(prefs.getString("route","self").orEmpty())}
 var service by remember{mutableStateOf(if(self)route else "self")}
 var budget by rememberSaveable{mutableStateOf(prefs.getString("budget","").orEmpty())}
 val routeLabel=when(route){"free"->"免费额度";"paid"->"付费模型";else->"自建服务"}
 var url by rememberSaveable{mutableStateOf(prefs.getString("url","").orEmpty())}
 var name by rememberSaveable{mutableStateOf(prefs.getString("name","").orEmpty())}
 var token by remember{mutableStateOf("")}
 var expected by rememberSaveable{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)}
 var job by remember{mutableStateOf<Job?>(null)}
 val file=File(ctx.filesDir,"teacher.task")
 val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
 if(uri!=null){busy=true;job=scope.launch{
 try{withContext(Dispatchers.IO){
 require(modelLock.tryLock()){"模型正在使用"}
 val tmp=File(ctx.filesDir,"teacher.download")
 try{
 val size=ctx.contentResolver.query(uri,arrayOf(OpenableColumns.SIZE),null,null,null)?.use{if(it.moveToFirst())it.getLong(0)else -1L}?:-1L
 require(size>0 && ctx.filesDir.usableSpace>size+64L*1024*1024){"文件大小未知或存储不足"}
 val digest=MessageDigest.getInstance("SHA-256")
 ctx.contentResolver.openInputStream(uri)!!.use{input->tmp.outputStream().use{out->
 val buf=ByteArray(65536);var total=0L
 while(true){ensureActive();val n=input.read(buf);if(n<0)break;total+=n;require(total<=size){"文件大小变化"};out.write(buf,0,n);digest.update(buf,0,n)}
 require(total==size){"模型文件不完整"}
 }}
 val hash=digest.digest().joinToString(""){"%02x".format(it)}
 require(hash.equals(expected.trim(),true)){"SHA-256 与提供的校验值不符"}
 android.system.Os.rename(tmp.absolutePath,file.absolutePath)
 }finally{tmp.delete();modelLock.unlock()}
 };status="模型已校验并导入，首次解题时检测运行兼容性"
 }catch(e:CancellationException){throw e}catch(e:Exception){status=e.localizedMessage?:"模型导入失败"}finally{busy=false}
 }}
 }
 if(!chat){
 Text("运行方式",style=MaterialTheme.typography.titleLarge)
 Text(if(self)"当前使用 "+routeLabel+"，每次发送前确认。" else "当前使用完全免费模式，本机离线推理。")
 Button(onClick={prefs.edit().putBoolean("self",false).putString("mode","offline").apply();self=false;status="已启用本机推理"}){Text("完全免费 · 使用本机")}
 ModelDownload(ctx){status="已更新模型选择"}
 Text("本机文本模型",style=MaterialTheme.typography.titleLarge)
 Text("导入合法取得的 MediaPipe .task 模型，并填写发布者提供的 SHA-256。可用空间 ${ctx.filesDir.usableSpace/1048576} MB。"+if(file.exists())"已安装 ${file.length()/1048576} MB。" else "尚未安装模型。")
 OutlinedTextField(expected,{expected=it},label={Text("发布者的 SHA-256")},modifier=Modifier.fillMaxWidth())
 Button(enabled=!busy && expected.matches(Regex("[a-fA-F0-9]{64}")),onClick={pick.launch(arrayOf("*/*"))}){Text("选择模型文件")}
 if(file.exists()) TextButton(enabled=!busy,onClick={if(modelLock.tryLock()){try{status=if(file.delete())"已删除模型" else "删除失败"}finally{modelLock.unlock()}}else status="模型正在使用"}){Text("删除本机模型")}
 Text("外部教学服务",style=MaterialTheme.typography.titleLarge)
 listOf("self" to "自建服务","free" to "智能节省 · 免费额度","paid" to "高精度 · 付费模型").forEach{(id,label)->TextButton(onClick={service=id;token=""}){Text((if(service==id)"✓  " else "")+label)}}
 if(service=="self"){
 Text("支持 Ollama 的 OpenAI 兼容路由。请使用由家长管理、带认证的 HTTPS 服务。")
 OutlinedTextField(url,{url=it},label={Text("完整 HTTPS 地址（含 /v1/chat/completions）")},modifier=Modifier.fillMaxWidth())
 }else if(service=="free")Text("通过 OpenRouter 使用以 :free 结尾的模型，限制输入、输出和请求价格为零。额度用尽时停止。")
 else {
 Text("OpenRouter 付费推理。请使用独立、非管理、无周期重置且将 BYOK 计入限额的专用密钥。每次均需家长验证；实际账单以服务商记录为准。")
 OutlinedTextField(budget,{budget=it},label={Text("该密钥的累计预算上限（美元）")})
 prefs.getString("balance",null)?.let{Text("上次请求前服务端剩余额度 USD "+it)}
 }
 OutlinedTextField(name,{name=it},label={Text("模型名称")},modifier=Modifier.fillMaxWidth())
 OutlinedTextField(token,{token=it},label={Text("访问令牌")},visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
 OutlinedButton(onClick={try{
 val endpoint=if(service=="self")url else ROUTER
 val u=java.net.URI(endpoint);require(u.scheme=="https"&&!u.host.isNullOrBlank()&&u.userInfo==null&&u.query==null&&u.fragment==null&&name.isNotBlank()&&token.isNotBlank()){"请填写有效的 HTTPS 地址、模型和令牌"}
 require(service!="self"||!u.host.equals("openrouter.ai",true)){"请选择免费额度或付费模型入口"}
 val costMode=when(service){"paid"->"precision";"free"->"saving";else->"offline"}
 SpendPolicy.allowRoute(costMode,service,name)
 if(service=="paid")SpendPolicy.checkBudget(budget,budget,budget,false,true)
 prefs.edit().putString("url",endpoint).putString("name",name).putString("token",encrypt(token)).putString("budget",budget).putString("route",service).putString("mode",costMode).remove("balance").putBoolean("self",true).apply()
 url=endpoint;route=service;token="";self=true;status="已保存配置"
 }catch(e:Exception){status=e.message?:"配置未保存"}}){Text("保存并启用")}
 }else{
 var input by rememberSaveable{mutableStateOf(initial)}
 var streamed by remember{mutableStateOf("")}
 val history=remember{mutableStateListOf<Pair<String,String>>()}
 val recent=remember{object:LinkedHashMap<List<Pair<String,String>>,String>(8,0.75f,true){override fun removeEldestEntry(eldest:MutableMap.MutableEntry<List<Pair<String,String>>,String>?)=size>8}}
 var confirm by remember{mutableStateOf(false)}
 var grade by rememberSaveable{mutableStateOf("小学六年级")}
 val modes=listOf("启发式教学","详细讲解","答案核对")
 var mode by rememberSaveable{mutableStateOf(modes.first())}
 var selectMode by remember{mutableStateOf(false)}
 OutlinedTextField(grade,{grade=it},label={Text("年级")})
 TextButton(onClick={selectMode=!selectMode}){Text("教学方式 · "+mode)}
 if(selectMode)modes.forEach{m->TextButton(onClick={mode=m;selectMode=false}){Text(m)}}
 Text(if(self)routeLabel+" · 仅发送确认的文字" else "本机模型 · 离线")
 history.forEach{(r,b)->if(r=="user")Text("提问  "+b)else FormattedAnswer(b)}
 if(busy&&streamed.isNotEmpty())Text(streamed)
 OutlinedTextField(input,{input=it.take(2000)},label={Text("题目或追问")},modifier=Modifier.fillMaxWidth())
 VoiceInput { input=it.take(2000) }
 fun ask(){
 val q=input.trim();val provider:TeacherProvider=if(!self)LocalProvider(ctx)else when(route){"paid"->PaidApiProvider(ctx);"free"->FreeApiProvider(ctx);else->SelfHostedProvider(ctx)}
 val turns=listOf("system" to ("你是一位用简体中文授课的老师。年级：$grade。教学方式：$mode。核对模式先询问学生答案。区分已验证与推测，不确定时说明缺少的信息。数学公式可用 LaTeX。"+LessonAnswer.instruction))+history.takeLast(6)+("user" to q)
 busy=true;streamed="";status="正在准备讲解…"
 job=scope.launch{try{
 val answer=recent[turns]?:withTimeout(if(self)120000L else 300000L){provider.answer(turns){piece->scope.launch(Dispatchers.Main.immediate){if(busy)streamed+=piece}}}.also{recent[turns]=it};ensureActive()
 val lesson=LessonAnswer.parse(answer,q,if(history.isEmpty())ocrSource else "")
 val display=lesson?.display()?:answer
 db?.add(q,lesson?.data?.toString()?:answer,(lesson?.subject?:"AI 对话")+" · "+grade)
 history.add("user" to q);history.add("assistant" to display);input="";status=if(lesson==null)"模型返回了自由文本，已按原文保存。" else "讲解已保存到学习历史"
 }catch(e:TimeoutCancellationException){status="讲解超时，请缩短问题或切换模型"}catch(e:CancellationException){status="已取消";throw e}catch(e:Exception){status=e.localizedMessage?:"当前设备或服务无法运行模型"}catch(e:LinkageError){status="当前设备与推理运行时不兼容"}finally{busy=false}}
 }
 Button(enabled=!busy&&input.isNotBlank(),onClick={if(self)confirm=true else ask()}){Text("提问")}
 if(history.isNotEmpty())listOf("换个更简单的说法","重新分步讲解","出一道类似练习题并验证答案").forEach{follow->TextButton(enabled=!busy,onClick={input=follow}){Text(follow)}}
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("发送给"+routeLabel+"？")},text={Column{Text("将向 "+java.net.URI(url).host+" 发送年级、当前问题及最近三轮对话。请先移除姓名等个人信息。")
 if(route=="paid")FamilyControls(configurationGate=true){Text("本次请求会使用付费额度。密钥累计预算为 USD "+budget+"。");Button(onClick={confirm=false;ask()}){Text("家长授权本次付费请求")}}
 }},confirmButton={if(route!="paid")TextButton(onClick={confirm=false;ask()}){Text("同意发送")}},dismissButton={TextButton(onClick={confirm=false}){Text("取消")}})
 }
 if(busy){LinearProgressIndicator(Modifier.fillMaxWidth());TextButton(onClick={job?.cancel();status="正在结束任务"}){Text("取消任务")}}
 if(status.isNotEmpty()) Text(status)
}
