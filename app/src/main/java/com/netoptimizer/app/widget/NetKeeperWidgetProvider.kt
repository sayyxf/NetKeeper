package com.netoptimizer.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.netoptimizer.app.MainActivity
import com.netoptimizer.app.R
import com.netoptimizer.app.service.NetworkGuardianService

/** Home screen widget with live status and a start/stop toggle. */
class NetKeeperWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { widgetId -> updateWidget(context, appWidgetManager, widgetId) }
    }

    companion object {
        fun updateAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context) ?: return
                val ids =
                    manager.getAppWidgetIds(
                        ComponentName(context, NetKeeperWidgetProvider::class.java),
                    )
                ids.forEach { widgetId -> updateWidget(context, manager, widgetId) }
            }
        }

        private fun isActive(context: Context): Boolean {
            val prefs = context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
            val flag = prefs.getBoolean(NetworkGuardianService.KEY_ENABLED, false)
            val heartbeat = prefs.getLong(NetworkGuardianService.KEY_HEARTBEAT, 0L)
            return flag &&
                (
                    heartbeat == 0L ||
                        System.currentTimeMillis() - heartbeat <= NetworkGuardianService.HEARTBEAT_STALE_MS
                )
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val prefs = context.getSharedPreferences(NetworkGuardianService.PREFS, Context.MODE_PRIVATE)
            val active = isActive(context)
            val rawStatus = prefs.getString(NetworkGuardianService.KEY_LAST_STATUS, "READY") ?: "READY"
            val outage = active && rawStatus == "OUTAGE"
            val status =
                when {
                    !active -> context.getString(R.string.widget_idle)
                    outage -> context.getString(R.string.widget_status_outage)
                    else -> rawStatus
                }
            val latency = prefs.getString(NetworkGuardianService.KEY_LAST_LATENCY, "") ?: ""
            val score = prefs.getInt(NetworkGuardianService.KEY_SCORE, 0)
            val total = prefs.getInt(NetworkGuardianService.KEY_TOTAL, 0)
            val detail =
                when {
                    !active -> context.getString(R.string.widget_tap_start)
                    outage -> context.getString(R.string.widget_outage_protected)
                    total == 0 -> context.getString(R.string.widget_waiting)
                    else ->
                        context.getString(
                            R.string.widget_detail_format,
                            latency.ifBlank { "—" },
                            score,
                        )
                }

            val views = RemoteViews(context.packageName, R.layout.widget_netkeeper)
            views.setTextViewText(R.id.widget_title, context.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_status, status)
            views.setTextViewText(R.id.widget_detail, detail)
            views.setTextViewText(
                R.id.widget_toggle,
                context.getString(if (active) R.string.widget_stop else R.string.widget_start),
            )

            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val openIntent =
                PendingIntent.getActivity(
                    context,
                    10,
                    Intent(context, MainActivity::class.java),
                    flags,
                )
            views.setOnClickPendingIntent(R.id.widget_root, openIntent)

            val serviceIntent = Intent(context, NetworkGuardianService::class.java)
            val toggleIntent =
                if (active) {
                    PendingIntent.getService(
                        context,
                        11,
                        serviceIntent.setAction(NetworkGuardianService.ACTION_STOP_KEEP_ALIVE),
                        flags,
                    )
                } else {
                    PendingIntent.getForegroundService(
                        context,
                        12,
                        serviceIntent.setAction(NetworkGuardianService.ACTION_START_KEEP_ALIVE),
                        flags,
                    )
                }
            views.setOnClickPendingIntent(R.id.widget_toggle, toggleIntent)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
