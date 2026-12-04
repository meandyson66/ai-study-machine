package cn.study.machine

import android.text.TextUtils
import android.webkit.WebView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

@Composable fun FormattedAnswer(value:String) {
 if(!value.contains('$')&&!value.contains("\\(")&&!value.contains("\\[")){Text(value);return}
 val dark=isSystemInDarkTheme()
 val html=remember(value,dark){"""
 <!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width">
 <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'self' 'unsafe-inline' file:; font-src file:; script-src file: 'unsafe-inline'; connect-src 'none';">
 <link rel="stylesheet" href="katex.min.css"><script src="katex.min.js"></script><script src="auto-render.min.js"></script>
 <style>body{font:17px/1.6 sans-serif;white-space:pre-wrap;overflow-wrap:anywhere;margin:0;color:${if(dark)"white" else "#182038"};background:transparent}</style></head>
 <body><div id="lesson">${TextUtils.htmlEncode(value)}</div><script>renderMathInElement(document.getElementById('lesson'),{throwOnError:false,trust:false,maxExpand:500,delimiters:[{left:'$$',right:'$$',display:true},{left:'$',right:'$',display:false},{left:'\\[',right:'\\]',display:true},{left:'\\(',right:'\\)',display:false}]});</script></body></html>"""}
 key(html){AndroidView(factory={ctx->WebView(ctx).apply{
 setBackgroundColor(android.graphics.Color.TRANSPARENT)
 settings.javaScriptEnabled=true;settings.blockNetworkLoads=true;settings.allowContentAccess=false
 settings.allowFileAccess=false
 loadDataWithBaseURL("file:///android_asset/katex/",html,"text/html","UTF-8",null)
 }},modifier=Modifier.fillMaxWidth(),onRelease={it.destroy()})}
}
