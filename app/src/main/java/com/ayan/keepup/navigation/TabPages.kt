package com.ayan.keepup.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ayan.keepup.core.designsystem.component.stoic.LocalPage
import com.ayan.keepup.core.designsystem.component.stoic.PageSignals
import com.ayan.keepup.core.designsystem.component.stoic.animationsOn
import kotlinx.coroutines.delay

/*
 * The four tab pages (Progress, Ranks, Studio, Profile), kept built (bar smoothness, 25 Dec 2026).
 *
 * Before, every tab change built the whole new page from scratch: 30–55 ms of work on the phone's
 * main thread (Progress 65–125 ms) in the first frames after the tap, the same thread that moves the
 * bottom bar's highlight, so the highlight stood still and then jumped. Now each page is built once
 * and stays: a tab change only fades the finished page in over the one before (200 ms, as before),
 * which costs a few milliseconds a frame. The pages are also built ahead of time (all four under the
 * splash on a cold start, else one by one when the app is quiet), so even the first visit builds
 * nothing.
 *
 * A page that is not on screen behaves as if it were gone: it is see-through, takes no touches,
 * TalkBack skips it, its lifecycle is stopped (its data pauses as before), its dialogs wait and its
 * endless animations rest; motion that plays once per visit starts again on each visit ([LocalPage]).
 */

private const val TAB_FADE_MS = 200
/** On a start without the splash: how long the first page has to itself before the others are built. */
private const val PREBUILD_AFTER_MS = 1_200L
/** The quiet time kept between two pages built ahead (each is a few frames' work). */
private const val PREBUILD_GAP_MS = 300L
/** How long a page built ahead is started so its data arrives and is drawn in, before it stops again. */
private const val WARM_MS = 1_000L
/**
 * A warm page is drawn at this see-through alpha, under the open page: under one colour step, so it
 * never shows, but Android draws it once, so its pictures are in the graphics memory and its shadows
 * and lights are ready (left undrawn, a page did all that in the first frame of its first visit).
 */
private const val WARM_ALPHA = 0.003f

/** Which tab page is open. Kept by [rememberTabState], so it survives the process being recreated. */
@Stable
class TabState(initial: StoicTab) {
    var selected by mutableStateOf(initial)
        private set

    /** When the latest tab change happened (uptime ms), so pages are never built ahead during one. */
    internal var changedAt = 0L

    fun select(tab: StoicTab) {
        require(tab != StoicTab.Record) { "Record is not a tab page" }
        if (tab == selected) return
        changedAt = android.os.SystemClock.uptimeMillis()
        selected = tab
    }

    companion object {
        val Saver = Saver<TabState, String>(save = { it.selected.name }, restore = { TabState(StoicTab.valueOf(it)) })
    }
}

@Composable
fun rememberTabState(): TabState = rememberSaveable(saver = TabState.Saver) { TabState(StoicTab.Progress) }

/** The tab pages in bar order (Record opens the camera instead). */
val TabPageOrder = StoicTab.entries.filter { it != StoicTab.Record }

/**
 * Draws the open tab page and keeps the others built underneath. [buildAllAtOnce]: build all four in
 * the first frame (on a cold start, while the splash still covers the app).
 */
@Composable
fun TabPages(state: TabState, buildAllAtOnce: Boolean, page: @Composable (StoicTab) -> Unit) {
    val holder = rememberSaveableStateHolder()
    var built by rememberSaveable { mutableStateOf(if (buildAllAtOnce) TabPageOrder.map { it.name } else listOf(state.selected.name)) }
    if (state.selected.name !in built) built = built + state.selected.name
    val alphas = remember { TabPageOrder.associateWith { Animatable(if (it == state.selected) 1f else 0f) } }
    // The page that stays still under the one fading in, until the fade is over.
    var under by remember { mutableStateOf<StoicTab?>(null) }
    val animate = animationsOn()
    LaunchedEffect(state.selected) {
        val top = alphas.getValue(state.selected)
        if (top.value < 1f) {
            under = TabPageOrder.filter { it != state.selected }.maxByOrNull { alphas.getValue(it).value }?.takeIf { alphas.getValue(it).value > 0f }
            if (animate) top.animateTo(1f, tween(TAB_FADE_MS, easing = LinearOutSlowInEasing)) else top.snapTo(1f)
        }
        TabPageOrder.filter { it != state.selected }.forEach { alphas.getValue(it).snapTo(0f) }
        under = null
    }
    // Pages built ahead when the app is quiet (no tab change in the last moment), one at a time. A page
    // only collects its data while started, so each one is started for a moment ("warm") until its data
    // has arrived and is built in, then stopped again like any page that is not on screen.
    var warm by remember { mutableStateOf<StoicTab?>(null) }
    LaunchedEffect(Unit) {
        val seen = mutableSetOf(state.selected)
        delay(PREBUILD_AFTER_MS)
        for (tab in TabPageOrder) {
            seen += state.selected
            if (tab in seen) continue
            while (android.os.SystemClock.uptimeMillis() - state.changedAt < PREBUILD_AFTER_MS) delay(PREBUILD_GAP_MS)
            if (tab == state.selected) continue
            if (tab.name !in built) built = built + tab.name
            warm = tab
            delay(WARM_MS)
            warm = null
            delay(PREBUILD_GAP_MS)
        }
    }
    Box(Modifier.fillMaxSize()) {
        for (tab in TabPageOrder) {
            if (tab.name !in built) continue
            key(tab) {
                val selected = tab == state.selected
                val drawn = selected || tab == under
                val alpha = alphas.getValue(tab)
                val shown = remember { mutableStateOf(selected) }
                val visit = remember { mutableIntStateOf(if (selected) 1 else 0) }
                val signals = remember { PageSignals(shown, visit) }
                // Written after the change is applied, never read while composing: nothing rebuilds.
                SideEffect {
                    if (selected && !shown.value) visit.intValue++
                    shown.value = selected
                }
                PageLifecycle(active = drawn || tab == warm) {
                    CompositionLocalProvider(LocalPage provides signals) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .zIndex(if (selected) 2f else if (drawn) 1f else 0f)
                                // Read while drawing only, so the fade never rebuilds the page. A page at alpha 0
                                // stays in Android's drawing but is skipped there (measured: the render thread's
                                // work per frame is the same); taken out, Android dropped its drawing and the
                                // tap frame had to draw the whole page again.
                                .graphicsLayer { this.alpha = if (!drawn && tab == warm) WARM_ALPHA else alpha.value }
                                .then(
                                    if (selected) {
                                        // Claims every touch on the page, so none reaches a page underneath.
                                        Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                                    } else {
                                        Modifier.clearAndSetSemantics {}
                                    },
                                ),
                        ) {
                            // Its own layer: a tab change swaps the modifiers around it (touches, TalkBack,
                            // order), which then never makes Android draw the page itself again.
                            Box(Modifier.fillMaxSize().graphicsLayer()) {
                                holder.SaveableStateProvider(tab.name) { page(tab) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Gives [content] its own lifecycle: the screen's while [active], at most CREATED (stopped)
 * otherwise, so lifecycle-aware collectors pause on a page that is not on screen.
 */
@Composable
private fun PageLifecycle(active: Boolean, content: @Composable () -> Unit) {
    val parent = LocalLifecycleOwner.current
    val owner = remember(parent) { PageLifecycleOwner() }
    DisposableEffect(parent, owner) {
        owner.parentState = parent.lifecycle.currentState
        val observer = LifecycleEventObserver { _, _ -> owner.parentState = parent.lifecycle.currentState }
        parent.lifecycle.addObserver(observer)
        onDispose {
            parent.lifecycle.removeObserver(observer)
            owner.destroy()
        }
    }
    SideEffect { owner.active = active }
    CompositionLocalProvider(LocalLifecycleOwner provides owner, content = content)
}

internal class PageLifecycleOwner : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private var destroyed = false

    var parentState: Lifecycle.State = Lifecycle.State.INITIALIZED
        set(value) {
            field = value
            update()
        }
    var active = false
        set(value) {
            if (field == value) return
            field = value
            update()
        }

    private fun update() {
        if (destroyed) return
        val cap = if (active) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
        val next = minOf(parentState, cap)
        // A lifecycle can't go back to INITIALIZED or be DESTROYED and come back: only the parent's end destroys it.
        if (next == Lifecycle.State.DESTROYED || next == Lifecycle.State.INITIALIZED) return
        registry.currentState = next
    }

    fun destroy() {
        if (destroyed) return
        if (registry.currentState != Lifecycle.State.INITIALIZED) registry.currentState = Lifecycle.State.DESTROYED
        destroyed = true
    }
}
