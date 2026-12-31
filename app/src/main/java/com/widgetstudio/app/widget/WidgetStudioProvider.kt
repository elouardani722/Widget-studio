package com.widgetstudio.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.widgetstudio.app.MainActivity
import com.widgetstudio.app.WidgetStudioApplication
import com.widgetstudio.app.R
import com.widgetstudio.app.data.WidgetProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WidgetStudioProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, manager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WidgetStudioProvider::class.java))
            updateWidgets(context, manager, ids)
        }
    }

    private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
        if (ids.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as WidgetStudioApplication
                val project = app.projectRepository.latest()
                withContext(Dispatchers.Main) {
                    ids.forEach { id -> manager.updateAppWidget(id, createViews(context, project)) }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun createViews(context: Context, project: WidgetProject?): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_studio)
        views.setTextViewText(R.id.widget_title, project?.title ?: context.getString(R.string.widget_empty_title))
        views.setTextViewText(R.id.widget_detail, project?.elements
            ?.filter { it.type == "TEXT" || it.type == "BATTERY" || it.type == "SHAPE" }
            ?.joinToString("  ·  ") { it.text }
            ?.take(90).orEmpty().ifBlank { context.getString(R.string.widget_empty_detail) })
        views.setInt(R.id.widget_root, "setBackgroundColor", project?.backgroundColor ?: Color.rgb(23, 32, 51))
        views.setTextColor(R.id.widget_title, project?.elements?.firstOrNull()?.color ?: Color.WHITE)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)
        return views
    }

    companion object {
        const val ACTION_REFRESH = "com.widgetstudio.app.action.REFRESH_WIDGETS"

        fun requestUpdate(context: Context) {
            context.sendBroadcast(
                Intent(context, WidgetStudioProvider::class.java).setAction(ACTION_REFRESH),
            )
        }
    }
}
