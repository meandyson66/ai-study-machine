package cn.study.machine

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.ImageDecoder
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.*
import java.util.Locale

class MainActivity:ComponentActivity() {
 private lateinit var db:Records
 private var voice:TextToSpeech?=null
 private var ready=false
 private var speed by mutableFloatStateOf(1f)
 private var paused by mutableStateOf(false)
 private var spoken by mutableStateOf("")
 private var spokenLang="zh"
 private var speechOffset=0
 private var segmentBase=0
 private var speechToken=0L
 private var textScale by mutableFloatStateOf(1f)
 private fun stopSpeech(){speechToken++;voice?.stop();spoken="";speechOffset=0;paused=false}
 private fun say(text:String,lang:String="zh"){
    spoken=text.take(3900);spokenLang=lang;speechOffset=0;paused=false
    if(voice==null){
      voice=TextToSpeech(this){code->runOnUiThread{ready=code==TextToSpeech.SUCCESS
      if(ready && spoken.isNotBlank())playSpeech() else if(!ready)android.widget.Toast.makeText(this,"系统语音引擎不可用",0).show()}}
      voice?.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener(){
      override fun onStart(id:String?){}
      override fun onDone(id:String?){runOnUiThread{if(id==speechToken.toString())stopSpeech()}}
      @Deprecated("TTS callback") override fun onError(id:String?){runOnUiThread{if(id==speechToken.toString())stopSpeech()}}
      override fun onRangeStart(id:String?,start:Int,end:Int,frame:Int){runOnUiThread{if(id==speechToken.toString())speechOffset=segmentBase+start}}
      })
    }else if(ready)playSpeech()
 }
 private fun playSpeech(){
    val t=voice
    val v=if(ready) t?.voices?.firstOrNull{it.locale.language==spokenLang&&!it.isNetworkConnectionRequired} else null
    if(v==null){stopSpeech();android.widget.Toast.makeText(this,"没有可用的离线语音，请检查系统语音包",0).show();return}
    segmentBase=speechOffset.coerceIn(0,spoken.length);paused=false;speechToken++
    t?.voice=v;t?.setSpeechRate(speed);t?.speak(spoken.substring(segmentBase),TextToSpeech.QUEUE_FLUSH,null,speechToken.toString())
 }
 override fun onCreate(savedInstanceState:Bundle?) {
 super.onCreate(savedInstanceState)
 db=Records(this)
 textScale=getSharedPreferences("display",0).getFloat("scale",1f)
 setContent {
 val colors=if(isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(primary=Color(0xff244fc5),background=Color(0xfff7f9ff),primaryContainer=Color(0xffdee7ff))
 val systemDensity=androidx.compose.ui.platform.LocalDensity.current
 CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(systemDensity.density,systemDensity.fontScale*textScale)){
 MaterialTheme(colorScheme=colors) {Surface(modifier=Modifier.fillMaxSize(),color=colors.background){ Study() }}}
 }
 }
 override fun onStop(){stopSpeech();super.onStop()}
 override fun onDestroy(){voice?.shutdown();db.close();super.onDestroy()}

 @Composable private fun Study(){
 var page by rememberSaveable {mutableStateOf("学习台")}
 TrackStudy(db,page in setOf("实时识题","数学辅导","作业批改","AI老师","专项练习","英语学习","同步课堂","错题本"))
 var question by rememberSaveable {mutableStateOf("")}
 var candidates by remember {mutableStateOf(emptyList<String>())}
 var active by remember {mutableStateOf(false)}
 var scanStage by remember{mutableStateOf(ScanStage.IDLE)}
 var rawOcr by rememberSaveable{mutableStateOf("")}
 var previousKey by rememberSaveable{mutableStateOf("")}
 var scanned by remember {mutableStateOf<String?>(null)}
 var message by remember {mutableStateOf("")}
 var pendingImport by remember {mutableIntStateOf(0)}
 var busy by remember {mutableStateOf(false)}
 var crop by remember {mutableStateOf<android.graphics.Bitmap?>(null)}
 val scope=rememberCoroutineScope()
 fun navigate(to:String){pendingImport++;crop=null;busy=false;active=false;scanStage=ScanStage.IDLE;scanned=null;candidates=emptyList();message="";stopSpeech();page=to}
 BackHandler(page!="学习台"){navigate("学习台")}
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ok->
 if(page=="实时识题"){active=ok;if(!ok)message="相机权限未开启。可导入图片或手动输入。"}
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
 if(uri!=null){
   val ticket=++pendingImport;busy=true;active=false;message="正在本机读取图片…"
   scope.launch {
    val reader=recognizer()
    try{
      val bitmap=withContext(Dispatchers.IO){ ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)){d,info,_->
       val size=info.size;val scale=minOf(1.0,2200.0/maxOf(size.width,size.height))
       d.setTargetSize(maxOf(1,(size.width*scale).toInt()),maxOf(1,(size.height*scale).toInt()));d.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
      }}
      reader.close();if(ticket==pendingImport){crop=bitmap;message="";busy=false}else bitmap.recycle()
    }catch(e:Exception){reader.close();if(ticket==pendingImport){message="无法读取这张图片";busy=false}}
   }
 }
 }
 BoxWithConstraints(Modifier.fillMaxSize().systemBarsPadding()){
 val wide=maxWidth>=650.dp
 key(page){Column(Modifier.widthIn(max=900.dp).fillMaxWidth().align(androidx.compose.ui.Alignment.TopCenter).verticalScroll(rememberScrollState()).padding(if(wide)32.dp else 18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 if(page!="学习台") TextButton(onClick={navigate("学习台")}){Text("‹  学习台")}
 Text(page,style=MaterialTheme.typography.headlineLarge)
 if(spoken.isNotEmpty()){Row{TextButton(onClick={if(paused)playSpeech() else {speechToken++;voice?.stop();paused=true}}){Text(if(paused)"继续朗读" else "暂停朗读")};TextButton(onClick={stopSpeech()}){Text("结束朗读")}};Text("语速 "+String.format("%.1f",speed)+" 倍");Slider(value=speed,onValueChange={speed=it},valueRange=0.6f..1.6f,onValueChangeFinished={if(!paused)playSpeech()})}
 if(page=="学习台"){
 Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer),shape=RoundedCornerShape(24.dp)){Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
 Text("实时识题",style=MaterialTheme.typography.headlineMedium)
 Text("对准印刷题目，保持片刻稳定。")
 Button(onClick={rawOcr="";question="";navigate("实时识题");if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)active=true else permission.launch(Manifest.permission.CAMERA)}){Text("打开摄像头")}
 }}
 val pages=listOf("数学辅导","AI老师","作业批改","错题本","同步课堂","专项练习","英语学习","学习历史","学习报告","AI模型管理","家长管理")
 pages.chunked(if(wide)3 else 2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){row.forEach{p->OutlinedCard(onClick={rawOcr="";question="";navigate(p)},modifier=Modifier.weight(1f)){Text(p,Modifier.padding(16.dp))}};repeat((if(wide)3 else 2)-row.size){Spacer(Modifier.weight(1f))}}}
 } else {
 if(page in listOf("实时识题","作业批改")){
 if(page=="实时识题")Text(scanStage.label,style=MaterialTheme.typography.labelMedium)
 if(active) Scanner(previousKey,{scanStage=it}) { blocks-> rawOcr=blocks.first();previousKey=blocks.joinToString("").filterNot(Char::isWhitespace);scanStage=if(blocks.size==1)ScanStage.SOLVING else ScanStage.IDLE; candidates=blocks;question=blocks.first();active=false;scanned=if(blocks.size==1)question else null;message="请核对识别结果" }
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
 if(page=="实时识题"&&!active) Button(onClick={if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)active=true else permission.launch(Manifest.permission.CAMERA)}){Text("扫描题目")}
 OutlinedButton(enabled=!busy,onClick={picker.launch("image/*")}){Text("导入图片")}
 }
 crop?.let { image->CropImage(image,{bitmap->
 val ticket=++pendingImport
 crop=null;busy=true;message="正在本机识别选区…"
 val reader=recognizer()
      PrintedPage.read(reader,bitmap).addOnSuccessListener { blocks->
        if(ticket==pendingImport){
        rawOcr=blocks.firstOrNull().orEmpty();candidates=blocks;question=if(page=="作业批改") blocks.joinToString("\n") else blocks.firstOrNull().orEmpty()
        scanned=if(page=="实时识题" && blocks.size==1) question else null
        message=if(blocks.isEmpty())"未读到印刷文字，请换图或手动输入。" else "已识别 ${blocks.size} 个文字区域，请核对。"
        }
      }.addOnFailureListener{if(ticket==pendingImport)message="图片识别失败，可重试"}.addOnCompleteListener{reader.close();bitmap.recycle();if(ticket==pendingImport)busy=false}
 },{crop=null;message=""}) }
 if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
 if(message.isNotEmpty()) Text(message)
 if(page=="实时识题"&&candidates.size>1) candidates.take(20).forEachIndexed{i,s->TextButton(onClick={rawOcr=s;question=s}){Text("区域 ${i+1}  "+s.take(40))}}
 }
 when(page){
 "实时识题","数学辅导"->{Tutor(question,{scanned=null;question=it},db,{say(it)},{stopSpeech()},scanned){scanStage=it};if(question.isNotBlank())OutlinedButton(onClick={navigate("AI老师")}){Text("带着这道题问 AI老师")}}
 "学习历史","错题本","学习报告"->RecordPage(db,page){q->navigate("数学辅导");question=q}
 "作业批改","专项练习"->Workbook(db,page=="作业批改",question){say(it)}
 "同步课堂"->Courses(db)
 "英语学习"->EnglishStudy(db,{say(it,"en")}){prompt->navigate("AI老师");question=prompt}
 "家长管理"->{ Text("界面字号 "+String.format("%.0f",textScale*100)+"%");Slider(value=textScale,onValueChange={textScale=it},valueRange=0.85f..1.45f,onValueChangeFinished={getSharedPreferences("display",0).edit().putFloat("scale",textScale).apply()});FamilyControls();Text("本机学习数据");Text("可查看实际学习记录、复习情况，或清空学习数据。");Button(onClick={navigate("学习历史")}){Text("管理学习记录")};OutlinedButton(onClick={navigate("学习报告")}){Text("查看学习报告")} }
 "AI老师"->ModelPanel(true,question,db,rawOcr)
 "AI模型管理"->FamilyControls(configurationGate=true){ModelPanel(false)}
 }
 }
 Spacer(Modifier.height(20.dp))
 }}
 }
 }
}

@Composable private fun Tutor(q:String,set:(String)->Unit,db:Records,speak:(String)->Unit,stop:()->Unit,scanned:String?,onPhase:(ScanStage)->Unit){
 var lesson by remember(q){mutableStateOf<MathTutor.Lesson?>(null)}
 var failure by remember(q){mutableStateOf("")}
 var reveal by remember(q){mutableStateOf(false)}
 var id by remember(q){mutableLongStateOf(-1)}
 var saved by remember(q){mutableStateOf(false)}
 LaunchedEffect(scanned){if(scanned!=null && scanned==q && q.isNotBlank()){
 try{require(!q.trim().matches(Regex("[0-9.]+"))){"仅识别到一个数，请检查题目是否完整"};val l=MathTutor.solve(q);lesson=l;id=db.add(q,l.answer(),l.topic());onPhase(ScanStage.EXPLAINING);speak(l.hint())}
 catch(e:IllegalArgumentException){onPhase(ScanStage.ERROR);failure="请核对题目。本机数学引擎暂时无法解析，可在 AI老师 中继续提问。"}
 }}
 OutlinedTextField(q,set,label={Text("题目")},placeholder={Text("例如 2(x + 3) = 14")},modifier=Modifier.fillMaxWidth())
 Button(enabled=q.isNotBlank(),onClick={try{val l=MathTutor.solve(q);lesson=l;failure="";if(id<0)id=db.add(q,l.answer(),l.topic())}catch(e:IllegalArgumentException){failure=e.message.orEmpty()}}){Text("查看思路")}
 if(failure.isNotBlank())Text(failure, color=MaterialTheme.colorScheme.error)
 lesson?.let{l->
 Text(l.topic(),style=MaterialTheme.typography.labelLarge);Text(l.hint())
 if(!reveal) OutlinedButton(onClick={reveal=true}){Text("展开分步解析")}
 else {l.steps().forEachIndexed{i,s->Text("${i+1}.   $s")};Text("答案  "+l.answer(),style=MaterialTheme.typography.titleLarge)}
 Row {TextButton(onClick={speak(if(reveal)l.steps().joinToString("。")+"。答案是"+l.answer() else l.hint())}){Text("朗读")};TextButton(onClick=stop){Text("停止")};TextButton(enabled=!saved,onClick={db.save(id);saved=true}){Text(if(saved)"已收藏" else "加入错题本")}}
 }
}

