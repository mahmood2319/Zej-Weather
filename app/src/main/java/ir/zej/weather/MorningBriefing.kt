package ir.zej.weather

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.Executors

object MorningBriefingScheduler {
    fun schedule(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, MorningBriefingReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, 530, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 5)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.timeInMillis, AlarmManager.INTERVAL_DAY, pending)
    }
}

class MorningBriefingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Executors.newSingleThreadExecutor().execute {
            try {
                val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
                val city = prefs.getString("city", "شهر انتخابی") ?: "شهر انتخابی"
                val lat = java.lang.Double.longBitsToDouble(prefs.getLong("latitude", java.lang.Double.doubleToRawLongBits(35.6892)))
                val lon = java.lang.Double.longBitsToDouble(prefs.getLong("longitude", java.lang.Double.doubleToRawLongBits(51.3890)))
                val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                if (prefs.getString("morning_briefing_date", "") == today) return@execute
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m,wind_gusts_10m&hourly=precipitation_probability,temperature_2m,weather_code&daily=temperature_2m_min,temperature_2m_max,precipitation_probability_max&forecast_days=1&timezone=auto"
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                val data = try { JSONObject(connection.inputStream.bufferedReader().use { it.readText() }) } finally { connection.disconnect() }
                val current = data.getJSONObject("current")
                val hourly = data.getJSONObject("hourly")
                val daily = data.getJSONObject("daily")
                val temp = current.optDouble("temperature_2m").toInt()
                val feels = current.optDouble("apparent_temperature").toInt()
                val wind = current.optDouble("wind_gusts_10m").toInt()
                val nowHour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                val times = hourly.optJSONArray("time")
                val rain = hourly.optJSONArray("precipitation_probability")
                var rainChance = 0
                if (times != null && rain != null) {
                    for (i in 0 until minOf(times.length(), rain.length())) {
                        val hour = times.optString(i).substringAfter('T', "00:00").substringBefore(':').toIntOrNull() ?: -1
                        if (hour in nowHour..(nowHour + 2)) rainChance = maxOf(rainChance, rain.optInt(i))
                    }
                }
                val low = daily.optJSONArray("temperature_2m_min")?.optDouble(0) ?: 99.0
                val code = current.optInt("weather_code")
                val notes = ArrayList<String>()
                if (feels <= 5) notes.add("لباس گرم بپوش")
                if (rainChance >= 40 || code in 51..67 || code in 80..82) notes.add("چتر همراه داشته باش")
                if (low <= 0.0) notes.add("احتمال یخبندان؛ مراقب لغزندگی مسیر باش")
                if (wind >= 50) notes.add("باد شدید؛ در فضای باز احتیاط کن")
                val summary = buildString {
                    append("$city: دما $temp°، دمای احساسی $feels°.")
                    append(" احتمال بارش در ساعات نزدیک: $rainChance٪.")
                    if (notes.isNotEmpty()) append(" " + notes.distinct().joinToString("؛ ") + ".")
                    else append(" شرایط را پیش از حرکت بررسی کن.")
                }
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= 26) {
                    manager.createNotificationChannel(NotificationChannel("zej_morning", "گزارش صبحگاهی زیج", NotificationManager.IMPORTANCE_DEFAULT))
                }
                val open = PendingIntent.getActivity(context, 531, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
                val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(context, "zej_morning") else android.app.Notification.Builder(context)
                val notification = builder
                    .setSmallIcon(context.applicationInfo.icon)
                    .setContentTitle("زیج | قبل از خروج از خانه")
                    .setContentText(summary)
                    .setStyle(android.app.Notification.BigTextStyle().bigText(summary))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
                manager.notify(530, notification)
                prefs.edit().putString("morning_briefing_date", today).apply()
            } catch (_: Exception) {
                // A failed network request must not mark the daily briefing as delivered.
            } finally {
                pending.finish()
            }
        }
    }
}

class MorningBriefingBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED || intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED || intent?.action == Intent.ACTION_TIME_CHANGED || intent?.action == Intent.ACTION_TIMEZONE_CHANGED) {
            MorningBriefingScheduler.schedule(context)
            WeatherLockCardScheduler.schedule(context)
        }
    }
}
