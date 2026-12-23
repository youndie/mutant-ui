@file:Suppress("INVISIBLE_REFERENCE")
@file:OptIn(InternalComposeUiApi::class)

package io.github.youndie.mutant.sample

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireOwner
import androidx.compose.ui.platform.PlatformRootForTest
import androidx.compose.ui.scene.ComposeScenePointer
import io.github.youndie.mutant.sample.motion.MotionTarget
import io.github.youndie.mutant.sample.motion.Touch

/**
 * B-216: a touch into the root a target stands in, on the hosts Skia draws (the JVM, iOS, the browser). The root's own
 * door for tests, `PlatformRootForTest`, is internal API, and the way to it from a modifier is Compose's internal
 * `requireOwner`: the public ways lead through each host's window, and none reaches a popup's root. A bench, not the kit.
 */
internal object SkikoTouches {
    fun pin(target: MotionTarget): Modifier = RootOf(target)

    fun touch(
        target: MotionTarget,
        touch: Touch,
        at: Offset,
        ms: Long,
    ) {
        val root = target.root as? PlatformRootForTest ?: error("a target with no root")
        root.sendPointerEvent(
            when (touch) {
                Touch.Down -> PointerEventType.Press
                Touch.Move -> PointerEventType.Move
                Touch.Up -> PointerEventType.Release
            },
            listOf(ComposeScenePointer(PointerId(1), at, touch != Touch.Up, PointerType.Touch)),
            timeMillis = ms,
        )
    }
}

private data class RootOf(
    val target: MotionTarget,
) : ModifierNodeElement<RootNode>() {
    override fun create() = RootNode(target)

    override fun update(node: RootNode) {
        node.target = target
        node.fill()
    }
}

private class RootNode(
    var target: MotionTarget,
) : Modifier.Node() {
    override fun onAttach() = fill()

    fun fill() {
        target.root = requireOwner().rootForTest
    }
}
