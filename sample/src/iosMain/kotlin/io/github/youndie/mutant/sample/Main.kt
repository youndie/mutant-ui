package io.github.youndie.mutant.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import io.github.youndie.mutant.sample.morph.MorphScene
import io.github.youndie.mutant.sample.motion.MotionScene
import io.github.youndie.mutant.sample.motion.VISITS
import io.github.youndie.mutant.tokens.MutantPalettes
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectBase
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toCValues
import platform.Foundation.NSStringFromClass
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDelegateProtocol
import platform.UIKit.UIApplicationDelegateProtocolMeta
import platform.UIKit.UIApplicationMain
import platform.UIKit.UIResponder
import platform.UIKit.UIResponderMeta
import platform.UIKit.UIScene
import platform.UIKit.UISceneConfiguration
import platform.UIKit.UISceneConnectionOptions
import platform.UIKit.UISceneSession
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneDelegateProtocol
import platform.UIKit.UIWindowSceneDelegateProtocolMeta

/**
 * B-138, B-217: the sample on iOS, a host with no Xcode project, as `scripts/sim-bench.sh` bundles it for the simulator
 * and `scripts/iphone-bench.sh` for a phone. The same `MutantUiSample` as the desktop window and the browser, on the page
 * `-page Demo` names if it is given, the morph's stage with `-page Morph` ([MorphScene], B-239), the frame bench when launched with `-bench YES` ([IosBench]), or the
 * motion bench with `-motion YES` ([MotionScene], B-216).
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
fun main(args: Array<String>) {
    memScoped {
        val argv = (arrayOf("mutant-sample") + args).map { it.cstr.ptr }.toCValues()
        UIApplicationMain(args.size + 1, argv, null, NSStringFromClass(SampleAppDelegate))
    }
}

@OptIn(BetaInteropApi::class)
private class SampleAppDelegate
    @ObjCObjectBase.OverrideInit
    constructor() :
    UIResponder(),
        UIApplicationDelegateProtocol {
        companion object : UIResponderMeta(), UIApplicationDelegateProtocolMeta

        @OptIn(ExperimentalForeignApi::class)
        override fun application(
            application: UIApplication,
            configurationForConnectingSceneSession: UISceneSession,
            options: UISceneConnectionOptions,
        ): UISceneConfiguration =
            UISceneConfiguration(name = null, sessionRole = configurationForConnectingSceneSession.role).apply {
                delegateClass = SampleSceneDelegate
            }
    }

/**
 * The window, in a scene: an app built with Xcode 27 that keeps its window in the application's delegate is stopped by
 * iOS 27 as it opens (B-217).
 */
@OptIn(BetaInteropApi::class)
private class SampleSceneDelegate
    @ObjCObjectBase.OverrideInit
    constructor() :
    UIResponder(),
        UIWindowSceneDelegateProtocol {
        companion object : UIResponderMeta(), UIWindowSceneDelegateProtocolMeta

        private var shown: UIWindow? = null

        override fun window(): UIWindow? = shown

        override fun setWindow(window: UIWindow?) {
            shown = window
        }

        override fun scene(
            scene: UIScene,
            willConnectToSession: UISceneSession,
            options: UISceneConnectionOptions,
        ) {
            val defaults = NSUserDefaults.standardUserDefaults
            val motion = defaults.boolForKey("motion")
            val bench = defaults.boolForKey("bench") || motion
            val asked = defaults.stringForKey("page")
            val page = SamplePage.entries.firstOrNull { it.name == asked }
            // A bench left alone for minutes is not to be measured on a phone that has dimmed and locked itself.
            UIApplication.sharedApplication.idleTimerDisabled = bench
            shown =
                UIWindow(windowScene = scene as UIWindowScene).apply {
                    rootViewController =
                        ComposeUIViewController {
                            if (motion) {
                                val visits = defaults.integerForKey("visits").toInt().takeIf { it > 0 } ?: VISITS
                                MotionScene(IosMotionHost, visits)
                            } else if (bench) {
                                IosBench(
                                    rounds = defaults.integerForKey("rounds").toInt().takeIf { it > 0 } ?: 6,
                                    sceneMs = defaults.integerForKey("sceneMs").takeIf { it > 0 } ?: 10_000L,
                                    only = defaults.stringForKey("scenes")?.split(','),
                                )
                            } else if (asked == "Morph") {
                                MorphScene()
                            } else {
                                SampleInSafeArea(page ?: SamplePage.Components)
                            }
                        }
                    makeKeyAndVisible()
                }
        }
    }

/**
 * B-139: the sample clear of the status bar and the home indicator, the page's own colour under both. The host pads, not
 * the pages: they stand at the window's edge on the desktop and in the browser, where there is nothing to clear.
 */
@Composable
private fun SampleInSafeArea(page: SamplePage) {
    val settings = remember { SampleSettings(page = page) }
    val colors = if (settings.print) MutantPalettes.Kopiya else MutantPalettes.Efir
    Box(Modifier.fillMaxSize().background(colors.page).windowInsetsPadding(WindowInsets.safeDrawing)) {
        MutantUiSample(settings)
    }
}
