package com.purenica.wirdi

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import java.time.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

object Reminders {
    fun schedule(context: Context,hour: Int) {
        val wm=WorkManager.getInstance(context)
        wm.cancelUniqueWork("daily-reminder")
        if(hour !in 0..23)return
        val now=ZonedDateTime.now(); var next=now.withHour(hour).withMinute(0).withSecond(0).withNano(0)
        if(!next.isAfter(now))next=next.plusDays(1)
        wm.enqueueUniqueWork("daily-reminder",ExistingWorkPolicy.REPLACE,OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(Duration.between(now,next).toMillis(),TimeUnit.MILLISECONDS).build())
    }
}
class ReminderWorker(c: Context,p: WorkerParameters):CoroutineWorker(c,p) {
    override suspend fun doWork():Result {
        val prefs=applicationContext.settings.data.first(); val hour=prefs[Keys.reminder]?:-1
        if(hour<0)return Result.success()
        val ar=prefs[Keys.language]=="ar"
        if(Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(applicationContext,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) {
            val manager=applicationContext.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("wird","Wird",NotificationManager.IMPORTANCE_DEFAULT))
            val pending=PendingIntent.getActivity(applicationContext,0,Intent(applicationContext,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
            manager.notify(1,NotificationCompat.Builder(applicationContext,"wird").setSmallIcon(com.purenica.wirdi.R.drawable.ic_wirdi).setContentTitle("وِردي · Wirdi").setContentText(if(ar)"حان وقت وردك اليومي 🌿" else "Prenez un moment pour votre Wird 🌿").setContentIntent(pending).setAutoCancel(true).build())
        }
        // A separate enqueue avoids replacing this still-running unique work.
        val now=ZonedDateTime.now();var next=now.withHour(hour).withMinute(0).withSecond(0).withNano(0);if(!next.isAfter(now))next=next.plusDays(1)
        WorkManager.getInstance(applicationContext).enqueueUniqueWork("daily-reminder",ExistingWorkPolicy.APPEND_OR_REPLACE,OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(Duration.between(now,next).toMillis(),TimeUnit.MILLISECONDS).build())
        return Result.success()
    }
}
