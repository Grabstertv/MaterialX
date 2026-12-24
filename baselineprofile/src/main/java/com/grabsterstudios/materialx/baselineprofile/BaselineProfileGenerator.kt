package com.grabsterstudios.materialx.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The journeys whose first run should already be smooth: start, scroll Home, open and close a
 * post, a profile and the composer, switch tabs. Needs the `.benchmark` app signed in.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(
        packageName = PACKAGE,
        includeInStartupProfile = true,
        maxIterations = 4,
        stableIterations = 2,
    ) {
        pressHome()
        startActivityAndWait()
        device.wait(Until.hasObject(By.desc("Home")), 15_000)
        device.waitForIdle()

        val feed = device.findObject(By.scrollable(true))
        repeat(3) { feed?.fling(Direction.DOWN); device.waitForIdle() }
        repeat(3) { feed?.fling(Direction.UP); device.waitForIdle() }

        // A post: tap its text, just under the first author's avatar.
        device.findObject(By.descEndsWith(" avatar").clickable(true))?.visibleBounds?.let { avatar ->
            device.click(device.displayWidth * 3 / 4, avatar.bottom + avatar.height() / 2)
            device.wait(Until.hasObject(By.text("Replies")), 5_000)
            device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
            device.waitForIdle()
            device.pressBack(); device.waitForIdle(); Thread.sleep(800)
        }

        // A profile, from its avatar.
        device.findObject(By.descEndsWith(" avatar").clickable(true))?.click()
        Thread.sleep(2_500)
        device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
        device.waitForIdle()
        device.pressBack(); device.waitForIdle(); Thread.sleep(800)

        // The composer, out of its button and back.
        device.findObject(By.desc("Post"))?.click()
        Thread.sleep(1_500)
        device.pressBack(); Thread.sleep(400); device.pressBack(); Thread.sleep(1_000)

        // Tabs.
        for (tab in listOf("Search", "Notifications", "Home")) {
            device.findObject(By.desc(tab))?.click()
            Thread.sleep(1_200)
        }

        // Search suggestions and results, bookmarks and lists, through the app's own links.
        for (link in listOf("https://x.com/search?q=android", "https://x.com/i/bookmarks", "https://x.com/i/lists")) {
            device.executeShellCommand("am start -W -a android.intent.action.VIEW -d $link $PACKAGE")
            Thread.sleep(2_500)
            device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
            device.waitForIdle()
            device.pressBack(); device.waitForIdle(); Thread.sleep(600)
        }
    }

    private companion object {
        const val PACKAGE = "com.grabsterstudios.materialx.benchmark"
    }
}
