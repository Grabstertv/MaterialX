package com.grabsterstudios.materialx.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.grabsterstudios.materialx.MainActivity
import com.grabsterstudios.materialx.MaterialXApp
import com.grabsterstudios.materialx.R
import com.grabsterstudios.materialx.model.TimelineItem
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * System notifications for new X notifications. X has no push for third-party clients, so a
 * WorkManager job checks every 15 minutes (the platform minimum) while the user is signed in:
 * the cheap badge count first, the notifications timeline only when something is unread.
 */
object XNotifications {
    const val EXTRA_POST = "open_post"
    const val EXTRA_PROFILE = "open_profile"
    const val EXTRA_TAB = "open_tab"
    private const val WORK = "x-notifications"
    private const val GROUP = "x-notifications"

    enum class Channel(val id: String, val title: String) {
        Mentions("mentions", "Mentions and replies"),
        Reactions("reactions", "Likes and reposts"),
        Follows("follows", "New followers"),
        Other("other", "Other notifications"),
    }

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        Channel.entries.forEach { c ->
            val importance = if (c == Channel.Mentions) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT
            nm.createNotificationChannel(NotificationChannel(c.id, c.title, importance))
        }
    }

    /** Starts or stops the background check to match the setting. */
    fun schedule(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) { wm.cancelUniqueWork(WORK); return }
        val request = PeriodicWorkRequestBuilder<NotificationWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun canPost(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    internal fun channelFor(icon: String?, hasPost: Boolean): Channel = when {
        icon == null -> if (hasPost) Channel.Mentions else Channel.Other
        icon.contains("heart") || icon.contains("retweet") -> Channel.Reactions
        icon.contains("person") -> Channel.Follows
        else -> Channel.Other
    }

    /** Shows [items] (newest first) as individual notifications plus a group summary. */
    fun show(context: Context, items: List<TimelineItem.Notification>, mentions: List<TimelineItem.PostItem>) {
        if (!canPost(context)) return
        val nm = NotificationManagerCompat.from(context)
        var shown = 0
        fun post(id: String, channel: Channel, title: String, text: String, intent: Intent) {
            val pi = PendingIntent.getActivity(
                context, id.hashCode(), intent.setClass(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(context, channel.id)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setGroup(GROUP)
                .setContentIntent(pi)
                .build()
            runCatching { nm.notify(id.hashCode(), n) }
            shown++
        }
        mentions.take(5).forEach { m ->
            val p = m.post
            post(m.key, Channel.Mentions, "${p.author.name} (@${p.author.handle})", p.text, Intent().putExtra(EXTRA_POST, p.id))
        }
        items.take(5).forEach { n ->
            val intent = Intent().apply {
                when {
                    n.post != null -> putExtra(EXTRA_POST, n.post!!.id)
                    n.users.isNotEmpty() -> putExtra(EXTRA_PROFILE, n.users.first().handle)
                    else -> putExtra(EXTRA_TAB, "notifications")
                }
            }
            post(n.key, channelFor(n.icon, n.post != null), n.text, n.post?.text ?: "", intent)
        }
        if (shown > 1) {
            val pi = PendingIntent.getActivity(
                context, GROUP.hashCode(),
                Intent(context, MainActivity::class.java).putExtra(EXTRA_TAB, "notifications").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val summary = NotificationCompat.Builder(context, Channel.Other.id)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("$shown new notifications")
                .setGroup(GROUP).setGroupSummary(true).setAutoCancel(true).setContentIntent(pi)
                .build()
            runCatching { nm.notify(GROUP.hashCode(), summary) }
        }
    }
}

/** One background check; see [XNotifications]. */
class NotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as MaterialXApp).container
        if (!container.settings.pushNotifications.first()) return Result.success()
        if (container.api.session()?.isValid != true) return Result.success()
        return runCatching {
            val unread = container.repo.badgeCounts().notifications
            container.unreadNotifications.value = unread
            val seen = container.settings.seenNotifications()
            // Nothing unread and a baseline exists: done, without fetching the timeline.
            if (unread == 0 && seen != null) return Result.success()
            val all = container.repo.notifications().items.filterIsInstance<TimelineItem.Notification>()
            val mentions = container.repo.notifications(com.grabsterstudios.materialx.network.XRepository.NotificationTab.Mentions)
                .items.filterIsInstance<TimelineItem.PostItem>()
            val keys = all.map { it.key } + mentions.map { it.key }
            if (seen == null) {
                // First check: remember what's already there instead of replaying it all.
                container.settings.setSeenNotifications(keys.toSet())
                return Result.success()
            }
            val freshMentions = mentions.filter { it.key !in seen }
            val mentionPosts = freshMentions.map { it.post.id }.toSet()
            // Mentions also appear in All; show each once.
            val fresh = all.filter { it.key !in seen && it.post?.id !in mentionPosts }
            XNotifications.show(applicationContext, fresh, freshMentions)
            container.settings.setSeenNotifications((keys + seen).take(400).toSet())
            Result.success()
        }.getOrElse { if (it is com.grabsterstudios.materialx.network.NotLoggedInException) Result.success() else Result.retry() }
    }
}
