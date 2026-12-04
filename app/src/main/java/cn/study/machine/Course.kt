package cn.study.machine

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

private data class UnitLesson(val subject:String,val year:Int,val title:String,val teaching:String,val question:String,val choices:List<String>,val correct:Int,val why:String)
private val curriculum=listOf(
 UnitLesson("数学",1,"比较数量","把两组物品一个对一个地配对。有剩余的一组数量更多。","5 支铅笔配给 4 个孩子，每人一支，结果怎样？",listOf("剩 1 支","少 1 支","正好分完"),0,"5 减 4 等于 1。"),
 UnitLesson("语文",2,"找到动作词","动作词写出人或事物做了什么。阅读句子时，可以先问“谁在做什么”。","“小鸟飞过树林”中，哪个词写出了动作？",listOf("小鸟","飞过","树林"),1,"飞过写出了小鸟移动的动作。"),
 UnitLesson("英语",3,"介绍物品","单数名词前可以用 a 或 an。判断时先听下一个音，元音音素前通常用 an。","I have ___ apple.",listOf("a","an","two"),1,"apple 以元音音素开头，单数形式前用 an。"),
 UnitLesson("小学科学",4,"观察与推断","观察记录感官直接获得的信息。根据观察给出原因，是推断。","哪一项是直接观察？",listOf("地上有水珠","一定刚下过雨","水一定来自屋顶"),0,"水珠是看到的现象，另外两项都在推断来源。"),
 UnitLesson("道德与法治",5,"尊重隐私","分享班级活动前，先检查照片和文字是否含有能识别他人的信息。","发布同学的合影前，合适的做法是什么？",listOf("直接公开","先征得同意","公开家庭地址"),1,"征得同意并检查信息范围，能尊重他人的选择。"),
 UnitLesson("数学",6,"异分母分数加法","将分母化成相同的数，再把分子相加。例如 1/3 等于 2/6。","1/3 + 1/6 等于多少？",listOf("2/9","1/2","1/9"),1,"2/6 + 1/6 = 3/6 = 1/2。"),
 UnitLesson("地理",7,"河流与地势","河水受重力影响，大体从高处流向低处。水流方向能帮助判断沿河地势。","一段河流由西向东流，沿河地势总体如何？",listOf("西低东高","西高东低","两端必然等高"),1,"对这一河段而言，上游高于下游。"),
 UnitLesson("物理",8,"平均速度","平均速度等于总路程除以总时间。计算前要统一单位。","走完 120 米用了 60 秒，平均速度是多少？",listOf("2 米/秒","60 米/秒","0.5 米/秒"),0,"120 ÷ 60 = 2 米/秒。"),
 UnitLesson("化学",9,"分子中的原子","元素符号右下角的小数字表示一个分子中这种原子的个数。没有下标时按 1 个计。","一个水分子 H₂O 中共有多少个原子？",listOf("1","2","3"),2,"2 个氢原子加 1 个氧原子，共 3 个。"),
 UnitLesson("历史",10,"读懂史料","分析史料要辨别作者、时间与写作目的。来自不同来源的材料可以相互印证。","研究一件历史事件时，哪种做法更可靠？",listOf("只看标题","核对不同来源的材料","只引用最有趣的传闻"),1,"比较独立来源能发现一致点与分歧，还应考察每个来源本身的可靠程度。"),
 UnitLesson("生物",11,"控制变量","对照实验要明确自变量、因变量，以及需要保持一致的条件。","研究光照对植物生长的影响，应优先改变哪项？",listOf("土壤和水量","植物品种","光照条件"),2,"光照是自变量，其余可能影响结果的条件应尽量一致。"),
 UnitLesson("政治",12,"证据与结论","讨论公共议题时，应区分事实判断与价值判断，并检验证据能支持多强的结论。","哪一项最适合作为可核查的事实陈述？",listOf("这项活动最有意义","活动签到表有 30 个签名","大家一定都满意"),1,"签名数量可以通过签到表核查。")
)
@Composable fun Courses(db:Records){
 var idx by rememberSaveable{mutableIntStateOf(0)}
 var yearList by remember{mutableStateOf(false)}
 var response by rememberSaveable(idx){mutableIntStateOf(-1)}
 val lesson=curriculum[idx]
 fun label(year:Int)=when(year){in 1..6->"小学 ${year} 年级";in 7..9->"初中 ${year-6} 年级";else->"高中 ${year-9} 年级"}
 Text("原创微课 · 自编内容")
 OutlinedButton(onClick={yearList=!yearList}){Text(label(lesson.year)+" · "+lesson.subject+" ▾")}
 if(yearList)curriculum.forEachIndexed{i,l->TextButton(onClick={idx=i;response=-1;yearList=false}){Text(label(l.year)+" · "+l.title)}}
 Text(lesson.title,style=MaterialTheme.typography.headlineSmall);Text(lesson.teaching)
 Text("随堂练习",style=MaterialTheme.typography.titleMedium);Text(lesson.question)
 lesson.choices.forEachIndexed{i,c->OutlinedButton(enabled=response<0,onClick={
 response=i;db.add(lesson.question,lesson.choices[lesson.correct],lesson.subject+" · "+lesson.title,if(i==lesson.correct)1 else 0)
 },modifier=Modifier.fillMaxWidth()){Text(c)}}
 if(response>=0){Text((if(response==lesson.correct)"答对了。" else "再想一想。")+lesson.why);TextButton(onClick={response=-1}){Text("再练一次")}}
}
