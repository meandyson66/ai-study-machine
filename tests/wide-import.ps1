param([Parameter(Mandatory)][string]$Adb,[Parameter(Mandatory)][string]$Serial,[switch]$Perspective)
$ErrorActionPreference='Stop'
if($Serial -notmatch '^emulator-\d+$'){throw 'Use a dedicated emulator.'}
. "$PSScriptRoot/device-ui.ps1"
try{
 Device shell wm size 1600x900
 Device shell wm density 200
 Device shell am force-stop cn.study.machine
 Device shell am start -W -n cn.study.machine/.MainActivity
 FindNode "//node[@text='学习台']" | Out-Null
 Tap "//node[@text='数学辅导']"
 FindNode "//node[@text='查看思路']" | Out-Null
 'PASS landscape wide layout and navigation'
}finally{
 Device shell wm size reset
 Device shell wm density reset
}
Device shell am force-stop cn.study.machine
Device shell am start -W -n cn.study.machine/.MainActivity
$sample=Resolve-Path -LiteralPath "$PSScriptRoot/../app/src/androidTest/assets/ocr/01-2(x+3)=14.png"
if($Perspective){$sample=Resolve-Path -LiteralPath "$PSScriptRoot/fixtures/perspective-equation.png"}
Device push $sample.Path /sdcard/Download/study-import.png
Device shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/study-import.png
Tap "//node[@text='打开摄像头']"
$dialog=(Tree).SelectSingleNode("//node[contains(@resource-id,'permission_deny')]")
if($dialog){Tap "//node[contains(@resource-id,'permission_deny')]"}
Tap "//node[@text='导入图片']"
if(!(Tree).SelectSingleNode("//node[contains(@text,'study-import') or contains(@content-desc,'study-import')]")){
 Tap "//node[@content-desc='Show roots']"
 Tap "//node[@text='Downloads']"
}
Tap "//node[contains(@text,'study-import') or contains(@content-desc,'study-import')]"
if((Tree).SelectSingleNode("//node[@package='com.android.documentsui']")){Device shell input keyevent 20 66}
if($Perspective){FindNode "//node[contains(@text,'已定位纸张')]" 18 | Out-Null}
Tap "//node[@text='识别选区']"
FindNode "//node[contains(translate(@text,' ',''),'2(x+3)=14')]" 18 | Out-Null
Tap "//node[@text='展开分步解析']"
Device shell input swipe 520 1570 520 600 400
FindNode "//node[contains(@text,'x = 4')]" | Out-Null
'PASS system image picker, perspective selection, bundled OCR, automatic equation solution'
