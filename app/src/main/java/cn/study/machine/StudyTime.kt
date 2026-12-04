package cn.study.machine

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.*

@Composable fun TrackStudy(db:Records,active:Boolean){
 val owner=LocalLifecycleOwner.current
 var started by remember{mutableLongStateOf(-1L)}
 fun flush(){
 if(started<0)return
 val now=SystemClock.elapsedRealtime();val duration=(now-started).coerceAtLeast(0);started=now
 val end=ZonedDateTime.now();val today=end.toLocalDate()
 val sinceMidnight=Duration.between(today.atStartOfDay(end.zone),end).toMillis()
 val current=minOf(duration,sinceMidnight)
 db.addTime(today.toString(),current);db.addTime(today.minusDays(1).toString(),duration-current)
 }
 DisposableEffect(active,owner){
 val observer=LifecycleEventObserver{_,event->
 if(event==Lifecycle.Event.ON_RESUME&&active)started=SystemClock.elapsedRealtime()
 if(event==Lifecycle.Event.ON_PAUSE){flush();started=-1}
 }
 if(active&&owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))started=SystemClock.elapsedRealtime()
 owner.lifecycle.addObserver(observer)
 onDispose{owner.lifecycle.removeObserver(observer);flush();started=-1}
 }
 LaunchedEffect(active){if(active)while(true){delay(30000);flush()}}
}
object StudyWindow {
 @JvmStatic fun isOpen(start:Int,end:Int,now:Int):Boolean=when{
 start==end->true
 start<end->now>=start&&now<end
 else->now>=start||now<end
 }
 fun minute(text:String):Int{require(text.matches(Regex("(?:[01][0-9]|2[0-3]):[0-5][0-9]"))){"请使用 24 小时制 HH:mm"};return text.take(2).toInt()*60+text.takeLast(2).toInt()}
 fun label(minute:Int)="%02d:%02d".format(minute/60,minute%60)
}
