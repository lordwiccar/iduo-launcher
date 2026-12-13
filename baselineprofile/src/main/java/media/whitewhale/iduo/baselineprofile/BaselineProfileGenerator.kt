package media.whitewhale.iduo.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through what people do most on Home: start, swipe between pages, the left page and All apps,
 * search and back. Compose Home has no view tree UiAutomator could read, so it uses plain gestures
 * at fractions of the screen.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val target = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "media.whitewhale.iduo"

    @Test
    fun generate() = rule.collect(packageName = target) {
        pressHome()
        // A Home app never reports the launch the way startActivityAndWait() expects, so wait on Android instead.
        device.executeShellCommand("am start -W -n $target/media.whitewhale.iduo.MainActivity")
        device.wait(Until.hasObject(By.pkg(target).depth(0)), 10_000)
        device.waitForIdle()
        // A fresh install opens the first-run sheet; Back closes it.
        device.pressBack()
        device.waitForIdle()
        repeat(2) {
            swipePage(towardsEnd = true)
            swipePage(towardsEnd = true)
            swipeVertical(up = true)
            swipeVertical(up = false)
            swipePage(towardsEnd = false)
            swipePage(towardsEnd = false)
            swipePage(towardsEnd = false)
            swipeVertical(up = true)
            swipeVertical(up = false)
            swipePage(towardsEnd = true)
        }
        // A swipe up on empty Home opens the app's own search; type, then leave it.
        swipeVertical(up = true)
        device.executeShellCommand("input text iduo")
        device.waitForIdle()
        device.pressBack()
        device.pressBack()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.swipePage(towardsEnd: Boolean) {
        val w = device.displayWidth
        val y = device.displayHeight * 2 / 5
        val (from, to) = if (towardsEnd) w * 4 / 5 to w / 5 else w / 5 to w * 4 / 5
        device.swipe(from, y, to, y, 12)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.swipeVertical(up: Boolean) {
        val x = device.displayWidth / 2
        val h = device.displayHeight
        val (from, to) = if (up) h * 3 / 5 to h / 4 else h / 4 to h * 3 / 5
        device.swipe(x, from, x, to, 15)
        device.waitForIdle()
    }
}
