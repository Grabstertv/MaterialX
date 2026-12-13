package com.grabsterstudios.materialx.data.send

import com.grabsterstudios.materialx.data.drafts.Draft
import com.grabsterstudios.materialx.model.ReplyControl

/**
 * Who publishes a scheduled post (D62). X's own scheduler takes a single new post with text and
 * media: it goes out from X's servers even with the phone off, and shows in x.com's Scheduled
 * list. Everything else (threads, replies, quotes, polls, reply limits, long or formatted posts)
 * is held on the phone and sent by the app at the time, which can be late if the phone is off
 * or offline. (x.com itself turns polls and reply settings off when scheduling; X refuses them.)
 */
enum class ScheduleRoute {
    X, Phone;

    companion object {
        fun of(d: Draft, weightedLength: (String) -> Int = { it.length }): ScheduleRoute =
            if (phoneReason(d, weightedLength) == null) X else Phone

        /** Why X can't take it, in a few words for the composer; null when it can. */
        fun phoneReason(d: Draft, weightedLength: (String) -> Int = { it.length }): String? {
            val parts = d.remaining
            return when {
                d.replyToId != null || (d.failure?.posted ?: 0) > 0 -> "a reply"
                parts.size > 1 -> "a thread"
                d.quoteUrl != null -> "a quote"
                parts.any { it.poll != null } -> "a poll"
                d.replyControl != ReplyControl.Everyone -> "limited replies"
                parts.any { it.styles.isNotEmpty() } -> "formatting"
                parts.any { weightedLength(it.text.trim()) > 280 } -> "a long post"
                else -> null
            }
        }
    }
}
