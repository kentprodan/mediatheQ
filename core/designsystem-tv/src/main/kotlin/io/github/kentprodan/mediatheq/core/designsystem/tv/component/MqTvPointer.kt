package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import android.view.KeyEvent
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusRequesterModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.requestFocus
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.IntSize

/**
 * Mouse and pointer remotes on a focusable TV element (tv-material's surfaces only answer the D-pad): the pointer over
 * it gives it focus, so it shows the focused look as its hover state; a click (or a tap on a phone) focuses it and
 * presses OK, so its own onClick runs. A focus that came from the pointer does not scroll its list (the list would
 * slide under a still pointer and move the focus on and on). Put it before the element's own modifiers.
 */
fun Modifier.mqTvPointer(): Modifier = this then MqTvPointerElement

private data object MqTvPointerElement : ModifierNodeElement<MqTvPointerNode>() {
    override fun create() = MqTvPointerNode()

    override fun update(node: MqTvPointerNode) = Unit
}

private class MqTvPointerNode :
    Modifier.Node(),
    PointerInputModifierNode,
    FocusRequesterModifierNode,
    FocusEventModifierNode,
    BringIntoViewModifierNode,
    CompositionLocalConsumerModifierNode {
    private var focused = false
    private var fromPointer = false
    private var pressedAt: Offset? = null

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) {
        if (pass != PointerEventPass.Main) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        when (pointerEvent.type) {
            PointerEventType.Enter, PointerEventType.Move -> {
                if (!change.pressed && !focused) focusFromPointer()
            }

            PointerEventType.Press -> {
                pressedAt = change.position
                focusFromPointer()
            }

            PointerEventType.Release -> {
                val start = pressedAt ?: return
                pressedAt = null
                // One click per press, also with a second pointer node on the way (a wrapper and its caller).
                if (change.isConsumed) return
                // A drag (scrolling a list by touch) is no click.
                if ((change.position - start).getDistance() > currentValueOf(LocalViewConfiguration).touchSlop) return
                change.consume()
                val view = currentValueOf(LocalView)
                view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER))
                view.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER))
            }
        }
    }

    override fun onCancelPointerInput() {
        pressedAt = null
    }

    override fun onFocusEvent(focusState: FocusState) {
        focused = focusState.hasFocus
        if (!focused) fromPointer = false
    }

    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) {
        if (fromPointer) return
        val mine = requireLayoutCoordinates()
        bringIntoView { boundsProvider()?.translate(mine.localPositionOf(childCoordinates, Offset.Zero)) }
    }

    private fun focusFromPointer() {
        if (focused) return
        fromPointer = true
        if (!requestFocus()) fromPointer = false
    }
}
