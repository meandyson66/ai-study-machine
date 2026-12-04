package cn.study.machine

import android.app.Activity
import android.app.role.RoleManager
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.telecom.TelecomManager
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class StudyAdmin:DeviceAdminReceiver()
private fun Context.family()=getSharedPreferences("family",Context.MODE_PRIVATE)
private fun pinHash(pin:String,salt:ByteArray)=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(),salt,150000,256)).encoded
private fun enc(b:ByteArray)=Base64.encodeToString(b,Base64.NO_WRAP)
@Composable fun FamilyControls(home:Boolean=false, configurationGate:Boolean=false, content:@Composable ()->Unit={}) {
 val activity=LocalContext.current as Activity
 val p=activity.family()
 val pm=activity.packageManager
 val launcher=ComponentName(activity,HomeActivity::class.java)
 val admin=ComponentName(activity,StudyAdmin::class.java)
 val policy=activity.getSystemService(DevicePolicyManager::class.java)
 var unlocked by remember { mutableStateOf(false) }
 var pin by remember { mutableStateOf("") }
 var confirm by remember { mutableStateOf("") }
 var status by remember { mutableStateOf("") }
 var hasPin by remember{mutableStateOf(p.contains("pin"))}
 var plan by remember {mutableStateOf(p.getString("plan","").orEmpty())}
 var apps by remember{mutableStateOf(p.getStringSet("apps",emptySet()).orEmpty().toSet())}
 var select by remember{mutableStateOf(false)}
 var strictConfirm by remember{mutableStateOf(false)}
 var start by remember{mutableIntStateOf(p.getInt("windowStart",0))}
 var end by remember{mutableIntStateOf(p.getInt("windowEnd",0))}
 var startText by remember{mutableStateOf(StudyWindow.label(start))}
 var endText by remember{mutableStateOf(StudyWindow.label(end))}
 var minute by remember{mutableIntStateOf(java.time.LocalTime.now().toSecondOfDay()/60)}
 LaunchedEffect(home){if(home)while(true){minute=java.time.LocalTime.now().toSecondOfDay()/60;kotlinx.coroutines.delay(1000)}}
 val open=StudyWindow.isOpen(start,end,minute)||unlocked
 val lockManager=activity.getSystemService(android.app.ActivityManager::class.java)
 if(home){
   Text(plan.ifBlank{"今天想学习什么？"},style=MaterialTheme.typography.titleLarge)
   if(!open)Text("当前为休息时间。学习入口开放时段 "+StudyWindow.label(start)+" 至 "+StudyWindow.label(end))
   Button(enabled=open,onClick={activity.startActivity(Intent(activity,MainActivity::class.java))}){Text("进入学习台")}
   apps.sorted().forEach{id->pm.getLaunchIntentForPackage(id)?.let{intent->val label=try{pm.getApplicationLabel(pm.getApplicationInfo(id,0)).toString()}catch(e:Exception){id}
   OutlinedButton(enabled=open,onClick={try{activity.startActivity(intent)}catch(e:Exception){status="应用暂时无法打开"}}){Text(label)} }}
   TextButton(onClick={try{activity.startActivity(Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:")))}catch(e:Exception){status="设备无紧急拨号入口"}}){Text("紧急呼叫")}
 }
 if(!unlocked){
 Text(if(hasPin)"家长验证" else "设置家长 PIN",style=MaterialTheme.typography.titleMedium)
 OutlinedTextField(pin,{pin=it.filter(Char::isDigit).take(12)},label={Text("6 至 12 位数字")},visualTransformation=PasswordVisualTransformation())
 if(!hasPin)OutlinedTextField(confirm,{confirm=it},label={Text("再输入一次")},visualTransformation=PasswordVisualTransformation())
 Button(onClick={
 if(!hasPin){
 if(pin.length>=6&&pin==confirm){val salt=ByteArray(16).also{SecureRandom().nextBytes(it)};p.edit().putString("salt",enc(salt)).putString("pin",enc(pinHash(pin,salt))).apply();hasPin=true;unlocked=true;pin="";confirm=""}
 else status="两次 PIN 须一致，长度至少 6 位"
 }else if(System.currentTimeMillis()<p.getLong("wait",0))status="尝试过于频繁，请稍后再试"
 else if(MessageDigest.isEqual(Base64.decode(p.getString("pin",""),Base64.NO_WRAP),pinHash(pin,Base64.decode(p.getString("salt",""),Base64.NO_WRAP)))){
 unlocked=true;pin="";status="";p.edit().remove("tries").remove("wait").apply()
 }else{val n=p.getInt("tries",0)+1;p.edit().putInt("tries",n).putLong("wait",if(n%5==0)System.currentTimeMillis()+60000 else 0).apply();status="PIN 不正确"}
 }){Text(if(hasPin)"家长解锁" else "保存 PIN")}
 }else{
 if(configurationGate) content() else {
 OutlinedTextField(plan,{plan=it},label={Text("桌面学习计划")})
 Text("学习桌面入口开放时段，可跨午夜，起止相同表示全天。")
 OutlinedTextField(startText,{startText=it},label={Text("开始 HH:mm")})
 OutlinedTextField(endText,{endText=it},label={Text("结束 HH:mm")})
 TextButton(onClick={try{val a=StudyWindow.minute(startText);val b=StudyWindow.minute(endText);p.edit().putInt("windowStart",a).putInt("windowEnd",b).apply();start=a;end=b;status="已保存学习时段"}catch(e:Exception){status="请填写有效的 24 小时时间"}}){Text("保存学习时段")}
 Button(onClick={p.edit().putString("plan",plan).apply();status="已保存计划"}){Text("保存计划")}
 TextButton(onClick={select=!select}){Text("选择桌面快捷应用")}
 if(select){
 val list=remember{pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).distinctBy{it.activityInfo.packageName}.filter{it.activityInfo.packageName!=activity.packageName}.sortedBy{it.loadLabel(pm).toString()}}
 list.forEach{a->val id=a.activityInfo.packageName;Row{Checkbox(id in apps,{on->apps=if(on)apps+id else apps-id;p.edit().putStringSet("apps",apps).apply()});Text(a.loadLabel(pm).toString())}}
 }
 if(!home)OutlinedButton(onClick={
 pm.setComponentEnabledSetting(launcher,PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP)
 val roles=activity.getSystemService(RoleManager::class.java)
 try{activity.startActivity(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))}catch(e:Exception){activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}
 }){Text("选择默认学习桌面")}
 if(home){
 val locked=lockManager.lockTaskModeState==android.app.ActivityManager.LOCK_TASK_MODE_LOCKED
 if(locked) Button(onClick={try{activity.stopLockTask();policy.setLockTaskPackages(admin,emptyArray());status="已退出严格模式"}catch(e:Exception){status="退出失败，请联系设备管理员"}}){Text("家长退出严格模式")}
 else {
 OutlinedButton(onClick={activity.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))}){Text("恢复系统桌面")}
 if(policy.isDeviceOwnerApp(activity.packageName))OutlinedButton(onClick={strictConfirm=true}){Text("开启严格学习模式")}
 }
 }
 TextButton(onClick={unlocked=false;status=""}){Text("结束家长管理")}
 }
 }
 if(strictConfirm)AlertDialog(onDismissRequest={strictConfirm=false},title={Text("启用受管设备锁定？")},text={Text("设备将限于学习机、选定应用和紧急拨号。请牢记家长 PIN。")},confirmButton={TextButton(onClick={
 strictConfirm=false
 try{
 val emergency=Intent(Intent.ACTION_DIAL,android.net.Uri.parse("tel:")).resolveActivity(pm)
 require(emergency!=null){"缺少紧急拨号应用"}
 policy.setLockTaskPackages(admin,(apps+activity.packageName+emergency.packageName).toTypedArray())
 policy.setLockTaskFeatures(admin,DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or DevicePolicyManager.LOCK_TASK_FEATURE_HOME)
 require(policy.isLockTaskPermitted(activity.packageName))
 activity.startLockTask();unlocked=false;status="严格模式已启用"
 }catch(e:Exception){status="无法启用严格模式，请检查设备授权和紧急拨号能力"}
 }){Text("确认锁定")}},dismissButton={TextButton(onClick={strictConfirm=false}){Text("取消")}})
 if(status.isNotBlank())Text(status)
}
class HomeActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent{MaterialTheme{Surface(Modifier.fillMaxSize()){Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("学习桌面",style=MaterialTheme.typography.headlineLarge);FamilyControls(true)}}}}}
}
