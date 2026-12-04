package cn.study.machine

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable fun CropImage(source:Bitmap, onAccept:(Bitmap)->Unit, onCancel:()->Unit) {
 var image by remember(source){mutableStateOf(source)}
 var points by remember(image){mutableStateOf(listOf(Offset(0f,0f),Offset(1f,0f),Offset(1f,1f),Offset(0f,1f)))}
 var error by remember{mutableStateOf("")}
 var edited by remember(image){mutableStateOf(false)}
 var detected by remember(image){mutableStateOf(false)}
 LaunchedEffect(image){
 val found=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){
 val scale=min(1f,256f/max(image.width,image.height))
 val small=Bitmap.createScaledBitmap(image,max(1,(image.width*scale).roundToInt()),max(1,(image.height*scale).roundToInt()),true)
 try{val pixels=IntArray(small.width*small.height);small.getPixels(pixels,0,small.width,0,0,small.width,small.height)
 PageOutline.find(pixels,small.width,small.height)}finally{if(small!==image)small.recycle()}
 }
 if(!edited&&found!=null){points=List(4){Offset(found[it*2],found[it*2+1])};detected=true}
 }
 Text(if(detected)"已定位纸张，确认四角后识别。" else "拖动四角可裁剪题目并校正透视。")
 Canvas(Modifier.fillMaxWidth().aspectRatio(image.width.toFloat()/image.height).pointerInput(image){
 var index=0
 detectDragGestures(onDragStart={at->index=points.indices.minBy{(Offset(points[it].x*size.width,points[it].y*size.height)-at).getDistanceSquared()}}){change,delta->
 change.consume();edited=true;detected=false
 points=points.toMutableList().also{val p=it[index];it[index]=Offset((p.x+delta.x/size.width).coerceIn(0f,1f),(p.y+delta.y/size.height).coerceIn(0f,1f))}
 }
 }){
 drawImage(image.asImageBitmap(),dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()))
 val corners=points.map{Offset(it.x*size.width,it.y*size.height)}
 corners.indices.forEach{drawLine(Color.Blue,corners[it],corners[(it+1)%4],3.dp.toPx());drawCircle(Color.White,7.dp.toPx(),corners[it]);drawCircle(Color.Blue,4.dp.toPx(),corners[it])}
 }
 Row{
 TextButton(onClick={image=Bitmap.createBitmap(image,0,0,image.width,image.height,Matrix().apply{postRotate(90f)},true)}){Text("旋转")}
 TextButton(onClick=onCancel){Text("取消")}
 Button(onClick={
 val src=points.map{Offset(it.x*image.width,it.y*image.height)}
 val valid=src.indices.all{val a=src[(it+1)%4]-src[it];val b=src[(it+2)%4]-src[(it+1)%4];a.x*b.y-a.y*b.x>0f}
 val w=max((src[0]-src[1]).getDistance(),(src[2]-src[3]).getDistance()).roundToInt().coerceAtMost(2200)
 val h=max((src[1]-src[2]).getDistance(),(src[3]-src[0]).getDistance()).roundToInt().coerceAtMost(2200)
 val mat=Matrix()
 if(valid&&w>=16&&h>=16&&mat.setPolyToPoly(src.flatMap{listOf(it.x,it.y)}.toFloatArray(),0,floatArrayOf(0f,0f,w.toFloat(),0f,w.toFloat(),h.toFloat(),0f,h.toFloat()),0,4)){
 val target=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
 android.graphics.Canvas(target).drawBitmap(image,mat,android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
 onAccept(target)
 }else error="请将四角按顺序放在题目四周"
 }){Text("识别选区")}
 }
 if(error.isNotBlank())Text(error)
}
