function Device { & $Adb -s $Serial @args }
function Tree {
 Device shell uiautomator dump /sdcard/study-ui.xml | Out-Null
 [xml]((Device shell cat /sdcard/study-ui.xml) -join '')
}
function FindNode([string]$xpath,[int]$attempts=4){
 for($attempt=0;$attempt -lt $attempts;$attempt++){
   $tree=Tree
   $node=$tree.SelectSingleNode($xpath)
   if($node){return $node}
   Start-Sleep -Milliseconds 300
 }
 throw "Missing UI element: $xpath"
}
function Tap([string]$xpath){
 $node=FindNode $xpath
 $m=[regex]::Match($node.bounds,'\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
 $x=[int](([int]$m.Groups[1].Value+[int]$m.Groups[3].Value)/2)
 $y=[int](([int]$m.Groups[2].Value+[int]$m.Groups[4].Value)/2)
 Device shell input tap $x $y
}
