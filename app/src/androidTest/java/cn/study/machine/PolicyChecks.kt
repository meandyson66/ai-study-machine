package cn.study.machine
import android.content.*
import android.os.Bundle
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import okio.Buffer

object PolicyChecks {
 @JvmStatic fun run(ctx:Context,out:Bundle)=runBlocking{
 val isolated=object:ContextWrapper(ctx){override fun getSharedPreferences(name:String?,mode:Int):SharedPreferences=ctx.getSharedPreferences("test-only-"+name,mode)}
 val prefs=isolated.prefs();val url="https://openrouter.ai/api/v1/chat/completions"
 var limit="0.25";val paths=mutableListOf<String>();var lastBody=""
 val fixture=OkHttpClient.Builder().addInterceptor{chain->
 val req=chain.request();paths+=req.url.encodedPath
 require(req.header("Authorization")=="Bearer transport-fixture")
 val meta=req.url.encodedPath.endsWith("/key")
 val body=if(meta)"""{"data":{"limit":$limit,"limit_remaining":0.1,"limit_reset":null,"is_management_key":false,"include_byok_in_limit":true}}""" else{
 val buf=Buffer();req.body!!.writeTo(buf);lastBody=buf.readUtf8()
 "data: {\"choices\":[{\"delta\":{\"content\":\"甲\"}}]}\n\ndata: {\"choices\":[{\"delta\":{\"content\":\"乙\"}}]}\n\ndata: [DONE]\n\n"
 }
 val type=if(meta)"application/json" else "text/event-stream"
 Response.Builder().request(req).protocol(Protocol.HTTP_1_1).code(200).message("test fixture").header("Content-Type",type).body(body.toResponseBody(type.toMediaType())).build()
 }.build()
 fun configure(route:String,mode:String,model:String){prefs.edit().clear().putBoolean("self",true).putString("url",url).putString("route",route).putString("mode",mode).putString("name",model).putString("budget","0.5").putString("token",encrypt("transport-fixture")).commit();paths.clear()}
 val messages=listOf("user" to "合成传输测试")
 try{
 configure("paid","offline","test/model");check(runCatching{RemoteProvider(isolated,"paid",fixture).answer(messages){}}.isFailure&&paths.isEmpty())
 configure("free","saving","test/model:free")
 val deltas=StringBuilder();check(RemoteProvider(isolated,"free",fixture).answer(messages){deltas.append(it)}=="甲乙"&&deltas.toString()=="甲乙")
 val options=JSONObject(lastBody).getJSONObject("provider");check(!options.getBoolean("allow_fallbacks")&&options.getJSONObject("max_price").getDouble("prompt")==0.0)
 configure("paid","precision","test/model");limit="5"
 check(runCatching{RemoteProvider(isolated,"paid",fixture).answer(messages){}}.isFailure&&paths==listOf("/api/v1/key"))
 limit="0.25";paths.clear();check(RemoteProvider(isolated,"paid",fixture).answer(messages){}=="甲乙"&&paths==listOf("/api/v1/key","/api/v1/chat/completions"))
 check(StudyWindow.isOpen(1320,360,30)&&!StudyWindow.isOpen(1320,360,360)&&StudyWindow.isOpen(480,600,480)&&!StudyWindow.isOpen(480,600,600))
 out.putString("transportFixture","offline blocked, free stream, over-budget blocked before prompt, authorized request order passed")
 out.putString("schedule","midnight and endpoint cases passed")
 }finally{prefs.edit().clear().commit();fixture.dispatcher.executorService.shutdown()}
 }
}
