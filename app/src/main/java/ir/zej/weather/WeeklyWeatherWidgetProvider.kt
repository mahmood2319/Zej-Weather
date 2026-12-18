package ir.zej.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray

class WeeklyWeatherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val manager = AppWidgetManager.getInstance(context)
            updateAll(context, manager, manager.getAppWidgetIds(
                ComponentName(context, WeeklyWeatherWidgetProvider::class.java)
            ))
        }
    }

    companion object {
        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
            val city = prefs.getString("widget_city", "تهران") ?: "تهران"
            val forecast = try { JSONArray(prefs.getString("widget_weekly", "[]") ?: "[]") } catch (_: Exception) { JSONArray() }
            val rowIds = intArrayOf(R.id.weekly_day_1, R.id.weekly_day_2, R.id.weekly_day_3,
                R.id.weekly_day_4, R.id.weekly_day_5, R.id.weekly_day_6, R.id.weekly_day_7)
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_weekly_weather)
                views.setTextViewText(R.id.weekly_city, "پیش‌بینی هفتگی $city")
                for (i in rowIds.indices) {
                    if (i < forecast.length()) {
                        val day = forecast.optJSONObject(i)
                        if (day != null) {
                            val line = day.optString("date") + "     " + day.optString("icon") +
                                "     " + day.optInt("low") + "° / " + day.optInt("high") + "°" +
                                "     بارش " + day.optInt("rain") + "٪"
                            views.setTextViewText(rowIds[i], line)
                            views.setViewVisibility(rowIds[i], View.VISIBLE)
                        }
                    } else {
                        views.setViewVisibility(rowIds[i], View.GONE)
                    }
                }
                val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                if (launch != null) {
                    val pending = PendingIntent.getActivity(context, 1000 + id, launch,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    views.setOnClickPendingIntent(R.id.weekly_root, pending)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
