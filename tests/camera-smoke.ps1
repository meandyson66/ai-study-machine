param([Parameter(Mandatory)][string]$Adb,[Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference='Stop'
if($Serial -notmatch '^emulator-\d+$'){throw 'Use the dedicated imagefile-camera emulator.'}
. "$PSScriptRoot/device-ui.ps1"
Device shell pm grant cn.study.machine android.permission.CAMERA
Device shell am force-stop cn.study.machine
Device shell am start -W -n cn.study.machine/.MainActivity
Tap "//node[@text='打开摄像头']"
FindNode "//node[contains(translate(@text,' ',''),'2(x+3)=14')]" 18 | Out-Null
FindNode "//node[@text='展开分步解析']" | Out-Null
Tap "//node[@text='展开分步解析']"
Device shell input swipe 520 1570 520 600 400
FindNode "//node[contains(@text,'x = 4')]" | Out-Null
'PASS CameraX imagefile input to automatic OCR and x = 4 without pressing the capture button'
