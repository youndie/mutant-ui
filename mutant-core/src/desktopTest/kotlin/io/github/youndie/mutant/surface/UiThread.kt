package io.github.youndie.mutant.surface

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import java.lang.reflect.InvocationTargetException
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext

/**
 * Runs [body] on the UI's thread, where a window lives: every test that makes an `ImageComposeScene` by hand does so in here.
 *
 * Compose tidies the list of a scene's rectangles 16 ms after a layout, on the UI's thread whatever thread the scene is drawn on. A
 * scene closed by another thread meanwhile threw `LayoutNode … not found in RectList` (B-264). An application's scene has one thread.
 */
internal fun <T> onUiThread(body: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) return body()
    var done: Result<T>? = null
    try {
        SwingUtilities.invokeAndWait { done = Result.success(body()) }
    } catch (e: InvocationTargetException) {
        throw e.targetException
    }
    return checkNotNull(done).getOrThrow()
}

/**
 * What a scene threw while it composed again, or in an effect: Compose prints it, and the scene goes on showing its last picture, so a test
 * that looks at pictures alone passes (B-264). A scene made with [context] tells it here, and [raise] after a frame throws it.
 */
internal class SceneFaults {
    @Volatile
    private var thrown: Throwable? = null

    /** That of an `ImageComposeScene` that is given none, and who hears of what it throws. */
    val context: CoroutineContext =
        Dispatchers.Unconfined + CoroutineExceptionHandler { _, e -> if (thrown == null) thrown = e }

    fun raise() {
        thrown?.let { throw it }
    }
}
