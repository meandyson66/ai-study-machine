package cn.study.machine

import android.annotation.SuppressLint
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

internal fun recognizer() = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
enum class ScanStage(val label:String){
 IDLE("等待开始"),SCANNING("正在寻找题目"),STABILIZING("正在判断画面稳定性"),CAPTURING("正在抓取题目画面"),
 RECOGNIZING("本机文字识别中"),SOLVING("正在解题"),EXPLAINING("正在讲解"),ERROR("请检查题目或重试")
}

@SuppressLint("UnsafeOptInUsageError", "MissingPermission")
@Composable
fun Scanner(previousKey:String, onPhase:(ScanStage)->Unit,onText: (List<String>) -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val controller = remember { LifecycleCameraController(context) }
    val manual = remember { AtomicBoolean(false) }
    val deliver by rememberUpdatedState(onText)
    val phase by rememberUpdatedState(onPhase)
    var status by remember { mutableStateOf("正在打开后置摄像头") }
    var torch by remember { mutableStateOf(false) }
    val main = context.mainExecutor
    DisposableEffect(owner) {
        val reader = recognizer()
        val executor = Executors.newSingleThreadExecutor()
        val active = AtomicBoolean(true)
        var previous = IntArray(0)
        var since = 0L
        var lastText = previousKey
        var inFlight=false
        var closed=false
        fun releaseIfIdle(){if(!active.get()&&!inFlight&&!closed){closed=true;reader.close();executor.shutdown()}}
        var nextScan = 0L
        val power=context.getSystemService(android.os.PowerManager::class.java)
        val battery=context.getSystemService(android.os.BatteryManager::class.java)
        var nextPowerCheck=0L
        var lowPower=false
        var lastStatus=""
        fun report(message: String,stage:ScanStage=ScanStage.SCANNING) {if(message==lastStatus)return;lastStatus=message;main.execute { if (active.get()){status = message;phase(stage)} }}
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
        controller.setImageAnalysisAnalyzer(executor, ImageAnalysis.Analyzer { frame ->
            var handedOff = false
            try {
                if(!active.get())return@Analyzer
                val now = SystemClock.elapsedRealtime()
                val force = manual.getAndSet(false)
                if(now>=nextPowerCheck){
                    val level=battery.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    lowPower=power.isPowerSaveMode||(level in 0..10&&!battery.isCharging)
                    nextPowerCheck=now+5000
                }
                if(power.currentThermalStatus>=android.os.PowerManager.THERMAL_STATUS_SEVERE){
                    report("设备温度较高，暂停识别，请等待降温",ScanStage.ERROR);return@Analyzer
                }
                if(lowPower&&!force){report("节电模式已暂停自动扫描，可手动抓拍");return@Analyzer}
                if (now < nextScan && !force) return@Analyzer
                val samples = fingerprint(frame)
                val movement = if(previous.isEmpty()) 255.0 else samples.indices.sumOf { abs(samples[it] - previous[it]) }.toDouble()/samples.size
                previous = samples
                if(movement > 8) since = now
                if (!force && (movement > 8 || now-since < 850)) {
                    report("保持画面稳定，对准一道或多道题",ScanStage.STABILIZING)
                    return@Analyzer
                }
                val luma=frame.planes[0]
                if (!force && !FocusMeasure.isSharp(luma.buffer,frame.width,frame.height,luma.rowStride,luma.pixelStride)) {
                    report("文字可能模糊，请靠近或轻触文字对焦")
                    return@Analyzer
                }
                val media = frame.image ?: return@Analyzer
                report("已锁定画面",ScanStage.CAPTURING)
                val input = InputImage.fromMediaImage(media, frame.imageInfo.rotationDegrees)
                report("正在离线识别…",ScanStage.RECOGNIZING)
                reader.process(input).addOnSuccessListener(executor) { result ->
                    val blocks = result.textBlocks.map { it.text.trim() }.filter { it.isNotEmpty() }
                    val key = blocks.joinToString("").filterNot { it.isWhitespace() }
                    if (blocks.isEmpty()) report("没有读到文字，请调整角度再试")
                    else if (key == lastText && !force) report("已识别此题，请切换题目")
                    else {
                        lastText = key
                        main.execute { if (active.get()) deliver(blocks) }
                    }
                }.addOnFailureListener(executor) { report("识别失败，可重新抓拍",ScanStage.ERROR) }
                 .addOnCompleteListener(executor) { nextScan=SystemClock.elapsedRealtime()+650; frame.close();inFlight=false;releaseIfIdle() }
                handedOff=true;inFlight=true
            } catch(e: Exception) { report("取帧失败，请重试") }
            finally { if(!handedOff) frame.close() }
        })
        try { controller.bindToLifecycle(owner) } catch(e: Exception) { status="相机不可用，可导入图片" }
        onDispose {
            active.set(false)
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            if(!executor.isShutdown)runCatching{executor.execute{releaseIfIdle()}}
        }
    }
    AndroidView(factory={ PreviewView(it).apply { this.controller=controller } }, modifier=Modifier.fillMaxWidth().height(300.dp))
    Text(status)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        Button(onClick={ manual.set(true) }) { Text("立即抓拍") }
        OutlinedButton(onClick={
            if(controller.cameraInfo?.hasFlashUnit()==true) {
                val requested = !torch
                val task=controller.enableTorch(requested)
                task.addListener({ try { task.get(); torch=requested } catch(e:Exception){ status="补光灯不可用" } }, main)
            } else status="设备没有可用补光灯"
        }) { Text(if(torch) "关闭补光" else "补光") }
    }
}
private fun fingerprint(frame: ImageProxy): IntArray {
    val plane=frame.planes[0]
    val data=plane.buffer
    return IntArray(192) {
        val x=(it%16*2+1)*frame.width/32
        val y=(it/16*2+1)*frame.height/24
        data.get(y*plane.rowStride+x*plane.pixelStride).toInt() and 255
    }
}
