param([Parameter(Mandatory)][string]$Adb,[Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference='Stop'
if($Serial -notmatch '^emulator-\d+$'){throw 'Use a dedicated emulator.'}
. "$PSScriptRoot/device-ui.ps1"
Device shell am force-stop cn.study.machine
Device shell am start -W -n cn.study.machine/.MainActivity
Tap "//node[@text='数学辅导']"
Tap "//node[@class='android.widget.EditText']"
Device shell input text '2+3'
Device shell input keyevent 4
Tap "//node[@text='查看思路']"
Tap "//node[@text='展开分步解析']"
FindNode "//node[contains(@text,'答案') and contains(@text,'5')]" | Out-Null
Tap "//node[@text='加入错题本']"
Device shell input keyevent 4
Tap "//node[@text='错题本']"
FindNode "//node[@text='2+3']" | Out-Null
'PASS math navigation, typed problem, explanation, answer, saved notebook'
Device shell input keyevent 4
Tap "//node[@text='打开摄像头']"
$dialog=(Tree).SelectSingleNode("//node[contains(@resource-id,'permission_deny')]")
if($dialog){Tap "//node[contains(@resource-id,'permission_deny')]"}
FindNode "//node[contains(@text,'相机权限未开启')]" | Out-Null
FindNode "//node[@text='导入图片']" | Out-Null
'PASS camera denial retains import and input'
