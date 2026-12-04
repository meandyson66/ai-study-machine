package cn.study.machine

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable fun VoiceInput(onText:(String)->Unit){
 val ctx=LocalContext.current
 if(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)) {Text("此设备未提供端侧语音识别，可直接输入文字。",style=MaterialTheme.typography.bodySmall);return}
 var engine by remember {mutableStateOf<SpeechRecognizer?>(null)}
 var status by remember {mutableStateOf("")}
 val deliver by rememberUpdatedState(onText)
 fun start(){
 try{
 engine?.destroy()
 val r=SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx);engine=r
 r.setRecognitionListener(object:RecognitionListener{
 override fun onReadyForSpeech(params:Bundle?){status="请开始说话"}
 override fun onBeginningOfSpeech(){}
 override fun onRmsChanged(rmsdB:Float){}
 override fun onBufferReceived(buffer:ByteArray?){}
 override fun onEndOfSpeech(){status="正在本机转写"}
 override fun onError(error:Int){status="离线语音不可用（$error），请使用文字输入"}
 override fun onResults(results:Bundle?){val text=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull();if(!text.isNullOrBlank())deliver(text);status=""}
 override fun onPartialResults(partialResults:Bundle?){}
 override fun onEvent(eventType:Int,params:Bundle?){}
 })
 r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"zh-CN").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true))
 }catch(e:Exception){status="本机识别引擎无法启动"}
 }
 val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){if(it)start() else status="麦克风权限未开启，可输入文字"}
 DisposableEffect(Unit){onDispose{engine?.destroy()}}
 TextButton(onClick={if(ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)start() else permission.launch(Manifest.permission.RECORD_AUDIO)}){Text("离线语音输入")}
 if(status.isNotBlank())Text(status)
}
