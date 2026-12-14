package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.data.send.VideoFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFitTest {
    @Test fun onlyVideosXWouldRefuseAreConverted() {
        assertTrue(VideoFit.tooFast(94.003492f)) // the video X refused (2026-12-14)
        assertTrue(VideoFit.tooFast(120f))
        assertFalse(VideoFit.tooFast(71f)) // within X's 60 + 15
        assertFalse(VideoFit.tooFast(60f))
        assertFalse(VideoFit.tooFast(30f))
        assertFalse(VideoFit.tooFast(null)) // unknown: upload as is, X decides
    }

    @Test fun convertedCopyKeepsTheOriginalBitrate() {
        // 8.8 MB over 10 s = ~7 Mbit/s
        assertEquals(7_029_886, VideoFit.bitrate(8_787_358, 10_000))
        assertEquals(500_000, VideoFit.bitrate(10_000, 10_000)) // floor
        assertNull(VideoFit.bitrate(1_000, 0))
    }
}
