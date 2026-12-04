package cn.study.machine

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

private data class Word(val en:String,val cn:String,val example:String,val translation:String,val grammar:String)
private val cards=listOf(
 Word("observe","观察","We observe the sky every evening.","我们每天傍晚观察天空。","every evening 表示重复发生的动作，主语 we 搭配动词原形。"),
 Word("compare","比较","Compare the two answers.","比较这两个答案。","祈使句以动词原形开头，主语 you 常省略。"),
 Word("explain","解释","Can you explain your idea?","你能解释你的想法吗？","情态动词 can 后接动词原形。"),
 Word("borrow","借入","Lina borrowed a book yesterday.","莉娜昨天借了一本书。","yesterday 提示动作已发生，borrow 用过去式。"),
 Word("quiet","安静的","The room is quiet.","房间很安静。","系动词 is 后用形容词描述主语。"),
 Word("return","归还","Please return the book on Friday.","请在星期五归还这本书。","具体到星期几时通常用介词 on。")
)
@Composable fun EnglishStudy(db:Records,speak:(String)->Unit,ask:(String)->Unit){
 val prefs=LocalContext.current.getSharedPreferences("english",0)
 var fav by remember{mutableStateOf(prefs.getStringSet("words",emptySet()).orEmpty().toSet())}
 var i by rememberSaveable{mutableIntStateOf(0)}
 var only by rememberSaveable{mutableStateOf(false)}
 var section by rememberSaveable{mutableStateOf("单词")}
 var input by rememberSaveable{mutableStateOf("")}
 var result by rememberSaveable{mutableStateOf("")}
 Row{listOf("单词","互译","阅读","写作").forEach{s->TextButton(onClick={section=s;input="";result=""}){Text(s)}}}
 when(section){
 "单词"->{
 val pool=if(only)cards.filter{it.en in fav}else cards
 TextButton(onClick={only=!only;i=0}){Text(if(only)"显示全部单词" else "我的收藏（${fav.size}）")}
 if(pool.isEmpty())Text("还没有收藏单词。") else {
 val w=pool[i%pool.size]
 Text(w.en,style=MaterialTheme.typography.displaySmall);Text(w.cn);Text(w.example);Text(w.translation);Text(w.grammar)
 Row{TextButton(onClick={speak(w.en+". "+w.example)}){Text("朗读")};TextButton(onClick={fav=if(w.en in fav)fav-w.en else fav+w.en;prefs.edit().putStringSet("words",fav).apply()}){Text(if(w.en in fav)"取消收藏" else "收藏")};TextButton(onClick={i=(i+1)%pool.size}){Text("下一个")}}
 }}
 "互译"->{OutlinedTextField(input,{input=it;result=""},label={Text("输入中文或英文词句")})
 Button(enabled=input.isNotBlank(),onClick={
 val q=input.trim().trimEnd('.','。','?','？')
 result=cards.firstNotNullOfOrNull{w->when{
 q.equals(w.en,true)->w.cn;q==w.cn->w.en;q.equals(w.example.trimEnd('.','?'),true)->w.translation;q==w.translation.trimEnd('。','？')->w.example;else->null
 }}?:"离线词句库没有收录，可请模型翻译。"
 }){Text("离线查译")};Text(result)
 if(input.isNotBlank())TextButton(onClick={ask("请在中文与英语之间翻译，并解释用词："+input)}){Text("带入 AI老师 翻译")}
 }
 "阅读"->{
 val passage="On Tuesday, Lina borrowed a book about the sky. She read it with her brother that evening. They decided to observe the moon on Friday."
 Text(passage);TextButton(onClick={speak(passage)}){Text("朗读短文")}
 Text("When did Lina and her brother read the book?")
 listOf("On Tuesday evening.","On Friday evening.","On Monday morning.").forEachIndexed{n,c->OutlinedButton(enabled=result.isEmpty(),onClick={val correct=n==0;result=if(correct)"正确。that evening 指前句提到的星期二晚上。" else "再读第一、二句。that evening 指星期二晚上，星期五是观察月亮的计划。";db.add("When did Lina and her brother read the book?","On Tuesday evening.","英语 · 时间指代",if(correct)1 else 0)}){Text(c)}}
 Text(result)
 }
 else->{OutlinedTextField(input,{input=it.take(1500)},label={Text("粘贴自己的英语作文")},modifier=Modifier.fillMaxWidth())
 Button(enabled=input.isNotBlank(),onClick={ask("请逐句点评以下英语作文。保留学生原意，解释语法并给一项改进练习。\n"+input)}){Text("请老师点评")}}
 }
 TextButton(onClick={ask("请做我的英语口语搭档。每轮只问一个适合我年级的问题，根据我的文字或语音转写给出措辞建议。")}){Text("开始口语对话")}
}
