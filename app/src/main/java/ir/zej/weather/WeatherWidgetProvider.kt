package ir.zej.weather

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class WeatherWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateAll(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val manager = AppWidgetManager.getInstance(context)
            updateAll(context, manager, manager.getAppWidgetIds(
                android.content.ComponentName(context, WeatherWidgetProvider::class.java)
            ))
        }
    }

    companion object {
        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val prefs = context.getSharedPreferences("zej_weather", Context.MODE_PRIVATE)
            val city = prefs.getString("widget_city", "تهران") ?: "تهران"
            val temp = prefs.getString("widget_temp", "--°") ?: "--°"
            val desc = prefs.getString("widget_desc", "برای دریافت هوا برنامه را باز کن") ?: ""
            val icon = prefs.getString("widget_icon", "🌤️") ?: "🌤️"
            val updated = prefs.getString("widget_updated", "") ?: ""
            for (id in ids) {
                val views = RemoteViews(context.packageName, R.layout.widget_weather)
                views.setTextViewText(R.id.widget_city, city)
                views.setTextViewText(R.id.widget_temp, temp)
                views.setTextViewText(R.id.widget_desc, desc)
                views.setTextViewText(R.id.widget_icon, icon)
                views.setTextViewText(R.id.widget_updated, if (updated.isBlank()) "زیج • لمس برای باز کردن" else "به‌روزرسانی: $updated")
                val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
                if (launch != null) {
                    val pending = PendingIntent.getActivity(context, 0, launch,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    views.setOnClickPendingIntent(R.id.widget_root, pending)
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
