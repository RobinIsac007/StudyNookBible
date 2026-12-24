package com.studynookbible.feature.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.studynookbible.core.domain.LaunchExtras
import dagger.hilt.android.AndroidEntryPoint
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Home-screen widget: the verse of the day and today's plan reading. */
@AndroidEntryPoint
class TodayWidget : AppWidgetProvider() {
    @Inject lateinit var loader: TodayLoader

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                val views = views(context, loader.load(LocalDate.now()))
                ids.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }
    }

    private fun views(context: Context, content: TodayContent) = RemoteViews(context.packageName, R.layout.widget_today).apply {
        setTextViewText(R.id.widget_reference, content.reference)
        setTextViewText(R.id.widget_verse, content.verse)
        setOnClickPendingIntent(
            R.id.widget_verse_area,
            context.openApp(VERSE_REQUEST) {
                putExtra(LaunchExtras.BOOK, content.bookId)
                putExtra(LaunchExtras.CHAPTER, content.chapter)
                putExtra(LaunchExtras.VERSE, content.verseNumber)
                putExtra(LaunchExtras.EDITION, content.edition.id)
            },
        )
        val plan = content.plan
        val planText = if (plan == null) context.getString(R.string.widget_no_plan)
        else context.getString(if (plan.done) R.string.widget_plan_done else R.string.widget_plan_day, plan.day, plan.days, plan.reading)
        setTextViewText(R.id.widget_plan_title, plan?.title ?: context.getString(R.string.widget_plans))
        setTextViewText(R.id.widget_plan_text, planText)
        setViewVisibility(R.id.widget_plan_check, if (plan?.done == true) View.VISIBLE else View.GONE)
        setOnClickPendingIntent(R.id.widget_plan, context.openApp(PLANS_REQUEST) { putExtra(LaunchExtras.OPEN_PLANS, true) })
    }

    private fun Context.openApp(request: Int, extras: Intent.() -> Unit): PendingIntent {
        val intent = Intent().setClassName(packageName, "$packageName.MainActivity")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .apply(extras)
        return PendingIntent.getActivity(this, request, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    companion object {
        private const val VERSE_REQUEST = 8201
        private const val PLANS_REQUEST = 8202
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Redraws every Today widget, for example after reading in the app. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))
            if (ids.isNotEmpty()) context.sendBroadcast(
                Intent(context, TodayWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
            )
        }
    }
}
