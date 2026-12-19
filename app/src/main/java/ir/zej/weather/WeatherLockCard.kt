package ir.zej.weather

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object WeatherLockCardScheduler {
    private const val REQUEST_CODE = 541
    fun schedule(context: Context) {
        val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("lock_card_enabled", true)) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, WeatherLockCardReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        alarm.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            System.currentTimeMillis() + 60 * 60 * 1000L,
            2 * 60 * 60 * 1000L,
            pending
        )
    }

    fun cancel(context: Context) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE, Intent(context, WeatherLockCardReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        alarm.cancel(pending)
        pending.cancel()
    }
}

object WeatherLockCard {
    private const val CHANNEL_ID = "zej_lock_weather_v2"
    private const val NOTIFICATION_ID = 541

    fun publish(
        context: Context, city: String, temperature: Int, description: String,
        weatherIcon: String, high: Int, low: Int, rain: Int, updated: String
    ) {
        val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("lock_card_enabled", true)) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID, "کارت هواشناسی صفحه قفل", NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                this.description = "نمایش کارت رنگی وضعیت هوا روی صفحه قفل"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
            }
            manager.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val line = "$weatherIcon $temperature°  $description  |  بیشینه $high° • کمینه $low°  |  بارش $rain٪"
        val compact = RemoteViews(context.packageName, R.layout.lock_card_weather).apply {
            setTextViewText(R.id.weather_card_city, "زیج • $city")
            setTextViewText(R.id.weather_card_updated, if (updated.isNotBlank()) updated else "اکنون")
            setTextViewText(R.id.weather_card_icon, weatherIcon)
            setTextViewText(R.id.weather_card_temperature, "$temperature°")
            setTextViewText(R.id.weather_card_description, description)
            setTextViewText(R.id.weather_card_details, "بیشینه $high°   •   کمینه $low°   •   احتمال بارش $rain٪")
        }
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(context, CHANNEL_ID)
        } else {
            android.app.Notification.Builder(context)
        }
        val notificationBuilder = builder
            .setSmallIcon(context.applicationInfo.icon)
            .setContentTitle("زیج • $city")
            .setContentText(line)
            .setStyle(android.app.Notification.DecoratedCustomViewStyle())
            // Show the colorful RemoteViews in both collapsed and expanded states.
            // This restores the actual lock-screen card instead of leaving only a plain text row.
            .setCustomContentView(compact)
            .setCustomBigContentView(compact)
            .setContentIntent(open)
            .setCategory(android.app.Notification.CATEGORY_STATUS)
            .setPriority(android.app.Notification.PRIORITY_DEFAULT)
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (Build.VERSION.SDK_INT >= 31) {
            notificationBuilder.setForegroundServiceBehavior(android.app.Notification.FOREGROUND_SERVICE_DEFERRED)
        }
        manager.notify(NOTIFICATION_ID, notificationBuilder.build())
    }

    fun hide(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }
}

class WeatherLockCardReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("lock_card_enabled", true)) {
            WeatherLockCard.hide(context)
            return
        }
        val pending = goAsync()
        Executors.newSingleThreadExecutor().execute {
            try {
                val city = prefs.getString("city", "شهر انتخابی") ?: "شهر انتخابی"
                val lat = java.lang.Double.longBitsToDouble(prefs.getLong("latitude", java.lang.Double.doubleToRawLongBits(35.6892)))
                val lon = java.lang.Double.longBitsToDouble(prefs.getLong("longitude", java.lang.Double.doubleToRawLongBits(51.3890)))
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,is_day,weather_code&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=1&timezone=auto"
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                val data = try {
                    JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    connection.disconnect()
                }
                val current = data.getJSONObject("current")
                val daily = data.getJSONObject("daily")
                val code = current.optInt("weather_code")
                val day = current.optInt("is_day", 1) == 1
                val high = daily.optJSONArray("temperature_2m_max")?.optDouble(0)?.toInt() ?: current.optDouble("temperature_2m").toInt()
                val low = daily.optJSONArray("temperature_2m_min")?.optDouble(0)?.toInt() ?: current.optDouble("temperature_2m").toInt()
                val rain = daily.optJSONArray("precipitation_probability_max")?.optInt(0) ?: 0
                WeatherLockCard.publish(
                    context, city, current.optDouble("temperature_2m").toInt(),
                    weatherDescription(code), weatherEmoji(code, day), high, low, rain,
                    current.optString("time").substringAfter('T', "")
                )
            } catch (_: Exception) {
                // Keep the last successful lock-screen card when the network is unavailable.
            } finally {
                pending.finish()
            }
        }
    }

    private fun weatherDescription(code: Int): String = when (code) {
        0 -> "آسمان صاف"
        1, 2 -> "کمی ابری"
        3 -> "ابری"
        45, 48 -> "مه‌آلود"
        in 51..57 -> "نم‌نم باران"
        in 61..67, in 80..82 -> "بارانی"
        in 71..77, 85, 86 -> "برفی"
        95, 96, 99 -> "رعدوبرق"
        else -> "وضعیت هوا"
    }

    private fun weatherEmoji(code: Int, day: Boolean): String = when (code) {
        0 -> if (day) "☀️" else "🌙"
        1, 2 -> if (day) "🌤️" else "☁️"
        3, 45, 48 -> "☁️"
        in 51..67, in 80..82 -> "🌧️"
        in 71..77, 85, 86 -> "❄️"
        95, 96, 99 -> "⛈️"
        else -> "🌡️"
    }
}
