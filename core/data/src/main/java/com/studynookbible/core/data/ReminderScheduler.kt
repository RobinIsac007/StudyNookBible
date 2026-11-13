package com.studynookbible.core.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.room.Room
import com.studynookbible.core.domain.ReminderController
import com.studynookbible.core.domain.ReminderSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar

object ReminderScheduler {
    const val ACTION = "com.studynookbible.READING_REMINDER"
    const val ACTION_SNOOZE = "com.studynookbible.SNOOZE_READING_REMINDER"
    fun schedule(context: Context, settings: ReminderSettings) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        context.getSharedPreferences("reading_reminders",Context.MODE_PRIVATE).edit().putInt("snooze",settings.snoozeMinutes.coerceIn(1,60)).apply()
        val intent = Intent(context, ReadingReminderReceiver::class.java).setAction(ACTION)
        val pending = PendingIntent.getBroadcast(context, 8102, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        alarm.cancel(pending)
        if (!settings.enabled) return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(settings.hour.coerceIn(0,23),settings.minute.coerceIn(0,59))
        var attempts=0
        while (attempts<8) {
            val day=next.dayOfWeek.value % 7 // Sunday=0
            val enabled=settings.daysMask and (1 shl day) != 0
            if (enabled && next.isAfter(now)) break
            next=next.plusDays(1).withHour(settings.hour.coerceIn(0,23)).withMinute(settings.minute.coerceIn(0,59))
            attempts++
        }
        if (settings.daysMask==0) return
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),pending)
    }
}

class ReadingReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ReminderScheduler.ACTION_SNOOZE) {
            val minutes=context.getSharedPreferences("reading_reminders",Context.MODE_PRIVATE).getInt("snooze",10).coerceIn(1,60)
            val alarm=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val next=PendingIntent.getBroadcast(context,8102,Intent(context,ReadingReminderReceiver::class.java).setAction(ReminderScheduler.ACTION),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+minutes*60_000L,next)
            return
        }
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED || intent?.action == Intent.ACTION_TIMEZONE_CHANGED || intent?.action == Intent.ACTION_TIME_CHANGED) {
            val pending = goAsync()
            CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {
                try {
                    val db = Room.databaseBuilder(context,PersonalDatabase::class.java,"user_data.db").addMigrations(PersonalDatabaseMigration.MIGRATION_1_2, PersonalDatabaseMigration.MIGRATION_2_3).build()
                    ReminderScheduler.schedule(context,db.phaseDao().reminder().first()?.let { ReminderSettings(it.enabled,it.hour,it.minute,it.daysMask,it.snoozeMinutes) } ?: ReminderSettings())
                    db.close()
                } finally { pending.finish() }
            }
            return
        }
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT>=26) manager.createNotificationChannel(NotificationChannel("reading_reminders","Reading reminders",NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(context,8103,Intent().setClassName(context.packageName,context.packageName+".MainActivity").putExtra("open_plans",true),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val snooze=PendingIntent.getBroadcast(context,8104,Intent(context,ReadingReminderReceiver::class.java).setAction(ReminderScheduler.ACTION_SNOOZE),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification=NotificationCompat.Builder(context,"reading_reminders").setSmallIcon(android.R.drawable.ic_menu_today).setContentTitle("Your reading is ready").setContentText("Open your plan when it works for you.").setContentIntent(open).addAction(0,"Snooze",snooze).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT).build()
        manager.notify(8102,notification)
        val pending=goAsync()
        CoroutineScope(SupervisorJob()+Dispatchers.IO).launch {
            try { val db=Room.databaseBuilder(context,PersonalDatabase::class.java,"user_data.db").addMigrations(PersonalDatabaseMigration.MIGRATION_1_2, PersonalDatabaseMigration.MIGRATION_2_3).build(); ReminderScheduler.schedule(context,db.phaseDao().reminder().first()?.let { ReminderSettings(it.enabled,it.hour,it.minute,it.daysMask,it.snoozeMinutes) } ?: ReminderSettings()); db.close() } finally { pending.finish() }
        }
    }
}

@Singleton
class AndroidReminderController @Inject constructor(@ApplicationContext private val context: Context) : ReminderController {
    override fun schedule(settings: ReminderSettings) = ReminderScheduler.schedule(context,settings)
}
