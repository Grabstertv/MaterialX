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
import com.grabsterstudios.materialx.network.XRepository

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

    /** Takes down the X notifications on screen (the account they belong to signed out). */
    fun clearShown(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val ids = Channel.entries.mapTo(HashSet()) { it.id }
        runCatching { nm.activeNotifications.filter { it.notification.channelId in ids }.forEach { nm.cancel(it.tag, it.id) } }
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

    /**
     * Whether the app may post notifications. Android 13 added a permission for it; before that
     * (Android 12, the app's minimum) checking that permission always says no, so ask whether the
     * person left notifications on.
     */
    fun canPost(context: Context): Boolean =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

    /** Shows [notification] as [id] when the app may post notifications; otherwise nothing happens. */
    @android.annotation.SuppressLint("MissingPermission") // checked just above, in canPost (it differs below Android 13)
    fun post(context: Context, id: Int, notification: android.app.Notification) {
        if (!canPost(context)) return
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    internal fun channelFor(icon: String?, hasPost: Boolean): Channel = when {
        icon == null -> if (hasPost) Channel.Mentions else Channel.Other
        icon.contains("heart") || icon.contains("retweet") -> Channel.Reactions
        icon.contains("person") -> Channel.Follows
        else -> Channel.Other
    }

    /** Shows [items] (newest first) as individual notifications plus a group summary. */
    fun show(context: Context, items: List<TimelineItem.Notification>, mentions: List<TimelineItem.PostItem>) {
        if (!canPost(context)) return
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
            XNotifications.post(context, id.hashCode(), n)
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
            XNotifications.post(context, GROUP.hashCode(), summary)
        }
    }
}

/**
 * When an X notification happened, in ms: its own timestamp, else the time encoded in the post
 * id (X ids are snowflakes). Used for the "already handled" watermark.
 */
internal object NotificationTimes {
    private const val TWITTER_EPOCH = 1288834974657L

    fun snowflakeMs(id: String?): Long? = id?.toLongOrNull()?.takeIf { it > 0 }?.let { (it shr 22) + TWITTER_EPOCH }

    fun of(item: TimelineItem): Long? = when (item) {
        is TimelineItem.Notification -> item.timestamp?.toLongOrNull() ?: snowflakeMs(item.post?.id)
        is TimelineItem.PostItem -> snowflakeMs(item.post.id)
        else -> null
    }

    /** The items newer than [watermark]. */
    fun <T : TimelineItem> newer(items: List<T>, watermark: Long): List<T> = items.filter { (of(it) ?: 0L) > watermark }

    fun newest(items: List<TimelineItem>): Long? = items.mapNotNull(::of).maxOrNull()
}

/**
 * One background check; see [XNotifications]. Each X notification becomes a system notification
 * at most once: only ones newer than the watermark show, and the watermark then moves past them
 * (dismissed or not, they never come back). While the app is open nothing is posted; what's there
 * counts as seen.
 */
class NotificationWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as MaterialXApp).container
        if (!container.settings.pushNotifications.first()) return Result.success()
        if (container.api.session()?.isValid != true) return Result.success()
        // Failures wait for the next periodic run (no quick retries that would re-check every few minutes).
        runCatching {
            val unread = container.repo.badgeCounts().notifications
            container.unreadNotifications.value = unread
            val mark = container.settings.notificationsWatermark()
            // Nothing unread and a baseline exists: done, without fetching the timeline.
            if (unread == 0 && mark != null) return Result.success()
            // The same rules as the app's own Notifications list: nothing from accounts you filter out.
            val filter = com.grabsterstudios.materialx.adblock.TimelineFilter(container.settings.filters.first())
            val all = container.repo.notifications().items.filterIsInstance<TimelineItem.Notification>()
            val mentions = container.repo.notifications(XRepository.NotificationTab.Mentions)
                .items.filterIsInstance<TimelineItem.PostItem>()
            val newest = NotificationTimes.newest(all + mentions)
            if (mark != null && !container.foreground.value) {
                val freshMentions = NotificationTimes.newer(mentions, mark)
                val mentionPosts = freshMentions.map { it.post.id }.toSet()
                // Mentions also appear in All; show each once.
                val fresh = NotificationTimes.newer(all, mark).filter { it.post?.id !in mentionPosts }
                val shown = filter.filter(fresh + freshMentions)
                val left = shown.items.filter { it !is TimelineItem.PostItem || it.post.id !in shown.collapsed }
                XNotifications.show(applicationContext, left.filterIsInstance<TimelineItem.Notification>(), left.filterIsInstance<TimelineItem.PostItem>())
            }
            // First check (no replay of what's already there), app in use, or shown: all handled.
            newest?.let { container.settings.advanceNotificationsWatermark(it) }
        }
        return Result.success()
    }
}
