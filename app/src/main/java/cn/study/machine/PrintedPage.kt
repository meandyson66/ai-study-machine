package cn.study.machine

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.*

/** Trim uniform light margins on scans. Keep the entire photo for non-white backgrounds. */
object PrintedPage {
 private val executor=java.util.concurrent.Executors.newSingleThreadExecutor()
 @JvmStatic fun read(reader:com.google.mlkit.vision.text.TextRecognizer,source:Bitmap):com.google.android.gms.tasks.Task<List<String>>{
 fun recognize(image:Bitmap)=reader.process(com.google.mlkit.vision.common.InputImage.fromBitmap(image,0))
 return recognize(source).onSuccessTask(executor){first->
 if(first.text.isNotBlank())com.google.android.gms.tasks.Tasks.forResult(first)
 else{
 val normalized=normalize(source)
 if(normalized===source)com.google.android.gms.tasks.Tasks.forResult(first) else
 recognize(normalized).addOnCompleteListener(executor){normalized.recycle()}
 }
 }.onSuccessTask(executor){result->
 val converter=android.icu.text.Transliterator.getInstance("Traditional-Simplified")
 com.google.android.gms.tasks.Tasks.forResult(result.textBlocks.map{converter.transliterate(it.text).trim()}.filter{it.isNotEmpty()})
 }
 }
 @JvmStatic fun normalize(source:Bitmap):Bitmap {
 val w=source.width;val h=source.height
 if(w<20||h<20)return source
 val corners=listOf(source.getPixel(0,0),source.getPixel(w-1,0),source.getPixel(0,h-1),source.getPixel(w-1,h-1))
 if(corners.any{minOf(Color.red(it),Color.green(it),Color.blue(it))<230})return source
 val row=IntArray(w);var left=w;var top=h;var right=-1;var bottom=-1
 for(y in 0 until h step 2){
 source.getPixels(row,0,w,0,y,w,1)
 for(x in 0 until w step 2){
 val c=row[x];if((Color.red(c)*3+Color.green(c)*6+Color.blue(c))/10<155){
 left=min(left,x);right=max(right,x);top=min(top,y);bottom=max(bottom,y)
 }
 }}
 if(right-left<8||bottom-top<6)return source
 val margin=max(10,(bottom-top)/12)
 left=max(0,left-margin);top=max(0,top-margin);right=min(w,right+margin+2);bottom=min(h,bottom+margin+2)
 val cropped=Bitmap.createBitmap(source,left,top,right-left,bottom-top)
 return if(cropped.height<90 && cropped.width<1200)Bitmap.createScaledBitmap(cropped,cropped.width*2,cropped.height*2,true) else cropped
 }
}
