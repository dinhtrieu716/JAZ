package com.jaz.app.core.ui.components

import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.jaz.app.feature.chat.domain.model.ParsedAiAnswer

/** Renders a block of text that may contain [math]...[/math] and [block_math]...[/block_math] markers. */
@Composable
fun MathText(
    text: String,
    textColor: Color = Color(0xFF212121),
    fontSize: Int = 16,
    modifier: Modifier = Modifier
) {
    var heightPx by remember { mutableIntStateOf(120) }
    val density = LocalDensity.current
    val colorHex = remember(textColor) {
        "#%06X".format(textColor.toArgb() and 0xFFFFFF)
    }
    val html = remember(text, textColor, fontSize) { buildKatexHtml(text, colorHex, fontSize) }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        view.postDelayed({
                            view.evaluateJavascript("(function(){return document.body.scrollHeight;})()") { h ->
                                h.toIntOrNull()?.let { px ->
                                    with(density) { heightPx = px + 24 }
                                }
                            }
                        }, 600)
                    }
                }
            }
        },
        update = { webView ->
            webView.loadDataWithBaseURL(
                "https://cdn.jsdelivr.net",
                html,
                "text/html",
                "UTF-8",
                null
            )
        },
        modifier = modifier.then(Modifier.height(heightPx.dp))
    )
}

@Composable
fun AnswerWebView(
    answer: ParsedAiAnswer,
    modifier: Modifier = Modifier
) {
    var heightPx by remember { mutableIntStateOf(300) }
    val density = LocalDensity.current
    val html = remember(answer) { buildAnswerHtml(answer) }

    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String) {
                        view.postDelayed({
                            view.evaluateJavascript("(function(){return document.body.scrollHeight;})()") { h ->
                                h.toIntOrNull()?.let { px ->
                                    with(density) { heightPx = px + 32 }
                                }
                            }
                        }, 400)
                    }
                }
            }
        },
        update = { webView -> webView.loadDataWithBaseURL("https://cdn.jsdelivr.net", html, "text/html", "UTF-8", null) },
        modifier = modifier.then(Modifier.height(heightPx.dp))
    )
}

private fun b64(text: String): String =
    android.util.Base64.encodeToString(text.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)

private fun buildAnswerHtml(answer: ParsedAiAnswer): String {
    fun processText(text: String) = text
        .replace("[math]", "${'$'}").replace("[/math]", "${'$'}")
        .replace("[block_math]", "${'$'}${'$'}").replace("[/block_math]", "${'$'}${'$'}")

    val body = buildString {
        if (answer.summary.isNotBlank()) {
            append("""<div class="card su"><div class="lbl">Tóm tắt</div><div class="ct" data-b64="${b64(processText(answer.summary))}"></div></div>""")
        }
        answer.steps.forEach { step ->
            append("""<div class="card st"><div class="sh"><span class="bd">${step.stepNumber}</span><span class="stl">${processText(step.title)}</span></div><div class="ct" data-b64="${b64(processText(step.content))}"></div></div>""")
        }
        if (answer.finalAnswer.isNotBlank()) {
            append("""<div class="card fi"><div class="lbl">Kết quả</div><div class="ct" data-b64="${b64(processText(answer.finalAnswer))}"></div></div>""")
        }
    }

    return """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css">
<script defer src="https://cdn.jsdelivr.net/npm/marked@4.3.0/marked.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/auto-render.min.js" onload="renderContent();"></script>
<style>
*{margin:0;padding:0;box-sizing:border-box}
body{font-family:sans-serif;font-size:15px;color:#1D1B20;background:transparent;line-height:1.6;word-wrap:break-word;padding:2px}
.card{border-radius:12px;padding:14px;margin-bottom:12px}
.lbl{font-size:11px;font-weight:700;margin-bottom:8px;letter-spacing:.5px;text-transform:uppercase}
.ct{font-size:15px}
.ct p{margin:0 0 8px 0}
.ct p:last-child{margin-bottom:0}
.ct ul,.ct ol{padding-left:20px;margin:0 0 8px 0}
.ct strong{font-weight:700}
.su{background:#E8DEF8}.su .lbl{color:#4A4458}
.st{background:#F3EDF7}.st .lbl{color:#49454F}
.sh{display:flex;align-items:center;gap:10px;margin-bottom:8px}
.bd{width:26px;height:26px;border-radius:50%;background:#6750A4;color:#fff;font-size:13px;font-weight:700;display:flex;align-items:center;justify-content:center;flex-shrink:0}
.stl{font-size:15px;font-weight:600}
.fi{background:#FFD8E4}.fi .lbl{color:#633B48}
.katex-display{overflow-x:auto;padding:4px 0}
</style></head><body>$body
<script>
function decodeBase64Utf8(b64){
  const binary=atob(b64);
  const bytes=new Uint8Array(binary.length);
  for(let i=0;i<binary.length;i++){bytes[i]=binary.charCodeAt(i);}
  return new TextDecoder('utf-8').decode(bytes);
}
function renderContent(){
  if(window.marked){marked.setOptions({breaks:true,gfm:true});}
  var D='\\${'$'}';
  document.querySelectorAll('.ct[data-b64]').forEach(function(el){
    var raw=decodeBase64Utf8(el.getAttribute('data-b64'));
    var st=[];
    var safe=raw.replace(new RegExp(D+D+'[\\s\\S]*?'+D+D,'g'),function(m){var i=st.length;st.push(m);return '@@M'+i+'@@';});
    safe=safe.replace(new RegExp(D+'[^'+D+'\\n]+?'+D,'g'),function(m){var i=st.length;st.push(m);return '@@M'+i+'@@';});
    var html=window.marked?marked.parse(safe):safe.replace(/\n/g,'<br/>');
    st.forEach(function(m,i){html=html.split('@@M'+i+'@@').join(m);});
    el.innerHTML=html;
  });
  if(window.renderMathInElement){
    renderMathInElement(document.body,{delimiters:[{left:'${'$'}${'$'}',right:'${'$'}${'$'}',display:true},{left:'${'$'}',right:'${'$'}',display:false}],throwOnError:false});
  }
}
</script>
</body></html>"""
}

private fun buildKatexHtml(rawText: String, colorHex: String, fontSize: Int): String {
    val processed = rawText
        .replace("[math]", "$")
        .replace("[/math]", "$")
        .replace("[block_math]", "$$")
        .replace("[/block_math]", "$$")
    val encoded = b64(processed)

    return """<!DOCTYPE html><html><head>
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0">
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.css">
<script defer src="https://cdn.jsdelivr.net/npm/marked@4.3.0/marked.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/katex.min.js"></script>
<script defer src="https://cdn.jsdelivr.net/npm/katex@0.16.11/dist/contrib/auto-render.min.js" onload="renderPage();"></script>
<style>
*{margin:0;padding:0;box-sizing:border-box}
body{font-family:sans-serif;font-size:${fontSize}px;color:${colorHex};background:transparent;line-height:1.6;word-wrap:break-word}
.katex-display{overflow-x:auto;padding:4px 0}
p{margin:0 0 6px 0}p:last-child{margin:0}ul,ol{padding-left:20px;margin-bottom:6px}strong{font-weight:700}
</style></head>
<body><div id="ct" data-b64="$encoded"></div>
<script>
function decodeB64(b){var bin=atob(b);var by=new Uint8Array(bin.length);for(var i=0;i<bin.length;i++){by[i]=bin.charCodeAt(i);}return new TextDecoder('utf-8').decode(by);}
function renderPage(){
  var el=document.getElementById('ct');
  var raw=decodeB64(el.getAttribute('data-b64'));
  var D='\\${'$'}';var st=[];
  var safe=raw.replace(new RegExp(D+D+'[\\s\\S]*?'+D+D,'g'),function(m){var i=st.length;st.push(m);return '@@M'+i+'@@';});
  safe=safe.replace(new RegExp(D+'[^'+D+'\\n]+?'+D,'g'),function(m){var i=st.length;st.push(m);return '@@M'+i+'@@';});
  if(window.marked){marked.setOptions({breaks:true,gfm:true});}
  var html=window.marked?marked.parse(safe):safe.replace(/\n/g,'<br/>');
  st.forEach(function(m,i){html=html.split('@@M'+i+'@@').join(m);});
  el.innerHTML=html;
  if(window.renderMathInElement){renderMathInElement(el,{delimiters:[{left:'${'$'}${'$'}',right:'${'$'}${'$'}',display:true},{left:'${'$'}',right:'${'$'}',display:false}],throwOnError:false});}
}
</script></body></html>"""
}
