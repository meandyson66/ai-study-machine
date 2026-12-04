package cn.study.machine
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import kotlinx.coroutines.*
object RealModelCheck {
 @JvmStatic fun cancel(ctx:Context,result:Bundle)=runBlocking {
 val started=CompletableDeferred<Unit>()
 val job=launch(Dispatchers.Default){LocalProvider(ctx).answer(listOf("user" to "请从一开始依次写出一百个数字。")){if(it.isNotBlank())started.complete(Unit)}}
 withTimeout(180000){started.await()}
 val at=SystemClock.elapsedRealtime()
 job.cancelAndJoin()
 check(modelLock.tryLock());modelLock.unlock()
 result.putLong("cancelAndReleaseMs",SystemClock.elapsedRealtime()-at)
 }
 @JvmStatic fun run(ctx:Context,result:Bundle)=runBlocking {
 val start=SystemClock.elapsedRealtime()
 var first=0L
 val output=withTimeout(180000){LocalProvider(ctx).answer(listOf("user" to "请只回答一个数字：二加三等于几？")){if(first==0L&&it.isNotBlank())first=SystemClock.elapsedRealtime()}}
 require(output.isNotBlank())
 result.putString("realOutput",output.take(300));result.putLong("firstChunkMs",first-start);result.putLong("elapsedMs",SystemClock.elapsedRealtime()-start)
 }
}
