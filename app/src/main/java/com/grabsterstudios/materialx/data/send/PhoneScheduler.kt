package com.grabsterstudios.materialx.data.send

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.grabsterstudios.materialx.MainActivity
import com.grabsterstudios.materialx.MaterialXApp
import com.grabsterstudios.materialx.R
import com.grabsterstudios.materialx.data.XNotifications
import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.data.drafts.DraftSchedule
import com.grabsterstudios.materialx.data.drafts.DraftStore
import java.util.concurrent.TimeUnit
import androidx.work.BackoffPolicy

/**
 * Posts the phone holds for their time (D62): threads, replies and anything else X's own
 * scheduler won't take. Two triggers for the same unique work: a delayed WorkManager job (survives
 * reboots, but Doze can hold it back) and an alarm at the time that runs it at once. Whichever
 * comes first sends it; the other finds nothing left to do.
 */
class PhoneScheduler(private val context: Context, private val store: DraftStore) {

    /** Keeps [draft] on the phone until [at], to go out from [accountId]. */
    fun hold(draft: Draft, at: Long, accountId: String) {
        store.save(draft.copy(schedule = DraftSchedule(at, accountId), accountId = accountId, sending = false, updated = System.currentTimeMillis()))
        arm(draft.id, at)
    }

    /** Takes [id] off the schedule (edited, deleted, or sent now). The draft itself stays. */
    fun cancel(id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(work(id))
        context.getSystemService(AlarmManager::class.java).cancel(alarm(id))
    }

    /** Sends [id] right away (Send now under Scheduled). */
    fun sendNow(id: String) {
        val d = store[id] ?: return
        val s = d.schedule ?: return
        store.save(d.copy(schedule = s.copy(at = System.currentTimeMillis())))
        context.getSystemService(AlarmManager::class.java).cancel(alarm(id))
        enqueue(context, id, 0)
    }

    /** Re-arms every held post (after the app is updated; alarms don't survive that). */
    fun rearmAll() {
        store.drafts.value.forEach { d -> d.schedule?.let { if (!d.sending) arm(d.id, it.at) } }
    }

    private fun arm(id: String, at: Long) {
        val delay = (at - System.currentTimeMillis()).coerceAtLeast(0)
        enqueue(context, id, delay)
        // The alarm only nudges the work; Android may still batch it by a few minutes in Doze.
        context.getSystemService(AlarmManager::class.java)
            .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(id))
    }

    private fun alarm(id: String): PendingIntent = PendingIntent.getBroadcast(
        context, id.hashCode(),
        Intent(context, ScheduledAlarmReceiver::class.java).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val EXTRA_ID = "draft_id"
        const val CHANNEL = "posts"
        private fun work(id: String) = "scheduled-post-$id"

        internal fun enqueue(context: Context, id: String, delayMs: Long) {
            val b = OneTimeWorkRequestBuilder<ScheduledSendWorker>()
                .setInputData(workDataOf(EXTRA_ID to id))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            if (delayMs > 0) b.setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            else b.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            WorkManager.getInstance(context).enqueueUniqueWork(
                work(id), ExistingWorkPolicy.REPLACE, b.build(),
            )
        }

        fun createChannel(context: Context) {
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Scheduled posts", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}

/** The alarm at a held post's time: runs its work now instead of when Doze allows. */
class ScheduledAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(PhoneScheduler.EXTRA_ID) ?: return
        PhoneScheduler.enqueue(context, id, 0)
    }
}

/** Sends one held post, then says how it went in a notification. */
class ScheduledSendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(PhoneScheduler.EXTRA_ID) ?: return Result.success()
        val container = (applicationContext as MaterialXApp).container
        val draft = container.drafts[id] ?: return Result.success()
        if (draft.schedule == null) return Result.success()
        val ok = container.sender.sendScheduled(id)
        val after = container.drafts[id]
        if (ok) notify(id, "Scheduled post sent", firstLine(draft), XNotifications.EXTRA_TAB to "home")
        else if (after?.failure != null) notify(id, "Couldn't send a scheduled post", after.failure.message, XNotifications.EXTRA_TAB to "home")
        return Result.success()
    }

    private fun firstLine(d: Draft) = d.segments.firstOrNull()?.text?.lineSequence()?.firstOrNull()?.take(120).orEmpty()

    private fun notify(id: String, title: String, text: String, extra: Pair<String, String>) {
        if (!XNotifications.canPost(applicationContext)) return
        val pi = PendingIntent.getActivity(
            applicationContext, id.hashCode(),
            Intent(applicationContext, MainActivity::class.java).putExtra(extra.first, extra.second)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(applicationContext, PhoneScheduler.CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        XNotifications.post(applicationContext, id.hashCode(), n)
    }
}
