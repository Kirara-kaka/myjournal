@file:OptIn(
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)
package com.myjournal

import android.animation.ValueAnimator
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.launch

internal enum class JournalPage { HOME, SEARCH, SETTINGS, APPEARANCE, READ, EDITOR }

internal enum class EntryOrigin { HOME, REVIEW, SEARCH }

internal data class JournalRoute(
    val page: JournalPage = JournalPage.HOME,
    val entryId: String? = null,
    val entryOrigin: EntryOrigin = EntryOrigin.HOME,
) {
    val parent: JournalRoute? get() = when (page) {
        JournalPage.HOME -> null
        JournalPage.SEARCH, JournalPage.SETTINGS -> JournalRoute()
        JournalPage.APPEARANCE -> JournalRoute(JournalPage.SETTINGS)
        JournalPage.READ -> JournalRoute(if (entryOrigin == EntryOrigin.SEARCH) JournalPage.SEARCH else JournalPage.HOME)
        JournalPage.EDITOR -> if (entryId == null) JournalRoute() else copy(page = JournalPage.READ)
    }

    val stateKey get() = "${page.name}:${entryId.orEmpty()}:$entryOrigin"

    fun movementTo(target: JournalRoute) = when {
        target.parent == this && target.page == JournalPage.EDITOR && target.entryId == null -> PageMovement.UP
        parent == target && page == JournalPage.EDITOR && entryId == null -> PageMovement.DOWN
        parent == target -> PageMovement.BACK
        else -> PageMovement.FORWARD
    }
}

internal enum class PageMovement(
    val isReturn: Boolean,
    val vertical: Boolean,
    val incomingDp: Int,
    val outgoingDp: Int,
) {
    FORWARD(false, false, 20, 9),
    BACK(true, false, 36, 14),
    UP(false, true, 18, 8),
    DOWN(true, true, 32, 8),
}

internal val JournalMotionScheme = MotionScheme.standard()

// Return keeps the 0.3.4 timeline; entries restore the springs used in 0.3.1.
internal object JournalPageTiming {
    const val returnMillis = 300
    private const val entrySpringTimeScale = 1.24f
    val travel = CubicBezierEasing(0.34f, 0.06f, 0.62f, 0.92f)
    // The outgoing page starts fading once the incoming page is visibly in motion.
    val outgoingFade = Easing { p -> travel.transform(((p - 0.16f) / 0.84f).coerceIn(0f, 1f)) }

    fun <T> entrySpring(spec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (spec is SpringSpec<T>) spring(
            dampingRatio = spec.dampingRatio,
            stiffness = spec.stiffness / (entrySpringTimeScale * entrySpringTimeScale),
            visibilityThreshold = spec.visibilityThreshold,
        ) else spec
}

/** Only real app navigation is here; sheets/dialogs and IME keep their own handlers. */
@Composable
internal fun JournalPageHost(
    route: JournalRoute,
    onBack: (JournalRoute) -> Unit,
    modifier: Modifier = Modifier,
    canBack: Boolean = true,
    content: @Composable (JournalRoute, Modifier, @Composable (JournalEntry) -> Modifier) -> Unit,
) {
    val state = remember { SeekableTransitionState(route) }
    val transition = rememberTransition(state, label = "journal pages")
    val holder = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val onBackNow by rememberUpdatedState(onBack)
    val actual by rememberUpdatedState(route)
    var gesture by remember { mutableStateOf(false) }
    var rollback by remember { mutableStateOf<Job?>(null) }
    val motion = MaterialTheme.motionScheme
    val rollbackEffects = remember(motion) { motion.fastEffectsSpec<Float>() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val density = LocalDensity.current
    val newPageSpatial = remember(motion) { JournalPageTiming.entrySpring(motion.defaultSpatialSpec<IntOffset>()) }
    val oldPageSpatial = remember(motion) { JournalPageTiming.entrySpring(motion.fastSpatialSpec<IntOffset>()) }
    val newPageFade = remember(motion) { JournalPageTiming.entrySpring(motion.defaultEffectsSpec<Float>()) }
    val oldPageFade = remember(motion) { JournalPageTiming.entrySpring(motion.fastEffectsSpec<Float>()) }
    val entryTitleMotion = remember(motion) { JournalPageTiming.entrySpring(motion.defaultSpatialSpec<Rect>()) }

    LaunchedEffect(route, gesture) {
        if (!gesture && state.currentState != route) state.animateTo(route)
    }

    PredictiveBackHandler(enabled = route.parent != null) { progress ->
        val source = actual
        val target = source.parent ?: return@PredictiveBackHandler
        if (!canBack) {
            progress.collect {}
            return@PredictiveBackHandler
        }
        rollback?.cancelAndJoin()
        gesture = true
        var completed = false
        try {
            // A back press can interrupt a forward animation before its destination settles.
            if (state.currentState != source) state.snapTo(source)
            progress.collect { event ->
                if (ValueAnimator.areAnimatorsEnabled() && actual == source) {
                    state.seekTo(event.progress.coerceIn(0f, 1f), target)
                }
            }
            if (actual == source) {
                onBackNow(source)
                completed = true
            }
        } catch (cancelled: CancellationException) {
            // Restore in the composition scope, not in the cancelled gesture coroutine.
            rollback = scope.launch {
                try {
                    if (actual == source && state.targetState != source) {
                        val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
                        if (scale > 0f && ValueAnimator.areAnimatorsEnabled()) {
                            val animation = TargetBasedAnimation(
                                rollbackEffects, Float.VectorConverter, state.fraction, 0f,
                            )
                            val start = withFrameNanos { it }
                            do {
                                val elapsed = withFrameNanos { ((it - start) / scale).toLong() }
                                if (actual != source) break
                                state.seekTo(animation.getValueFromNanos(elapsed).coerceIn(0f, 1f))
                            } while (!animation.isFinishedFromNanos(elapsed))
                        }
                        if (actual == source) state.snapTo(source)
                    }
                } finally {
                    gesture = false
                }
            }
            throw cancelled
        } finally {
            if (completed || actual != source) gesture = false
        }
    }

    SharedTransitionLayout(modifier) {
        val sharedScope = this
        transition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = androidx.compose.ui.Alignment.TopStart,
            transitionSpec = {
                val movement = initialState.movementTo(targetState)
                val sign = (if (movement.isReturn) -1 else 1) *
                    (if (!movement.vertical && rtl) -1 else 1)
                val incoming = with(density) { movement.incomingDp.dp.roundToPx() } * sign
                val outgoing = with(density) { movement.outgoingDp.dp.roundToPx() } * -sign
                val duration = JournalPageTiming.returnMillis
                val spatial = tween<IntOffset>(duration, easing = JournalPageTiming.travel)
                val enterMotion = if (movement.isReturn) spatial else newPageSpatial
                val exitMotion = if (movement.isReturn) spatial else oldPageSpatial
                val enterFade = if (movement.isReturn) tween(duration, easing = JournalPageTiming.travel) else newPageFade
                val exitFade = if (movement.isReturn) tween(duration, easing = JournalPageTiming.outgoingFade) else oldPageFade
                val enter = (if (movement.vertical) slideInVertically(enterMotion) { incoming }
                    else slideInHorizontally(enterMotion) { incoming }) + fadeIn(enterFade)
                val exit = (if (movement.vertical) slideOutVertically(exitMotion) { outgoing }
                    else slideOutHorizontally(exitMotion) { outgoing }) + fadeOut(exitFade)
                (enter togetherWith exit).using(null)
            },
            contentKey = { it.stateKey },
        ) { screen ->
            val visibleScope = this
            val inactive = screen != route || gesture
            val surface = MaterialTheme.colorScheme.surface
            Box(Modifier.fillMaxSize().background(surface).then(
                if (inactive) Modifier.semantics { hideFromAccessibility() }.pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                } else Modifier
            )) {
                val shareTitles = screen.page == JournalPage.HOME ||
                    (screen.page == JournalPage.READ && screen.entryOrigin == EntryOrigin.HOME)
                val returningTitle = transition.currentState.movementTo(transition.targetState).isReturn
                val destination: @Composable () -> Unit = {
                    content(screen, Modifier.fillMaxSize()) { entry ->
                        if (!shareTitles || entry.title.isBlank()) Modifier else with(sharedScope) {
                            val sharedTitle = rememberSharedContentState("journal-title-${entry.id}")
                            if (returningTitle) {
                                val duration = JournalPageTiming.returnMillis
                                Modifier.sharedBounds(
                                    sharedContentState = sharedTitle,
                                    animatedVisibilityScope = visibleScope,
                                    enter = fadeIn(tween(duration, easing = JournalPageTiming.travel)),
                                    exit = fadeOut(tween(duration, easing = JournalPageTiming.outgoingFade)),
                                    boundsTransform = { _, _ -> tween(duration, easing = JournalPageTiming.travel) },
                                )
                            } else {
                                Modifier.sharedBounds(
                                    sharedContentState = sharedTitle,
                                    animatedVisibilityScope = visibleScope,
                                    boundsTransform = { _, _ -> entryTitleMotion },
                                )
                            }
                        }
                    }
                }
                // Save scroll for the four stable pages; don't accumulate a saved-state entry per diary.
                if (screen.entryId == null && screen.page != JournalPage.EDITOR) {
                    holder.SaveableStateProvider(screen.stateKey, destination)
                } else destination()
            }
        }
    }
}

private data class PaletteRamp(val from: ColorScheme, val to: ColorScheme, val fraction: Animatable<Float, AnimationVector1D>)

@Composable
internal fun animatedJournalColors(target: ColorScheme): ColorScheme {
    var ramp by remember { mutableStateOf(PaletteRamp(target, target, Animatable(1f))) }
    LaunchedEffect(target) {
        if (ramp.to !== target) {
            val next = PaletteRamp(blendJournalColors(ramp.from, ramp.to, ramp.fraction.value), target, Animatable(0f))
            ramp = next
            next.fraction.animateTo(1f, JournalMotionScheme.fastEffectsSpec())
        }
    }
    return blendJournalColors(ramp.from, ramp.to, ramp.fraction.value)
}

private fun blendJournalColors(a: ColorScheme, b: ColorScheme, p: Float): ColorScheme {
    if (p >= 1f || a === b) return b
    if (p <= 0f) return a
    return b.copy(
        primary = lerp(a.primary, b.primary, p),
        onPrimary = lerp(a.onPrimary, b.onPrimary, p),
        primaryContainer = lerp(a.primaryContainer, b.primaryContainer, p),
        onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, p),
        inversePrimary = lerp(a.inversePrimary, b.inversePrimary, p),
        secondary = lerp(a.secondary, b.secondary, p),
        onSecondary = lerp(a.onSecondary, b.onSecondary, p),
        secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, p),
        onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, p),
        tertiary = lerp(a.tertiary, b.tertiary, p),
        onTertiary = lerp(a.onTertiary, b.onTertiary, p),
        tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, p),
        onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, p),
        background = lerp(a.background, b.background, p),
        onBackground = lerp(a.onBackground, b.onBackground, p),
        surface = lerp(a.surface, b.surface, p),
        onSurface = lerp(a.onSurface, b.onSurface, p),
        surfaceVariant = lerp(a.surfaceVariant, b.surfaceVariant, p),
        onSurfaceVariant = lerp(a.onSurfaceVariant, b.onSurfaceVariant, p),
        surfaceTint = lerp(a.surfaceTint, b.surfaceTint, p),
        inverseSurface = lerp(a.inverseSurface, b.inverseSurface, p),
        inverseOnSurface = lerp(a.inverseOnSurface, b.inverseOnSurface, p),
        error = lerp(a.error, b.error, p),
        onError = lerp(a.onError, b.onError, p),
        errorContainer = lerp(a.errorContainer, b.errorContainer, p),
        onErrorContainer = lerp(a.onErrorContainer, b.onErrorContainer, p),
        outline = lerp(a.outline, b.outline, p),
        outlineVariant = lerp(a.outlineVariant, b.outlineVariant, p),
        scrim = lerp(a.scrim, b.scrim, p),
        surfaceBright = lerp(a.surfaceBright, b.surfaceBright, p),
        surfaceDim = lerp(a.surfaceDim, b.surfaceDim, p),
        surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, p),
        surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, p),
        surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, p),
        surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, p),
        surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, p),
        primaryFixed = lerp(a.primaryFixed, b.primaryFixed, p),
        primaryFixedDim = lerp(a.primaryFixedDim, b.primaryFixedDim, p),
        onPrimaryFixed = lerp(a.onPrimaryFixed, b.onPrimaryFixed, p),
        onPrimaryFixedVariant = lerp(a.onPrimaryFixedVariant, b.onPrimaryFixedVariant, p),
        secondaryFixed = lerp(a.secondaryFixed, b.secondaryFixed, p),
        secondaryFixedDim = lerp(a.secondaryFixedDim, b.secondaryFixedDim, p),
        onSecondaryFixed = lerp(a.onSecondaryFixed, b.onSecondaryFixed, p),
        onSecondaryFixedVariant = lerp(a.onSecondaryFixedVariant, b.onSecondaryFixedVariant, p),
        tertiaryFixed = lerp(a.tertiaryFixed, b.tertiaryFixed, p),
        tertiaryFixedDim = lerp(a.tertiaryFixedDim, b.tertiaryFixedDim, p),
        onTertiaryFixed = lerp(a.onTertiaryFixed, b.onTertiaryFixed, p),
        onTertiaryFixedVariant = lerp(a.onTertiaryFixedVariant, b.onTertiaryFixedVariant, p),
    )
}
