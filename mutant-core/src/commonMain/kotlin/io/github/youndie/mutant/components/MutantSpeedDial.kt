package io.github.youndie.mutant.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import io.github.youndie.mutant.icons.MutantIcons
import io.github.youndie.mutant.surface.MutantAppear
import io.github.youndie.mutant.surface.MutantMorphGroup
import io.github.youndie.mutant.surface.MutantMorphKey
import io.github.youndie.mutant.surface.mutantPlaceKey

/** One action of a [MutantSpeedDial]: its [icon], and its [label], which a reader hears. */
@Immutable
public class MutantSpeedDialAction(
    public val label: String,
    public val icon: ImageVector,
)

/**
 * A FAB whose [actions] come out of it (B-271): three to five icon buttons in a column over the FAB, the first of them the nearest. As
 * [expanded] becomes true they bud from the FAB one after another, 40 ms apart, each running to its place over 330 ms and tearing
 * off; as it becomes false they go back into it the same way, and turned back half-way each goes on from where it is. Under reduce
 * motion they are there, and gone, at once. The dial holds no state: a press of the FAB asks for the other by [onExpandedChange].
 *
 * It takes the FAB's room alone, 56 × 56. The actions stand outside of it, so opening it moves nothing on the screen; the
 * application leaves them the room, 64 dp each over the FAB, and nothing that clips.
 *
 * A picked action is told to [onAction] by its index in [actions], on release, and the dial asks to be closed. So does Escape while it
 * or an action has the keyboard's focus, and the system's back gesture. It is not modal: what is beside it answers as ever, and a
 * press there does not close it. An action takes presses and keys once it is home, and none from the moment the dial closes.
 *
 * The FAB has [icon], and [expandedIcon] while it is open. Up and Down move the keyboard's focus along the dial, and focus that was
 * on an action goes back to the FAB as it closes. A reader hears [contentDescription] and can open and close it.
 *
 * [key] seeds its bodies: by default its place in the composition (B-206).
 */
@Composable
public fun MutantSpeedDial(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    actions: List<MutantSpeedDialAction>,
    onAction: (Int) -> Unit,
    modifier: Modifier = Modifier,
    expandedIcon: ImageVector = MutantIcons.Close,
    key: String = mutantPlaceKey("dial"),
) {
    val fab = remember { FocusRequester() }
    val self = remember { Any() }
    val focusManager = LocalFocusManager.current
    // The action that has the keyboard's focus, or -1.
    var focused by remember { mutableIntStateOf(-1) }
    LaunchedEffect(expanded) { if (!expanded && focused >= 0) fab.requestFocus() }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = expanded) {
        onExpandedChange(false)
    }
    MutantMorphGroup(
        modifier.onPreviewKeyEvent {
            if (!expanded || it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (it.key) {
                Key.Escape -> onExpandedChange(false)
                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Next)
                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Previous)
                else -> return@onPreviewKeyEvent false
            }
            true
        },
        SPACING,
    ) {
        Layout({
            MutantMorphKey(self) {
                MutantFab(
                    if (expanded) expandedIcon else icon,
                    contentDescription,
                    { onExpandedChange(!expanded) },
                    Modifier.focusRequester(fab).semantics {
                        if (expanded) {
                            collapse {
                                onExpandedChange(false)
                                true
                            }
                        } else {
                            expand {
                                onExpandedChange(true)
                                true
                            }
                        }
                    },
                    "$key-fab",
                )
            }
            for ((i, action) in actions.withIndex()) {
                // Its room is there while it is away, so each is found by its number.
                Box(
                    Modifier.size(ACTION).onFocusChanged {
                        if (it.hasFocus) {
                            focused = i
                        } else if (focused == i) {
                            focused = -1
                        }
                    },
                ) {
                    MutantAppear(expanded, from = self) {
                        MutantIconButton(
                            action.icon,
                            action.label,
                            {
                                onAction(i)
                                onExpandedChange(false)
                            },
                            key = "$key-$i",
                        )
                    }
                }
            }
        }) { measurables, c ->
            val bodies = measurables.map { it.measure(c.copy(minWidth = 0, minHeight = 0)) }
            val main = bodies.first()
            val w = maxOf(main.width, c.minWidth)
            val h = maxOf(main.height, c.minHeight)
            layout(w, h) {
                val top = (h - main.height) / 2
                main.place((w - main.width) / 2, top)
                val step = (ACTION + GAP).roundToPx()
                for ((i, p) in bodies.drop(1).withIndex()) p.place((w - p.width) / 2, top - step * (i + 1))
            }
        }
    }
}

/** An action's side: the icon button's. */
private val ACTION = 48.dp

/**
 * Between two bodies of the dial, and what the group joins over (designed here, D15). A neck tears at 1.6 of the second, 14.4 dp,
 * so at home the actions stand apart, each a thing of its own.
 */
private val GAP = 16.dp
private val SPACING = 9.dp
