package cn.study.machine

import org.json.JSONArray
import org.json.JSONObject

data class LessonAnswer(val data:JSONObject){
 val subject:String get()=data.optString("学科").ifBlank{"待分类"}
 private fun value(key:String):String {
 val v=data.opt(key)
 return when(v){is JSONArray->(0 until v.length()).joinToString("\n"){i->"${i+1}. "+v.getString(i)};is String->v;else->""}
 }
 fun display():String=fields.mapNotNull{k->value(k).takeIf{it.isNotBlank()}?.let{k+"\n"+it}}.joinToString("\n\n")
 companion object {
 val fields=listOf("学科","年级","题型","知识点","难度","解题思路","分步骤讲解","最终答案","易错点","验证结果","不确定性说明","类似练习题")
 val instruction="输出单个 JSON 对象，各字段使用中文字符串，分步骤讲解可为字符串数组。字段为"+fields.joinToString("、")+"。启发式首轮把最终答案与后续步骤留空，只给一个提示。没有经过独立验证时在验证结果中写明。"
 fun parse(raw:String,question:String,source:String):LessonAnswer?=runCatching{
 val body=raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
 val obj=JSONObject(body)
 require(fields.all{obj.has(it)&& (obj.get(it) is String || it=="分步骤讲解"&&obj.get(it) is JSONArray)})
 require(obj.getString("解题思路").isNotBlank())
 val clean=JSONObject().put("原始题目",question).put("识别结果",source)
 fields.forEach{key->val v=obj.get(key);if(v is JSONArray)require((0 until v.length()).all{v.get(it) is String});clean.put(key,v)}
 LessonAnswer(clean)
 }.getOrNull()
 }
}
