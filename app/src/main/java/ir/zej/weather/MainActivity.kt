
package ir.zej.weather

import android.app.AlertDialog
import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private lateinit var root: LinearLayout
    private lateinit var cityInput: EditText
    private lateinit var status: TextView
    private lateinit var content: LinearLayout
    private lateinit var favoritesContainer: LinearLayout
    private var selectedCityName = "تهران"
    private var selectedCountryName = "ایران"
    private var selectedLatitude = 35.6892
    private var selectedLongitude = 51.3890

    private data class ThemePalette(
        val id: String, val title: String, val background: Int, val ink: Int,
        val muted: Int, val accent: Int, val cream: Int, val surface: Int, val sky: Int,
        val heroStart: Int, val heroMid: Int, val heroEnd: Int
    )

    private val themes = listOf(
        ThemePalette("sky", "آسمان آبی", Color.rgb(241,247,251), Color.rgb(27,49,72), Color.rgb(104,126,145), Color.rgb(226,157,65), Color.rgb(241,247,251), Color.WHITE, Color.rgb(37,112,163), Color.rgb(42,133,184), Color.rgb(39,103,155), Color.rgb(29,73,119)),
        ThemePalette("sunset", "غروب طلایی", Color.rgb(255,247,239), Color.rgb(79,48,42), Color.rgb(139,105,91), Color.rgb(222,119,72), Color.rgb(255,239,222), Color.WHITE, Color.rgb(176,91,61), Color.rgb(235,151,91), Color.rgb(190,91,69), Color.rgb(112,57,66)),
        ThemePalette("night", "شب کهکشانی", Color.rgb(20,27,48), Color.rgb(239,243,255), Color.rgb(177,190,218), Color.rgb(157,133,255), Color.rgb(39,48,75), Color.rgb(48,58,87), Color.rgb(126,148,230), Color.rgb(76,75,150), Color.rgb(49,58,112), Color.rgb(27,37,77)),
        ThemePalette("nature", "طبیعت سبز", Color.rgb(239,248,241), Color.rgb(35,67,53), Color.rgb(103,132,112), Color.rgb(61,145,105), Color.rgb(226,241,229), Color.WHITE, Color.rgb(49,123,91), Color.rgb(71,158,123), Color.rgb(42,119,103), Color.rgb(28,78,79)),
        ThemePalette("winter", "زمستان برفی", Color.rgb(240,248,253), Color.rgb(35,61,83), Color.rgb(105,132,154), Color.rgb(66,157,205), Color.rgb(224,241,250), Color.WHITE, Color.rgb(45,126,173), Color.rgb(113,190,224), Color.rgb(67,143,190), Color.rgb(43,91,143)),
        ThemePalette("four_seasons", "چهار فصل", Color.rgb(248,245,251), Color.rgb(61,51,78), Color.rgb(125,112,143), Color.rgb(153,112,190), Color.rgb(239,231,247), Color.WHITE, Color.rgb(115,100,167), Color.rgb(133,157,196), Color.rgb(112,123,174), Color.rgb(82,83,139))
    )
    private lateinit var palette: ThemePalette
    private val surface: Int get() = palette.surface
    private val ink: Int get() = palette.ink
    private val muted: Int get() = palette.muted
    private val orange: Int get() = palette.accent
    private val cream: Int get() = palette.cream
    private val sky: Int get() = palette.sky

    private val persianFont: Typeface by lazy {
        try {
            Typeface.createFromAsset(assets, "fonts/vazirmatn.ttf")
        } catch (_: Exception) {
            Typeface.create("sans-serif", Typeface.NORMAL)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("zej_weather", MODE_PRIVATE)
        val themeId = prefs.getString("weather_theme", "sky") ?: "sky"
        palette = themes.firstOrNull { it.id == themeId } ?: themes.first()
        window.statusBarColor = palette.heroEnd
        window.navigationBarColor = palette.heroEnd

        buildUi()
        MorningBriefingScheduler.schedule(this)
        WeatherLockCardScheduler.schedule(this)
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 530)
        }
        selectedCityName = prefs.getString("city", "تهران") ?: "تهران"
        selectedCountryName = prefs.getString("country", "ایران") ?: "ایران"
        selectedLatitude = java.lang.Double.longBitsToDouble(prefs.getLong("latitude", java.lang.Double.doubleToRawLongBits(35.6892)))
        selectedLongitude = java.lang.Double.longBitsToDouble(prefs.getLong("longitude", java.lang.Double.doubleToRawLongBits(51.3890)))
        ensureInitialFavorite()
        renderFavorites()
        loadWeatherAt(selectedCityName, selectedCountryName, selectedLatitude, selectedLongitude)
        if (!prefs.getBoolean("onboarding_completed", false)) {
            root.post { showOnboarding(0) }
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(16), dp(12), dp(16), dp(28))
            setBackgroundColor(cream)
        }
        scroll.addView(root)
        setContentView(scroll)

        // Compact brand header: less empty space, clearer hierarchy.
        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4), dp(5), dp(4), dp(12))
        }
        val brandMark = TextView(this).apply {
            text = "☀️"
            textSize = 29f
            gravity = Gravity.CENTER
        }
        brand.addView(brandMark, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brandText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandText.addView(label("زیج", 24, ink, true, Gravity.RIGHT))
        brandText.addView(label("هواشناسی جهان", 12, muted, false, Gravity.RIGHT))
        brand.addView(brandText, LinearLayout.LayoutParams(0, -2, 1f))
        brand.addView(TextView(this).apply {
            text = "آب‌وهوا، دقیق و ساده"
            textSize = 10f
            typeface = persianFont
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(7), dp(9), dp(7))
            background = rounded(surface, 20)
        })
        root.addView(brand, lp(-1, -2, 0, 8))

        val themeTile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(palette.cream, 16)
            isClickable = true
            isFocusable = true
            setOnClickListener { showThemePicker() }
        }
        themeTile.addView(label("🎨", 22, ink, false, Gravity.CENTER), LinearLayout.LayoutParams(dp(42), dp(42)))
        val themeText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        themeText.addView(label("انتخاب تم برنامه", 13, ink, true, Gravity.RIGHT))
        themeText.addView(label("تم فعلی: ${palette.title}  •  برای تغییر لمس کن", 10, muted, false, Gravity.RIGHT))
        themeTile.addView(themeText, LinearLayout.LayoutParams(0, -2, 1f))
        themeTile.addView(label("‹", 24, sky, true, Gravity.CENTER))
        root.addView(themeTile, lp(-1, -2, 0, 10))

        // Search panel.
        val searchCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(13))
            background = rounded(Color.WHITE, 22)
        }
        searchCard.addView(label("جست‌وجوی شهر", 14, ink, true, Gravity.RIGHT))
        cityInput = EditText(this).apply {
            hint = "نام شهر را وارد کن؛ مثلاً تهران یا Berlin"
            textSize = 14f
            setSingleLine(true)
            setTextColor(ink)
            setHintTextColor(muted)
            typeface = persianFont
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            setPadding(dp(13), dp(9), dp(13), dp(9))
            background = rounded(cream, 14)
        }
        searchCard.addView(cityInput, lp(-1, dp(48), 7, 9))

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        fun actionButton(title: String, fill: Int, textColor: Int, onTap: () -> Unit): TextView {
            return TextView(this).apply {
                text = title
                textSize = 14f
                typeface = Typeface.create(persianFont, Typeface.BOLD)
                gravity = Gravity.CENTER
                setTextColor(textColor)
                setPadding(dp(8), dp(10), dp(8), dp(10))
                background = rounded(fill, 14)
                isClickable = true
                isFocusable = true
                setOnClickListener { onTap() }
            }
        }
        actions.addView(actionButton("جست‌وجوی شهر", orange, Color.WHITE) {
            val q = cityInput.text.toString().trim()
            if (q.isNotEmpty()) searchCity(q)
            else Toast.makeText(this, "نام شهر را وارد کن.", Toast.LENGTH_SHORT).show()
        }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(6) })
        actions.addView(actionButton("به‌روزرسانی", cream, ink) {
            loadWeatherAt(selectedCityName, selectedCountryName, selectedLatitude, selectedLongitude)
        }, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(6) })
        searchCard.addView(actions)
        root.addView(searchCard, lp(-1, -2, 0, 12))

        // Saved cities: a clear section with a small secondary add action.
        val favoriteHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        favoriteHeader.addView(label("شهرهای من", 17, ink, true, Gravity.RIGHT),
            LinearLayout.LayoutParams(0, -2, 1f))
        favoriteHeader.addView(TextView(this).apply {
            text = "＋ افزودن شهر"
            textSize = 12f
            typeface = Typeface.create(persianFont, Typeface.BOLD)
            gravity = Gravity.CENTER
            setTextColor(orange)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = rounded(Color.WHITE, 14)
            isClickable = true
            isFocusable = true
            setOnClickListener { addCurrentFavorite() }
        }, LinearLayout.LayoutParams(-2, dp(40)))
        root.addView(favoriteHeader, lp(-1, -2, 0, 4))
        favoritesContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(favoritesContainer)
        }, lp(-1, -2, 0, 10))

        // Satellite is a secondary navigation tile, not a competing primary action.
        val satelliteTile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(Color.rgb(226, 239, 247), 16)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(android.content.Intent(this@MainActivity, SatelliteActivity::class.java))
            }
        }
        satelliteTile.addView(TextView(this).apply {
            text = "🛰️"
            textSize = 23f
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val satelliteText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        satelliteText.addView(label("نقشه و تصاویر ماهواره‌ای", 13, ink, true, Gravity.RIGHT))
        satelliteText.addView(label("مشاهده وضعیت ابرها و سطح زمین", 10, muted, false, Gravity.RIGHT))
        satelliteTile.addView(satelliteText, LinearLayout.LayoutParams(0, -2, 1f))
        satelliteTile.addView(label("‹", 25, sky, true, Gravity.CENTER))
        root.addView(satelliteTile, lp(-1, -2, 0, 10))

        val guideTile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(Color.WHITE, 16)
            isClickable = true
            isFocusable = true
            setOnClickListener { showOnboarding(0) }
        }
        guideTile.addView(TextView(this).apply {
            text = "📘"
            textSize = 22f
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val guideText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        guideText.addView(label("راهنمای شروع و امکانات زیج", 13, ink, true, Gravity.RIGHT))
        guideText.addView(label("هر زمان خواستی، مراحل استفاده را دوباره ببین", 10, muted, false, Gravity.RIGHT))
        guideTile.addView(guideText, LinearLayout.LayoutParams(0, -2, 1f))
        guideTile.addView(label("‹", 25, sky, true, Gravity.CENTER))
        root.addView(guideTile, lp(-1, -2, 0, 10))

        val lockCardTile = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = rounded(Color.rgb(231, 242, 249), 16)
            isClickable = true
            isFocusable = true
        }
        fun refreshLockTile() {
            lockCardTile.removeAllViews()
            val enabled = getSharedPreferences("zej_weather", MODE_PRIVATE).getBoolean("lock_card_enabled", true)
            lockCardTile.addView(TextView(this).apply { text = "🔒"; textSize = 22f; gravity = Gravity.CENTER }, LinearLayout.LayoutParams(dp(42), dp(42)))
            val t = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            t.addView(label("کارت هواشناسی صفحه قفل", 13, ink, true, Gravity.RIGHT))
            t.addView(label(if (enabled) "فعال • برای خاموش کردن لمس کن" else "خاموش • برای فعال کردن لمس کن", 10, muted, false, Gravity.RIGHT))
            lockCardTile.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
            lockCardTile.addView(label("‹", 25, sky, true, Gravity.CENTER))
        }
        lockCardTile.setOnClickListener {
            val prefs = getSharedPreferences("zej_weather", MODE_PRIVATE)
            val enabled = !prefs.getBoolean("lock_card_enabled", true)
            prefs.edit().putBoolean("lock_card_enabled", enabled).apply()
            if (enabled) {
                WeatherLockCardScheduler.schedule(this@MainActivity)
                Toast.makeText(this@MainActivity, "کارت صفحه قفل فعال شد؛ پس از دریافت هواشناسی نمایش داده می‌شود.", Toast.LENGTH_LONG).show()
                loadWeatherAt(selectedCityName, selectedCountryName, selectedLatitude, selectedLongitude)
            } else {
                WeatherLockCardScheduler.cancel(this@MainActivity)
                WeatherLockCard.hide(this@MainActivity)
                Toast.makeText(this@MainActivity, "کارت صفحه قفل خاموش شد.", Toast.LENGTH_SHORT).show()
            }
            refreshLockTile()
        }
        refreshLockTile()
        root.addView(lockCardTile, lp(-1, -2, 0, 10))

        status = label("در حال دریافت اطلاعات…", 12, muted, false, Gravity.CENTER)
        status.setPadding(dp(8), dp(7), dp(8), dp(7))
        status.background = rounded(Color.WHITE, 14)
        root.addView(status, lp(-1, -2, 0, 8))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(content, lp(-1, -2, 0, 8))
    }

    private fun showThemePicker() {
        val current = themes.indexOfFirst { it.id == palette.id }.coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle("پوسته و رنگ‌بندی زیج")
            .setSingleChoiceItems(themes.map { it.title }.toTypedArray(), current) { dialog, which ->
                val selected = themes[which]
                getSharedPreferences("zej_weather", MODE_PRIVATE).edit()
                    .putString("weather_theme", selected.id)
                    .apply()
                dialog.dismiss()
                recreate()
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun showOnboarding(startPage: Int = 0) {
        val pages = listOf(
            "۱ از ۶ • انتخاب شهر" to "از بخش «جست‌وجوی شهر» نام شهر را وارد کن. شهر درست را از فهرست نتایج انتخاب کن تا وضعیت فعلی و پیش‌بینی آن نمایش داده شود.",
            "۲ از ۶ • شهرهای من" to "با دکمه «＋ افزودن شهر»، شهر فعلی را ذخیره کن. برای دیدن آب‌وهوای شهرهای ذخیره‌شده روی نامشان بزن؛ برای حذف یک شهر، انگشتت را روی آن نگه دار.",
            "۳ از ۶ • هشدارها و گزارش صبحگاهی" to "هشدارهای باران، یخبندان، گرمای شدید، باد و رعدوبرق در صفحه هواشناسی نمایش داده می‌شوند. گزارش صبحگاهی شهر انتخاب‌شده حدود ساعت ۵:۳۰ ارسال می‌شود؛ برای دریافت اعلان، اجازه اعلان‌های زیج را فعال نگه دار. زمان ارسال ممکن است به‌دلیل مدیریت باتری گوشی کمی جابه‌جا شود.",
            "۴ از ۶ • ویجت‌های زیج" to "برای افزودن ویجت، روی فضای خالی صفحه اصلی گوشی چند لحظه نگه دار، وارد بخش «ابزارک‌ها / Widgets» شو و ویجت هواشناسی زیج یا پیش‌بینی هفتگی را انتخاب کن. نام گزینه‌ها در گوشی‌های مختلف کمی فرق دارد.",
            "۵ از ۶ • نقشه و تصاویر ماهواره‌ای" to "از کارت «نقشه و تصاویر ماهواره‌ای» وارد بخش نقشه شو. نمایش لایه‌های نقشه به اینترنت پایدار نیاز دارد و ممکن است بارگذاری تصاویر کمی زمان ببرد.",
            "۶ از ۶ • نکته مهم برای شیائومی" to "اگر اعلان‌ها به‌موقع نمی‌رسند، در تنظیمات گوشی وارد برنامه‌ها > زیج > باتری شو و در صورت وجود گزینه «بدون محدودیت» را انتخاب کن. همچنین اجازه اعلان‌ها را روشن بگذار. مسیر و نام گزینه‌ها با نسخه HyperOS یا MIUI فرق می‌کند."
        )
        val index = startPage.coerceIn(0, pages.lastIndex)
        val prefs = getSharedPreferences("zej_weather", MODE_PRIVATE)
        val builder = AlertDialog.Builder(this)
            .setTitle("راهنمای زیج — ${pages[index].first}")
            .setMessage(pages[index].second)
            .setNegativeButton(if (index == pages.lastIndex) "پایان" else "بعداً") { _, _ ->
                prefs.edit().putBoolean("onboarding_completed", true).apply()
            }
            .setPositiveButton(if (index == pages.lastIndex) "تمام شد" else "بعدی") { _, _ ->
                if (index == pages.lastIndex) {
                    prefs.edit().putBoolean("onboarding_completed", true).apply()
                } else {
                    showOnboarding(index + 1)
                }
            }
        if (index > 0) {
            builder.setNeutralButton("قبلی") { _, _ -> showOnboarding(index - 1) }
        }
        builder.show()
    }

    private fun favoriteArray(): org.json.JSONArray {
        val raw = getSharedPreferences("zej_weather", MODE_PRIVATE).getString("favorite_cities", "[]") ?: "[]"
        return try { org.json.JSONArray(raw) } catch (_: Exception) { org.json.JSONArray() }
    }
    private fun ensureInitialFavorite() {
        val prefs = getSharedPreferences("zej_weather", MODE_PRIVATE)
        val arr = favoriteArray()
        if (arr.length()==0) {
            arr.put(JSONObject().put("name",selectedCityName).put("country",selectedCountryName).put("lat",selectedLatitude).put("lon",selectedLongitude))
            prefs.edit().putString("favorite_cities",arr.toString()).apply()
        }
    }
    private fun saveFavoriteArray(arr: org.json.JSONArray) {
        getSharedPreferences("zej_weather", MODE_PRIVATE).edit().putString("favorite_cities",arr.toString()).apply()
        renderFavorites()
    }
    private fun addCurrentFavorite() {
        val arr=favoriteArray()
        for(i in 0 until arr.length()) {
            val item=arr.optJSONObject(i) ?: continue
            if(kotlin.math.abs(item.optDouble("lat")-selectedLatitude)<0.0001 && kotlin.math.abs(item.optDouble("lon")-selectedLongitude)<0.0001) {
                Toast.makeText(this,"این شهر قبلاً ذخیره شده است.",Toast.LENGTH_SHORT).show(); return
            }
        }
        arr.put(JSONObject().put("name",selectedCityName).put("country",selectedCountryName).put("lat",selectedLatitude).put("lon",selectedLongitude))
        saveFavoriteArray(arr)
        Toast.makeText(this,"شهر به فهرست شهرهای من اضافه شد.",Toast.LENGTH_SHORT).show()
    }
    private fun renderFavorites() {
        if(!::favoritesContainer.isInitialized)return
        favoritesContainer.removeAllViews()
        val arr=favoriteArray()
        if(arr.length()==0){favoritesContainer.addView(label("هنوز شهری ذخیره نکرده‌ای؛ پس از جست‌وجو «ذخیره شهر فعلی» را بزن.",12,muted,false,Gravity.CENTER));return}
        for(i in 0 until arr.length()) {
            val item=arr.optJSONObject(i) ?: continue
            val name=item.optString("name","شهر"); val country=item.optString("country","")
            val selected=kotlin.math.abs(item.optDouble("lat")-selectedLatitude)<0.0001 && kotlin.math.abs(item.optDouble("lon")-selectedLongitude)<0.0001
            val chip=TextView(this).apply {
                text=(if(selected)"● " else "○ ")+name; textSize=13f; typeface=persianFont; gravity=Gravity.CENTER
                setTextColor(if(selected)Color.WHITE else ink); setPadding(dp(15),dp(10),dp(15),dp(10))
                background=rounded(if(selected)sky else Color.WHITE,18)
                setOnClickListener { loadWeatherAt(name,country,item.optDouble("lat"),item.optDouble("lon")); cityInput.setText(name) }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity).setTitle("حذف شهر").setMessage("«$name» از شهرهای ذخیره‌شده حذف شود؟")
                        .setPositiveButton("حذف"){_,_->val updated=org.json.JSONArray();for(j in 0 until arr.length())if(j!=i)updated.put(arr.get(j));saveFavoriteArray(updated)}
                        .setNegativeButton("لغو",null).show();true
                }
            }
            favoritesContainer.addView(chip,LinearLayout.LayoutParams(-2,-2).apply{rightMargin=dp(7)})
        }
    }

    private fun searchCity(query: String) {
        status.text = "در حال جست‌وجوی شهر در جهان…"
        io.execute {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val json = getJson(
                    "https://geocoding-api.open-meteo.com/v1/search?name=" +
                    encoded + "&count=10&language=fa&format=json"
                )
                val places = json.optJSONArray("results")
                if (places == null || places.length() == 0) {
                    throw Exception("شهر پیدا نشد؛ نام انگلیسی را هم امتحان کن.")
                }
                val candidates = (0 until places.length()).map { places.getJSONObject(it) }
                runOnUiThread {
                    if (candidates.size == 1) {
                        val p = candidates[0]
                        loadWeatherAt(
                            p.optString("name", query), p.optString("country", ""),
                            p.getDouble("latitude"), p.getDouble("longitude")
                        )
                    } else {
                        val labels = candidates.map { p ->
                            listOf(p.optString("name", query), p.optString("admin1", ""),
                                p.optString("country", ""))
                                .filter { it.isNotBlank() }.distinct().joinToString("، ")
                        }.toTypedArray()
                        AlertDialog.Builder(this)
                            .setTitle("کدام شهر را می‌خواهی؟")
                            .setItems(labels) { _, which ->
                                val p = candidates[which]
                                loadWeatherAt(
                                    p.optString("name", query), p.optString("country", ""),
                                    p.getDouble("latitude"), p.getDouble("longitude")
                                )
                            }
                            .setNegativeButton("لغو", null)
                            .show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = e.message ?: "خطا در جست‌وجوی شهر" }
            }
        }
    }

    private fun loadWeatherAt(
        name: String,
        country: String,
        latitude: Double,
        longitude: Double
    ) {
        selectedCityName = name
        selectedCountryName = country
        selectedLatitude = latitude
        selectedLongitude = longitude
        renderFavorites()
        getSharedPreferences("zej_weather", MODE_PRIVATE).edit()
            .putString("city", name).putString("country", country)
            .putLong("latitude", java.lang.Double.doubleToRawLongBits(latitude))
            .putLong("longitude", java.lang.Double.doubleToRawLongBits(longitude)).apply()
        status.text = "در حال دریافت پیش‌بینی برای $name…"

        io.execute {
            try {
                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m,wind_direction_10m,wind_gusts_10m,surface_pressure" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code,is_day,uv_index" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&forecast_days=7&timezone=auto"

                val data = getJson(url)
                val air = try { getJson("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$latitude&longitude=$longitude&current=us_aqi,european_aqi,pm2_5,pm10,dust,uv_index&timezone=auto") } catch (_: Exception) { null }

                val c = data.getJSONObject("current")
                val h = data.getJSONObject("hourly")
                val d = data.getJSONObject("daily")
                val weeklyWidget = org.json.JSONArray()
                val dayTimes = d.optJSONArray("time")
                val dayCodes = d.optJSONArray("weather_code")
                val dayHigh = d.optJSONArray("temperature_2m_max")
                val dayLow = d.optJSONArray("temperature_2m_min")
                val dayRain = d.optJSONArray("precipitation_probability_max")
                if (dayTimes != null && dayCodes != null && dayHigh != null && dayLow != null) {
                    for (wi in 0 until minOf(7, dayTimes.length())) {
                        weeklyWidget.put(JSONObject()
                            .put("date", jalaliDate(dayTimes.getString(wi)))
                            .put("icon", icon(dayCodes.optInt(wi), true))
                            .put("high", dayHigh.optDouble(wi).toInt())
                            .put("low", dayLow.optDouble(wi).toInt())
                            .put("rain", dayRain?.optInt(wi, 0) ?: 0))
                    }
                }

                val times = h.getJSONArray("time")
                var start = 0

                for (i in 0 until times.length()) {
                    if (times.getString(i) >= c.optString("time")) {
                        start = i
                        break
                    }
                }

                runOnUiThread {
                    val current = c
                    val prefs = getSharedPreferences("zej_weather", MODE_PRIVATE)
                    prefs.edit()
                        .putString("widget_city", name)
                        .putString("widget_temp", current.optDouble("temperature_2m").toInt().toString() + "°")
                        .putString("widget_desc", description(current.optInt("weather_code")))
                        .putString("widget_icon", icon(current.optInt("weather_code"), current.optInt("is_day", 1) == 1))
                        .putString("widget_updated", current.optString("time").substringAfter('T', ""))
                        .putString("widget_weekly", weeklyWidget.toString())
                        .apply()
                    sendBroadcast(android.content.Intent(this, WeatherWidgetProvider::class.java).apply {
                        action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    })
                    sendBroadcast(android.content.Intent(this, WeeklyWeatherWidgetProvider::class.java).apply {
                        action = android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    })
                    showWeather(name, country, c, h, d, start, air?.optJSONObject("current"))
                    val lockEnabled = prefs.getBoolean("lock_card_enabled", true)
                    if (lockEnabled) {
                        val high = d.optJSONArray("temperature_2m_max")?.optDouble(0)?.toInt() ?: current.optDouble("temperature_2m").toInt()
                        val low = d.optJSONArray("temperature_2m_min")?.optDouble(0)?.toInt() ?: current.optDouble("temperature_2m").toInt()
                        val rain = d.optJSONArray("precipitation_probability_max")?.optInt(0) ?: 0
                        WeatherLockCard.publish(
                            this@MainActivity, name,
                            current.optDouble("temperature_2m").toInt(),
                            description(current.optInt("weather_code")),
                            icon(current.optInt("weather_code"), current.optInt("is_day", 1) == 1),
                            high, low, rain, current.optString("time").substringAfter('T', "")
                        )
                    }
                    status.text = "اطلاعات به‌روز از Open-Meteo"
                }

            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "دریافت اطلاعات ناموفق بود: " + e.message
                }
            }
        }
    }

    private fun showWeather(
        name: String,
        country: String,
        c: JSONObject,
        h: JSONObject,
        d: JSONObject,
        start: Int,
        air: JSONObject?
    ) {
        content.removeAllViews()

        val code = c.optInt("weather_code")
        val day = c.optInt("is_day", 1) == 1

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 20, 18, 24)

            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(palette.heroStart, palette.heroMid, palette.heroEnd)
            ).apply {
                cornerRadius = dp(28).toFloat()
            }
        }

        hero.addView(label(name + "  " + country, 21, Color.WHITE, true, Gravity.CENTER))

        hero.addView(
            label(
                jalaliDate(c.optString("time").substringBefore('T')) + "  " +
                c.optString("time").substringAfter('T', ""),
                12, Color.WHITE, false, Gravity.CENTER
            )
        )

        hero.addView(
            WeatherAnimationView(this, code, day),
            LinearLayout.LayoutParams(-1, dp(118))
        )

        hero.addView(
            label(c.optDouble("temperature_2m").toInt().toString() + "°",
                58, Color.WHITE, true, Gravity.CENTER)
        )

        hero.addView(label(description(code), 19, Color.WHITE, true, Gravity.CENTER))

        hero.addView(
            label(
                "احساس‌شده " + c.optDouble("apparent_temperature").toInt() + "°",
                14, Color.WHITE, false, Gravity.CENTER
            )
        )

        content.addView(hero, lp(-1, -2, 8))

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        metrics.addView(
            metric("رطوبت", c.optInt("relative_humidity_2m").toString() + "٪", "💧"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val windDirection = windDirectionText(c.optInt("wind_direction_10m", 0))
        metrics.addView(
            metric("سرعت و جهت باد", c.optDouble("wind_speed_10m").toInt().toString() +
                " km/h، " + windDirection, "🌬️"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        metrics.addView(
            metric("بارش فعلی", c.optDouble("precipitation").toString() + " mm", "🌧️"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        content.addView(metrics, lp(-1, -2, 12))

        val extraMetrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val uvValues = h.optJSONArray("uv_index")
        val uvNow = if (uvValues != null && start in 0 until uvValues.length())
            uvValues.optDouble(start, 0.0) else 0.0
        extraMetrics.addView(
            metric("شاخص UV", String.format(java.util.Locale.US, "%.1f", uvNow), "☀️"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        extraMetrics.addView(
            metric("فشار سطح", c.optDouble("surface_pressure").toInt().toString() + " hPa", "🧭"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        extraMetrics.addView(
            metric("تندباد", c.optDouble("wind_gusts_10m").toInt().toString() + " km/h", "💨"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        content.addView(extraMetrics, lp(-1, -2, 7))

        // Air quality and practical weather guidance
        if (air != null) {
            val aqi = air.optInt("us_aqi", -1)
            val pm25 = air.optDouble("pm2_5", Double.NaN)
            val pm10 = air.optDouble("pm10", Double.NaN)
            val dust = air.optDouble("dust", Double.NaN)
            val level = when {
                aqi < 0 -> "اطلاعات موجود نیست"
                aqi <= 50 -> "پاک و عالی"
                aqi <= 100 -> "قابل قبول"
                aqi <= 150 -> "برای گروه‌های حساس نامناسب"
                aqi <= 200 -> "ناسالم"
                aqi <= 300 -> "بسیار ناسالم"
                else -> "خطرناک"
            }
            val airCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 14, 16, 14)
                background = rounded(Color.WHITE, 20)
            }
            airCard.addView(label("کیفیت هوا و سلامت", 17, ink, true, Gravity.RIGHT))
            airCard.addView(label(
                if (aqi >= 0) "شاخص کیفیت هوا: $aqi  •  $level" else level,
                15, sky, true, Gravity.RIGHT
            ))
            val details = "PM2.5: " + (if (pm25.isNaN()) "—" else String.format(java.util.Locale.US, "%.1f", pm25)) +
                "  •  PM10: " + (if (pm10.isNaN()) "—" else String.format(java.util.Locale.US, "%.1f", pm10)) +
                "  •  گردوغبار: " + (if (dust.isNaN()) "—" else String.format(java.util.Locale.US, "%.1f", dust))
            airCard.addView(label(details, 11, muted, false, Gravity.RIGHT))
            content.addView(airCard, lp(-1, -2, 12))
        }

        val advice = when {
            code >= 95 -> "هشدار: احتمال رعدوبرق؛ در فضای باز احتیاط کن."
            code in 61..67 || code in 80..82 -> "بارندگی پیش‌بینی می‌شود؛ چتر همراه داشته باش."
            code in 71..77 || code in 85..86 -> "هوای برفی است؛ مراقب لغزندگی مسیر باش."
            c.optDouble("wind_gusts_10m") >= 45 -> "باد شدید است؛ در فضای باز مراقب باش."
            c.optDouble("apparent_temperature") >= 35 -> "هوا بسیار گرم است؛ آب کافی بنوش و در سایه بمان."
            c.optDouble("apparent_temperature") <= 0 -> "هوا سرد است؛ لباس گرم بپوش."
            else -> "شرایط هوا نسبتاً مناسب است؛ پیش‌بینی ساعتی را هم بررسی کن."
        }
        val adviceCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 12, 16, 12)
            background = rounded(Color.rgb(255, 247, 230), 18)
        }
        adviceCard.addView(label("پیشنهاد هوشمند زیج", 16, ink, true, Gravity.RIGHT))
        adviceCard.addView(label(advice, 13, ink, false, Gravity.RIGHT))
        content.addView(adviceCard, lp(-1, -2, 10))


        val alerts = ArrayList<String>()
        val dailyDates=d.optJSONArray("time"); val dailyHigh=d.optJSONArray("temperature_2m_max")
        val dailyLow=d.optJSONArray("temperature_2m_min"); val dailyRain=d.optJSONArray("precipitation_probability_max")
        if(dailyDates!=null && dailyHigh!=null && dailyLow!=null && dailyRain!=null) {
            for(i in 0 until minOf(dailyDates.length(),3)) {
                val dateLabel=if(i==0)"امروز" else jalaliDate(dailyDates.optString(i))
                if(dailyRain.optInt(i)>=60)alerts.add("🌧️ $dateLabel: احتمال بارش ${dailyRain.optInt(i)}٪")
                if(dailyLow.optDouble(i)<=0.0)alerts.add("❄️ $dateLabel: احتمال یخبندان؛ کمینه ${dailyLow.optDouble(i).toInt()}°")
                if(dailyHigh.optDouble(i)>=35.0)alerts.add("🔥 $dateLabel: گرمای شدید؛ بیشینه ${dailyHigh.optDouble(i).toInt()}°")
            }
        }
        if(c.optDouble("wind_gusts_10m")>=50.0)alerts.add("💨 تندباد شدید در حال حاضر؛ مراقب فضای باز باش.")
        if(code>=95)alerts.add("⛈️ رعدوبرق پیش‌بینی‌شده؛ از فضای باز و نقاط مرتفع دوری کن.")
        if(alerts.isNotEmpty()) {
            val alertCard=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(15,12,15,12);background=rounded(Color.rgb(255,239,232),18) }
            alertCard.addView(label("هشدارهای هوشمند زیج",16,Color.rgb(153,66,42),true,Gravity.RIGHT))
            alerts.distinct().forEach { alertCard.addView(label("• $it",12,ink,false,Gravity.RIGHT)) }
            content.addView(alertCard,lp(-1,-2,10))
        }

        content.addView(
            label("پیش‌بینی روزانه؛ برای دیدن ساعت‌ها یک روز را انتخاب کن", 17, ink, true, Gravity.RIGHT),
            lp(-1, -2, 20, 8)
        )

        val dates = d.getJSONArray("time")
        val dc = d.getJSONArray("weather_code")
        val low = d.getJSONArray("temperature_2m_min")
        val high = d.getJSONArray("temperature_2m_max")
        val chance = d.getJSONArray("precipitation_probability_max")
        val hourlyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val dayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val dayButtons = ArrayList<TextView>()

        fun selectDay(index: Int) {
            for (j in dayButtons.indices) {
                dayButtons[j].background = rounded(if (j == index) orange else Color.WHITE, 15)
                dayButtons[j].setTextColor(if (j == index) Color.WHITE else ink)
            }
            renderHourlyForecast(dates.getString(index), c.optString("time"), h, hourlyContainer)
        }

        for (i in 0 until minOf(7, dates.length())) {
            val dayButton = TextView(this).apply {
                text = jalaliDate(dates.getString(i)) + "\n" +
                    icon(dc.getInt(i), true) + "  " +
                    low.getDouble(i).toInt() + "° / " +
                    high.getDouble(i).toInt() + "°\n" +
                    "بارش " + chance.getInt(i) + "٪"
                textSize = 12f
                gravity = Gravity.CENTER
                typeface = persianFont
                setPadding(12, 10, 12, 10)
                background = rounded(Color.WHITE, 15)
                setTextColor(ink)
                setOnClickListener { selectDay(i) }
            }
            dayButtons.add(dayButton)
            dayRow.addView(dayButton, LinearLayout.LayoutParams(dp(116), -2).apply {
                rightMargin = dp(8)
            })
        }

        content.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(dayRow)
        })
        content.addView(label("پیش‌بینی ساعتی", 18, ink, true, Gravity.RIGHT), lp(-1, -2, 18, 6))
        content.addView(hourlyContainer, lp(-1, -2, 0, 8))
        if (dayButtons.isNotEmpty()) selectDay(0)

        content.addView(
            label("داده‌های جهانی هواشناسی • Open-Meteo", 11, muted, false, Gravity.CENTER),
            lp(-1, -2, 16)
        )
    }


    private fun renderHourlyForecast(
        selectedDate: String,
        currentTime: String,
        hourly: JSONObject,
        target: LinearLayout
    ) {
        target.removeAllViews()
        val times = hourly.getJSONArray("time")
        val temps = hourly.getJSONArray("temperature_2m")
        val rains = hourly.getJSONArray("precipitation_probability")
        val codes = hourly.getJSONArray("weather_code")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val today = currentTime.substringBefore('T')
        var shown = 0

        for (i in 0 until times.length()) {
            val time = times.getString(i)
            if (!time.startsWith(selectedDate)) continue
            if (selectedDate == today && time < currentTime) continue
            val hour = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(9, 10, 9, 10)
                background = rounded(Color.WHITE, 15)
                addView(label(time.substringAfter('T'), 12, muted, false, Gravity.CENTER))
                addView(label(icon(codes.getInt(i), hourly.optJSONArray("is_day")?.optInt(i, 1) == 1), 24, ink, false, Gravity.CENTER))
                addView(label(temps.getDouble(i).toInt().toString() + "°", 17, ink, true, Gravity.CENTER))
                addView(label("بارش " + rains.getInt(i) + "٪", 10, muted, false, Gravity.CENTER))
            }
            row.addView(hour, LinearLayout.LayoutParams(dp(82), -2).apply { rightMargin = dp(7) })
            shown++
        }

        if (shown == 0) {
            target.addView(label("اطلاعات ساعتی برای این روز موجود نیست.", 13, muted, false, Gravity.CENTER))
        } else {
            target.addView(HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = false
                addView(row)
            })
            target.addView(label(
                if (selectedDate == today) "ساعت‌های باقی‌مانده امروز" else "نمایش کامل ۲۴ ساعت این روز",
                11, muted, false, Gravity.CENTER
            ), lp(-1, -2, 5))
        }
    }

    private fun jalaliDate(isoDate: String): String {
        return try {
            val parts = isoDate.split("-")
            if (parts.size != 3) return isoDate
            val gyFull = parts[0].toInt()
            val gm = parts[1].toInt() - 1
            val gd = parts[2].toInt() - 1
            val monthDays = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
            val gy = gyFull - 1600
            var dayNo = 365 * gy + (gy + 3) / 4 - (gy + 99) / 100 + (gy + 399) / 400
            dayNo += monthDays[gm] + gd
            if (gm > 1 && (gyFull % 4 == 0 && (gyFull % 100 != 0 || gyFull % 400 == 0))) dayNo++
            var jDayNo = dayNo - 79
            val jNp = jDayNo / 12053
            jDayNo %= 12053
            var jy = 979 + 33 * jNp + 4 * (jDayNo / 1461)
            jDayNo %= 1461
            if (jDayNo >= 366) {
                jy += (jDayNo - 1) / 365
                jDayNo = (jDayNo - 1) % 365
            }
            val jm: Int
            val jd: Int
            if (jDayNo < 186) {
                jm = 1 + jDayNo / 31
                jd = 1 + jDayNo % 31
            } else {
                jm = 7 + (jDayNo - 186) / 30
                jd = 1 + (jDayNo - 186) % 30
            }
            val months = arrayOf("فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
                "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند")
            persianDigits(jd.toString() + " " + months[jm - 1] + " " + jy.toString())
        } catch (_: Exception) {
            isoDate
        }
    }

    private fun persianDigits(value: String): String {
        val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
        return value.map { ch ->
            if (ch in '0'..'9') digits[ch - '0'] else ch
        }.joinToString("")
    }

    private fun windDirectionText(degrees: Int): String {
        val directions = arrayOf("شمال", "شمال‌شرق", "شرق", "جنوب‌شرق",
            "جنوب", "جنوب‌غرب", "غرب", "شمال‌غرب")
        val index = (((degrees % 360 + 360) % 360 + 22.5) / 45.0).toInt() % 8
        return directions[index]
    }

    private fun metric(title: String, value: String, emoji: String) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(5, 14, 5, 14)
            background = rounded(surface, 18)

            addView(label(emoji, 22, ink, false, Gravity.CENTER))
            addView(label(value, 15, ink, true, Gravity.CENTER))
            addView(label(title, 10, muted, false, Gravity.CENTER))
        }

    private fun label(
        value: String,
        size: Int,
        color: Int,
        bold: Boolean,
        gravityValue: Int
    ) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        gravity = gravityValue
        typeface = if (bold) {
            Typeface.create(persianFont, Typeface.BOLD)
        } else {
            persianFont
        }
        textDirection = View.TEXT_DIRECTION_FIRST_STRONG
        setPadding(3, 5, 3, 5)
    }

    private fun rounded(color: Int, radius: Int) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun lp(w: Int, h: Int, top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(w, h).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
        }

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    private fun getJson(address: String): JSONObject {
        val conn = URL(address).openConnection() as HttpURLConnection
        conn.connectTimeout = 12000
        conn.readTimeout = 12000
        conn.setRequestProperty("User-Agent", "ZejWeather/1.0")

        return try {
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    private fun icon(code: Int, day: Boolean) = when (code) {
        0 -> if (day) "☀️" else "🌙"
        1, 2 -> if (day) "🌤️" else "☁️"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 56, 57 -> "🌦️"
        61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
        71, 73, 75, 77 -> "❄️"
        85, 86 -> "🌨️"
        95, 96, 99 -> "⛈️"
        else -> "🌡️"
    }

    private fun description(code: Int) = when (code) {
        0 -> "آسمان صاف"
        1, 2 -> "کمی تا نیمه‌ابری"
        3 -> "ابری"
        45, 48 -> "مه‌آلود"
        51, 53, 55, 56, 57 -> "نم‌نم باران"
        61, 63, 65, 66, 67 -> "بارانی"
        71, 73, 75, 77 -> "برفی"
        80, 81, 82 -> "رگبار باران"
        85, 86 -> "رگبار برف"
        95, 96, 99 -> "رعدوبرق"
        else -> "وضعیت متغیر"
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }
}

private class WeatherAnimationView(
    context: Context,
    private val weatherCode: Int,
    private val isDay: Boolean
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    private val xs = FloatArray(24) {
        i -> ((i * 37 + 13) % 100) / 100f
    }

    private val ys = FloatArray(24) {
        i -> ((i * 53 + 7) % 100) / 100f
    }

    private val rain =
        weatherCode in 51..67 || weatherCode in 80..82

    private val snow =
        weatherCode in 71..77 || weatherCode in 85..86

    private val storm = weatherCode >= 95

    private val cloudy =
        weatherCode in 1..3 ||
        weatherCode in 45..48 ||
        rain || snow || storm

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()

        if (w <= 0f || h <= 0f) return

        val t = SystemClock.uptimeMillis()
        val unit = minOf(w, h)

        if (isDay && !cloudy) {
            drawSun(canvas, w * 0.5f, h * 0.52f, unit * 0.22f, t)
        }

        if (cloudy) {
            val drift =
                ((t % 12000L).toFloat() / 12000f) * w * 0.18f

            drawCloud(canvas, w * 0.48f + drift, h * 0.43f, unit * 0.22f)

            if (weatherCode == 2 || weatherCode == 3 || rain || snow || storm) {
                drawCloud(canvas, w * 0.25f - drift * 0.35f, h * 0.58f, unit * 0.15f)
            }
        }

        if (rain) drawRain(canvas, w, h, t)
        if (snow) drawSnow(canvas, w, h, t)
        if (storm) drawLightning(canvas, w, h, t)

        if (!isDay && !cloudy) {
            drawMoon(canvas, w * 0.5f, h * 0.5f, unit * 0.19f)
        }

        postInvalidateDelayed(55L)
    }

    private fun drawSun(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        time: Long
    ) {
        val rotation = (time % 9000L).toFloat() / 9000f * 6.28318f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.argb(210, 255, 246, 190)

        for (i in 0 until 12) {
            val a = rotation + i * 0.5236f

            val x1 = cx + cos(a) * r * 1.25f
            val y1 = cy + sin(a) * r * 1.25f
            val x2 = cx + cos(a) * r * 1.62f
            val y2 = cy + sin(a) * r * 1.62f

            canvas.drawLine(x1, y1, x2, y2, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(255, 225, 133)
        canvas.drawCircle(cx, cy, r, paint)

        paint.color = Color.argb(70, 255, 255, 255)
        canvas.drawCircle(cx - r * 0.25f, cy - r * 0.25f, r * 0.55f, paint)
    }

    private fun drawMoon(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.rgb(255, 239, 190)
        canvas.drawCircle(cx, cy, r, paint)

        paint.color = Color.rgb(220, 137, 83)
        canvas.drawCircle(cx + r * 0.42f, cy - r * 0.25f, r * 0.86f, paint)
    }

    private fun drawCloud(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(225, 255, 250, 239)

        canvas.drawCircle(cx - r * 0.55f, cy, r * 0.55f, paint)
        canvas.drawCircle(cx, cy - r * 0.28f, r * 0.72f, paint)
        canvas.drawCircle(cx + r * 0.58f, cy, r * 0.52f, paint)

        canvas.drawRoundRect(
            cx - r,
            cy - r * 0.05f,
            cx + r,
            cy + r * 0.48f,
            r * 0.28f,
            r * 0.28f,
            paint
        )
    }

    private fun drawRain(
        canvas: Canvas,
        w: Float,
        h: Float,
        time: Long
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.8f
        paint.strokeCap = Paint.Cap.ROUND
        paint.color = Color.argb(220, 226, 246, 255)

        for (i in xs.indices) {
            val x = w * (0.12f + xs[i] * 0.76f)

            val phase =
                (ys[i] + (time % 1050L).toFloat() / 1050f) % 1f

            val y = h * (0.48f + phase * 0.48f)

            canvas.drawLine(x, y, x - 5f, y + 11f, paint)
        }
    }

    private fun drawSnow(
        canvas: Canvas,
        w: Float,
        h: Float,
        time: Long
    ) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(235, 255, 255, 255)

        for (i in xs.indices) {
            val phase =
                (ys[i] + (time % 5200L).toFloat() / 5200f) % 1f

            val sway =
                sin((time / 700f + i).toDouble()).toFloat() * 8f

            canvas.drawCircle(
                w * (0.12f + xs[i] * 0.76f) + sway,
                h * (0.48f + phase * 0.48f),
                2.5f + (i % 3),
                paint
            )
        }
    }

    private fun drawLightning(
        canvas: Canvas,
        w: Float,
        h: Float,
        time: Long
    ) {
        val phase = time % 4300L

        if (phase < 180L) {
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(55, 255, 255, 255)
            canvas.drawRect(0f, 0f, w, h, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.strokeJoin = Paint.Join.ROUND
            paint.color = Color.rgb(255, 246, 190)

            val path = Path().apply {
                moveTo(w * 0.57f, h * 0.43f)
                lineTo(w * 0.48f, h * 0.67f)
                lineTo(w * 0.55f, h * 0.67f)
                lineTo(w * 0.45f, h * 0.91f)
            }

            canvas.drawPath(path, paint)
        }
    }
}