package ir.zej.weather

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class SatelliteActivity : Activity() {
    private lateinit var map: WebView
    private lateinit var status: TextView
    private val ink = Color.rgb(27, 49, 72)
    private val blue = Color.rgb(37, 112, 163)
    private val cream = Color.rgb(241, 247, 251)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(24, 67, 103)
        window.navigationBarColor = Color.rgb(24, 67, 103)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(cream)
            setPadding(12, 12, 12, 8)
        }
        val title = TextView(this).apply {
            text = "🛰️  تصاویر ماهواره‌ای زیج"
            textSize = 20f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 12)
            typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD)
        }
        root.addView(title, LinearLayout.LayoutParams(-1, -2))

        val regions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        addRegion(regions, "جهان", 20.0, 0.0, 2)
        addRegion(regions, "ایران", 32.0, 53.0, 5)
        addRegion(regions, "خاورمیانه", 29.0, 45.0, 4)
        addRegion(regions, "اروپا", 51.0, 12.0, 4)
        root.addView(regions, LinearLayout.LayoutParams(-1, dp(48)))

        map = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun onReceivedError(view: WebView, request: android.webkit.WebResourceRequest, error: android.webkit.WebResourceError) {
                    super.onReceivedError(view, request, error)
                    if (request.isForMainFrame) {
                        status.text = "اتصال نقشه برقرار نشد؛ اینترنت را بررسی و دوباره تلاش کن."
                        view.loadDataWithBaseURL(
                            "https://zej-weather.local/",
                            "<html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='font-family:sans-serif;background:#eef5fa;color:#234;text-align:center;padding:32px;'><h3>بارگذاری نقشه انجام نشد</h3><p>اتصال اینترنت را بررسی کن.</p><button onclick='location.reload()' style='padding:12px 22px;border:0;border-radius:12px;background:#2570a3;color:white'>تلاش دوباره</button></body></html>",
                            "text/html", "UTF-8", null
                        )
                    }
                }

                override fun onPageFinished(view: WebView, url: String) {
                    super.onPageFinished(view, url)
                    status.text = "صفحه نقشه بارگذاری شد؛ در انتظار دریافت لایه‌های نقشه و ماهواره…"
                    view.postDelayed({
                        view.evaluateJavascript("if(window.zejMap){window.zejMap.invalidateSize(true)}", null)
                    }, 350)
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: android.webkit.ConsoleMessage): Boolean {
                    if (message.messageLevel() == android.webkit.ConsoleMessage.MessageLevel.ERROR) {
                        runOnUiThread { status.text = "خطای دریافت نقشه: " + message.message().take(110) }
                    }
                    return true
                }
            }
            setBackgroundColor(Color.rgb(224, 235, 242))
            // Leaflet و لایه‌های نقشه با رندر سخت‌افزاری WebView پایدارترند.
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        root.addView(map, LinearLayout.LayoutParams(-1, 0, 1f))

        status = TextView(this).apply {
            text = "در حال بارگذاری نقشه؛ لطفاً چند لحظه صبر کن…"
            textSize = 12f
            setTextColor(ink)
            gravity = Gravity.CENTER
            setPadding(8, dp(7), 8, dp(7))
        }
        root.addView(status, LinearLayout.LayoutParams(-1, -2))
        val retry = Button(this).apply {
            text = "تلاش دوباره برای بارگذاری نقشه"
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
            setOnClickListener {
                status.text = "در حال تلاش دوباره…"
                map.loadDataWithBaseURL("https://zej-weather.local/", html(), "text/html", "UTF-8", null)
            }
        }
        root.addView(retry, LinearLayout.LayoutParams(-1, dp(44)))

        val footer = TextView(this).apply {
            text = "تصاویر ناسا با تأخیر به‌روزرسانی می‌شوند؛ پخش زنده نیست."
            textSize = 11f
            setTextColor(Color.rgb(95, 116, 132))
            gravity = Gravity.CENTER
            setPadding(4, 8, 4, 4)
        }
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        map.loadDataWithBaseURL("https://zej-weather.local/", html(), "text/html", "UTF-8", null)
    }

    private fun addRegion(row: LinearLayout, caption: String, lat: Double, lon: Double, zoom: Int) {
        val button = Button(this).apply {
            text = caption
            isAllCaps = false
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(blue)
            setOnClickListener {
                map.evaluateJavascript("if(window.zejSetView){window.zejSetView($lat,$lon,$zoom);}", null)
            }
        }
        row.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            leftMargin = dp(2)
            rightMargin = dp(2)
        })
    }

    private fun html(): String = """
<!doctype html>
<html lang="fa" dir="rtl">
<head>
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no">
<link rel="stylesheet" href="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.css">
<style>
html,body,#map{height:100%;width:100%;min-height:320px;margin:0;background:#dceaf2} body{overflow:hidden}
.leaflet-control-attribution{font-size:9px!important}
.leaflet-control-zoom a{color:#184367!important}
.note{font-family:sans-serif;background:#fff;padding:7px 10px;border-radius:10px;box-shadow:0 2px 8px #0002;font-size:12px;color:#234}
</style>
</head>
<body>
<div id="map"><div class="note">در حال دریافت نقشه و تصاویر ماهواره‌ای…</div><div id="tileStatus" class="note" style="display:none;position:absolute;z-index:1000;top:12px;left:12px;right:12px;text-align:center">تصاویر ماهواره‌ای فعلاً دریافت نشدند؛ نقشه پایه همچنان در دسترس است.</div></div>
<script src="https://cdn.jsdelivr.net/npm/leaflet@1.9.4/dist/leaflet.js" onerror="this.onerror=null;this.src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'"></script>
<script>
(function(){
 if(!window.L){document.getElementById('map').innerHTML='<div class="note" style="margin:18px;text-align:center">کتابخانه نقشه از اینترنت دریافت نشد.<br>اینترنت یا دسترسی به سرویس نقشه را بررسی کن و دکمه تلاش دوباره را بزن.</div>';return;}
 var map=L.map('map',{zoomControl:true,worldCopyJump:true,preferCanvas:true}).setView([20,0],2);
 window.zejMap=map;
 L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',{
   maxZoom:9, attribution:'© OpenStreetMap'
 }).addTo(map);
 var nasa=L.tileLayer('https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/MODIS_Terra_CorrectedReflectance_TrueColor/default/default/GoogleMapsCompatible_Level9/{z}/{y}/{x}.jpg',{
   minZoom:0,maxZoom:9,opacity:0.92,
   attribution:'Imagery: NASA GIBS / EOSDIS'
 }).addTo(map);
 nasa.on('tileerror',function(){
   var n=document.getElementById('tileStatus');
   if(n){n.style.display='block';n.innerHTML='تصویر ماهواره‌ای دریافت نشد؛ نقشه پایه را می‌توانی ببینی.';}
 });
 nasa.on('tileload',function(){
   var n=document.getElementById('tileStatus');
   if(n){n.style.display='none';}
 });
 window.zejSetView=function(lat,lon,z){map.setView([lat,lon],z);};
 window.zejRefresh=function(){nasa.redraw();};
 L.control.scale({imperial:false}).addTo(map);
})();
</script>
</body>
</html>
""".trimIndent()

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
