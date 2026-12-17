package ir.zej.weather

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var root: LinearLayout
    private lateinit var cityInput: EditText
    private lateinit var status: TextView
    private lateinit var content: LinearLayout

    private val ink = Color.rgb(53, 39, 31)
    private val muted = Color.rgb(132, 105, 83)
    private val orange = Color.rgb(205, 111, 55)
    private val cream = Color.rgb(250, 245, 235)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(43, 34, 29)
        window.navigationBarColor = Color.rgb(43, 34, 29)
        buildUi()
        loadWeatherAt("تهران", "ایران", 35.6892, 51.3890)
    }

    private fun buildUi() {
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 28)
            setBackgroundColor(cream)
        }
        scroll.addView(root)
        setContentView(scroll)

        root.addView(label("زیج", 31, ink, true, Gravity.CENTER))
        root.addView(label("هواشناسی جهان؛ همیشه همراه تو", 14, muted, false, Gravity.CENTER))

        cityInput = EditText(this).apply {
            hint = "نام شهر؛ مثلاً Berlin یا تهران"
            textSize = 15f
            setSingleLine(true)
            setTextColor(ink)
            setHintTextColor(muted)
            setPadding(16, 10, 16, 10)
            background = rounded(Color.WHITE, 18)
        }
        root.addView(cityInput, lp(-1, -2, 18))

        root.addView(Button(this).apply {
            text = "جست‌وجوی شهر"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(orange, 18)
            setOnClickListener {
                val q = cityInput.text.toString().trim()
                if (q.isNotEmpty()) searchCity(q)
            }
        }, lp(-1, 52, 8))

        status = label("در حال دریافت اطلاعات…", 13, muted, false, Gravity.CENTER)
        root.addView(status, lp(-1, -2, 10))

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(content, lp(-1, -2, 8))
    }

    private fun searchCity(query: String) {
        status.text = "در حال جست‌وجوی شهر در جهان…"
        io.execute {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val json = getJson(
                    "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=fa&format=json"
                )
                val places = json.optJSONArray("results")
                if (places == null || places.length() == 0) {
                    throw Exception("شهر پیدا نشد؛ نام انگلیسی را هم امتحان کن.")
                }

                val p = places.getJSONObject(0)
                val latitude = p.getDouble("latitude")
                val longitude = p.getDouble("longitude")
                val name = p.optString("name", query)
                val country = p.optString("country", "")

                runOnUiThread {
                    loadWeatherAt(name, country, latitude, longitude)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = e.message ?: "خطا در جست‌وجوی شهر"
                }
            }
        }
    }

    private fun loadWeatherAt(
        name: String,
        country: String,
        latitude: Double,
        longitude: Double
    ) {
        status.text = "در حال دریافت پیش‌بینی واقعی…"
        io.execute {
            try {
                val url =
                    "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,wind_speed_10m" +
                    "&hourly=temperature_2m,precipitation_probability,weather_code" +
                    "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
                    "&forecast_days=7&timezone=auto"

                val data = getJson(url)
                val c = data.getJSONObject("current")
                val h = data.getJSONObject("hourly")
                val d = data.getJSONObject("daily")
                val times = h.getJSONArray("time")

                var start = 0
                for (i in 0 until times.length()) {
                    if (times.getString(i) >= c.optString("time")) {
                        start = i
                        break
                    }
                }

                runOnUiThread {
                    showWeather(name, country, c, h, d, start)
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
        start: Int
    ) {
        content.removeAllViews()

        val code = c.optInt("weather_code")
        val day = c.optInt("is_day", 1) == 1

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(18, 22, 18, 24)
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(244, 194, 139),
                    Color.rgb(222, 130, 75),
                    Color.rgb(171, 91, 57)
                )
            ).apply {
                cornerRadius = dp(26).toFloat()
            }
        }

        hero.addView(label("$name  $country", 21, Color.WHITE, true, Gravity.CENTER))
        hero.addView(
            label(c.optString("time").replace('T', ' '), 12, Color.WHITE, false, Gravity.CENTER)
        )
        hero.addView(label(icon(code, day), 58, Color.WHITE, false, Gravity.CENTER))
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
        metrics.addView(
            metric("سرعت باد", c.optDouble("wind_speed_10m").toInt().toString() + " km/h", "🌬️"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        metrics.addView(
            metric("بارش فعلی", c.optDouble("precipitation").toString() + " mm", "🌧️"),
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        content.addView(metrics, lp(-1, -2, 12))

        content.addView(
            label("پیش‌بینی ساعتی", 18, ink, true, Gravity.RIGHT),
            lp(-1, -2, 20, 8)
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val ht = h.getJSONArray("time")
        val temps = h.getJSONArray("temperature_2m")
        val rains = h.getJSONArray("precipitation_probability")
        val codes = h.getJSONArray("weather_code")

        for (i in start until minOf(start + 12, ht.length())) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(10, 10, 10, 10)
                background = rounded(Color.WHITE, 16)

                addView(
                    label(ht.getString(i).substringAfter('T'), 12, muted, false, Gravity.CENTER)
                )
                addView(label(icon(codes.getInt(i), true), 25, ink, false, Gravity.CENTER))
                addView(
                    label(temps.getDouble(i).toInt().toString() + "°",
                        17, ink, true, Gravity.CENTER)
                )
                addView(
                    label(rains.getInt(i).toString() + "٪", 11, muted, false, Gravity.CENTER)
                )
            }
            row.addView(
                item,
                LinearLayout.LayoutParams(dp(76), -2).apply {
                    rightMargin = dp(8)
                }
            )
        }

        content.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        })

        content.addView(
            label("پیش‌بینی ۷ روز آینده", 18, ink, true, Gravity.RIGHT),
            lp(-1, -2, 20, 8)
        )

        val dates = d.getJSONArray("time")
        val dc = d.getJSONArray("weather_code")
        val low = d.getJSONArray("temperature_2m_min")
        val high = d.getJSONArray("temperature_2m_max")
        val chance = d.getJSONArray("precipitation_probability_max")

        for (i in 0 until minOf(7, dates.length())) {
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(12, 10, 12, 10)
                background = rounded(Color.WHITE, 15)

                addView(
                    label(dates.getString(i), 12, muted, false, Gravity.CENTER),
                    LinearLayout.LayoutParams(0, -2, 1.3f)
                )
                addView(
                    label(icon(dc.getInt(i), true), 24, ink, false, Gravity.CENTER),
                    LinearLayout.LayoutParams(0, -2, 0.7f)
                )
                addView(
                    label(
                        low.getDouble(i).toInt().toString() + "° / " +
                        high.getDouble(i).toInt() + "°",
                        14, ink, true, Gravity.CENTER
                    ),
                    LinearLayout.LayoutParams(0, -2, 1.2f)
                )
                addView(
                    label("☔ " + chance.getInt(i) + "٪", 12, muted, false, Gravity.CENTER),
                    LinearLayout.LayoutParams(0, -2, 1f)
                )
            }
            content.addView(line, lp(-1, -2, 5))
        }

        content.addView(
            label("داده‌های جهانی هواشناسی • Open-Meteo", 11, muted, false, Gravity.CENTER),
            lp(-1, -2, 16)
        )
    }

    private fun metric(title: String, value: String, emoji: String) =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(4, 12, 4, 12)
            background = rounded(Color.WHITE, 17)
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
        if (bold) setTypeface(null, Typeface.BOLD)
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
