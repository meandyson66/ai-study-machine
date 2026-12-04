package cn.study.machine

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import kotlin.random.Random

@Composable fun Workbook(db:Records, worksheet:Boolean, initial:String, speak:(String)->Unit) {
 var input by rememberSaveable(initial) { mutableStateOf(initial) }
 var task by rememberSaveable { mutableStateOf("") }
 var result by rememberSaveable { mutableStateOf("") }
 var committed by rememberSaveable { mutableStateOf(false) }
 fun next() {
     val a=Random.nextInt(2,20); val b=Random.nextInt(2,20); val c=Random.nextInt(2,10)
     task=if(Random.nextBoolean()) "($a + $b) × $c" else "$a/$c + $b/$c"
     input="";result="";committed=false
 }
 if (!worksheet) {
     LaunchedEffect(Unit) { if(task.isEmpty()) next() }
     Text(task,style=MaterialTheme.typography.headlineSmall)
     Text("先算一遍，再核对答案。分数可写成 a/b。")
 } else Text("每行输入一道“算式 = 学生答案”。识别文字可手动修改。")
 OutlinedTextField(input,{input=it;result="";committed=false},label={ Text(if(worksheet)"作业内容" else "我的答案") },modifier=Modifier.fillMaxWidth())
 Button(enabled=input.isNotBlank()&&!committed,onClick={
 val rows=if(worksheet) input.lines().filter { it.isNotBlank() } else listOf("$task=$input")
 result=rows.take(100).mapIndexed { i,row ->
   val pair=row.split('=','＝')
   if(pair.size!=2) { db.add(row,"无法确认","待核对"); return@mapIndexed "第 ${i+1} 题 · 无法确认，请检查等号和答案" }
   try {
    val lesson=MathTutor.solve(pair[0])
    val actual=MathTutor.solve(pair[1])
    val correct=lesson.answer()==actual.answer()
    db.add(pair[0],lesson.answer(),lesson.topic(),if(correct)1 else 0)
    "第 ${i+1} 题 · "+(if(correct)"正确" else "需订正，正确答案为 "+lesson.answer())+"\n"+lesson.steps().joinToString("\n")
   } catch(e:IllegalArgumentException) { db.add(row,"无法确认","待核对"); "第 ${i+1} 题 · 无法确认，"+e.message }
 }.joinToString("\n\n")
 if(rows.size>100) result+="\n已处理前 100 题，请将余下题目分批录入。"
 committed=true
 }) {Text("核对并保存")}
 if(result.isNotBlank()) {Text(result);OutlinedButton(onClick={speak(result)}){Text("朗读解析")}}
 if(!worksheet) OutlinedButton(onClick={ next() }){Text("下一题")}
}
@Composable fun RecordPage(db:Records, page:String, retry:(String)->Unit) {
 var revision by remember { mutableIntStateOf(0) }
 val rows=remember(page,revision){db.list(page=="错题本")}
 var onlyDue by remember{mutableStateOf(false)}
 var topicFilter by remember{mutableStateOf("")}
 var reviewEntry by remember{mutableStateOf<Entry?>(null)}
 val today=java.time.LocalDate.now()
 var confirm by remember { mutableStateOf(false) }
 if(page=="学习历史") Backup(db){revision++}
 if(page=="学习报告"){
    Text("今日前台学习 "+(db.time(today.toString())/60000)+" 分钟")
    val graded=rows.filter { it.mark>=0 }
    Text("已记录 ${rows.size} 次学习，已批改 ${graded.size} 题。")
    Text(if(graded.isEmpty())"完成批改后可查看正确率。" else "正确率 ${graded.count { it.mark==1 }*100/graded.size}%")
    graded.groupBy{it.topic}.forEach{(topic,items)-> Text("$topic · 答对 ${items.count{it.mark==1}} / ${items.size}") }
 } else {
    if(page=="错题本"){
      Text("今日待复习 ${rows.count{!it.mastered&&it.due<=today.toEpochDay()}} 题")
      TextButton(onClick={onlyDue=!onlyDue}){Text(if(onlyDue)"显示全部" else "只看今日待复习")}
      OutlinedTextField(topicFilter,{topicFilter=it},label={Text("按学科或知识点筛选")})
    }
    if(rows.isEmpty()) Text(if(page=="错题本") "核对时答错的题和手动收藏的题会出现在这里。" else "完成第一道题后，这里会显示学习记录。")
    rows.filter{it.topic.contains(topicFilter)&&(!onlyDue||(!it.mastered&&it.due<=today.toEpochDay()))}.take(200).forEach { e-> Card(Modifier.fillMaxWidth()){ Column(Modifier.padding(androidx.compose.ui.unit.Dp(12f))){
      Text(e.question,style=MaterialTheme.typography.titleMedium);Text(e.topic+" · "+if(e.mastered)"已掌握" else "复习中")
      if(page=="错题本"&&!e.mastered){
      Text(if(e.due<=today.toEpochDay())"今日可复习" else "下次复习 "+java.time.LocalDate.ofEpochDay(e.due))
      Row{listOf(1L,3L,7L).forEach{days->TextButton(onClick={db.review(e.id,today.plusDays(days).toEpochDay());revision++}){Text("${days}天后")}}}
      }
      Row {TextButton(onClick={reviewEntry=e}){Text("重练")};TextButton(onClick={db.master(e.id);revision++}){Text(if(e.mastered)"继续复习" else "标记掌握")};if(!e.saved)TextButton(onClick={db.save(e.id);revision++}){Text("收藏")} }
    } } }
 }
 if(page=="学习历史" && rows.isNotEmpty()) OutlinedButton(onClick={confirm=true}){Text("清空学习数据")}
 reviewEntry?.let{e->
 var attempt by remember(e.id){mutableStateOf("")};var shown by remember(e.id){mutableStateOf(false)}
 AlertDialog(onDismissRequest={reviewEntry=null},title={Text("错题重练")},text={Column{
 Text(e.question);OutlinedTextField(attempt,{attempt=it},label={Text("写下你的答案")})
 if(shown){Text("记录中的参考答案");FormattedAnswer(LessonAnswer.parse(e.answer,e.question,"")?.display()?:e.answer);Text("请对照自己的思路选择复习时间。")}
 }},confirmButton={if(!shown)TextButton(onClick={shown=true}){Text("对照答案")}else TextButton(onClick={db.review(e.id,today.plusDays(3).toEpochDay());reviewEntry=null;revision++}){Text("三天后再练")}},dismissButton={TextButton(onClick={reviewEntry=null}){Text("返回")}})
 }
 if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("清空本机学习数据？")},text={Text("学习历史、错题和统计都将删除。")},confirmButton={TextButton(onClick={db.clear();revision++;confirm=false}){Text("确认清空")}},dismissButton={TextButton(onClick={confirm=false}){Text("保留")}})
}
