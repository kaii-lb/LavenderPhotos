package com.kaii.photos.presentation.single_photos_views

import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import com.kaii.photos.LocalNavController
import com.kaii.photos.helpers.rememberVibratorManager
import com.kaii.photos.helpers.vibrateShort

class DismissDragState<T>(
    val state: AnchoredDraggableState<T>,
    val flingBehavior: FlingBehavior,
    screenHeightPx: Float
) {
    companion object {
        fun <T> Modifier.barScaleModifier(state: DismissDragState<T>) = this
            .graphicsLayer {
                scaleX = 1f - state.progress * 0.1f
                scaleY = 1f - state.progress * 0.1f
            }
    }

    var enabled by mutableStateOf(true)

    val progress by derivedStateOf {
        if (enabled) {
            val dragOffset = state.requireOffset().coerceAtLeast(0f)
            (dragOffset / screenHeightPx).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    suspend fun snapto(target: T) = state.snapTo(target)
}

@Composable
fun <T> rememberDismissDragState(
    initialValue: T,
    anchors: DraggableAnchors<T>
): DismissDragState<T> {
    val state = remember {
        AnchoredDraggableState(
            initialValue = initialValue,
            anchors = anchors
        )
    }

    LaunchedEffect(anchors) { state.updateAnchors(anchors) }

    val flingBehaviour = AnchoredDraggableDefaults.flingBehavior(
        state = state,
        positionalThreshold = { total: Float ->
            total * 0.4f
        },
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()
    )

    val screenHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
    return remember(screenHeightPx, flingBehaviour) {
        DismissDragState(
            state = state,
            flingBehavior = flingBehaviour,
            screenHeightPx = screenHeightPx
        )
    }
}

internal const val INFO_ANCHOR_FRACTION = 0.35f

internal fun buildSinglePhotoAnchors(
    screenHeightPx: Float,
    privacyMode: Boolean
): DraggableAnchors<DismissAnchors> = DraggableAnchors {
    DismissAnchors.Info at -screenHeightPx * INFO_ANCHOR_FRACTION
    DismissAnchors.Resting at 0f
    if (!privacyMode) DismissAnchors.Dismissed at screenHeightPx
}

@Composable
fun rememberDismissSinglePhotoState(
    privacyMode: () -> Boolean,
    onSwipeUp: () -> Unit = {}
): DismissDragState<DismissAnchors> {
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val screenHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
    val privateMode = privacyMode()
    val anchors = remember(screenHeightPx, privateMode) {
        buildSinglePhotoAnchors(screenHeightPx, privateMode)
    }

    val draggableState = rememberDismissDragState(
        initialValue = DismissAnchors.Resting,
        anchors = anchors
    )

    val navController = LocalNavController.current
    val vibratorManager = rememberVibratorManager()
    LaunchedEffect(draggableState.state.settledValue) {
        when (draggableState.state.settledValue) {
            DismissAnchors.Info -> {
                vibratorManager.vibrateShort()
                currentOnSwipeUp()
                draggableState.snapto(DismissAnchors.Resting)
            }

            DismissAnchors.Dismissed -> if (!privateMode && draggableState.enabled) {
                vibratorManager.vibrateShort()
                navController.popBackStack()
            }

            DismissAnchors.Resting -> Unit
        }
    }

    LaunchedEffect(draggableState, privateMode) {
        draggableState.enabled = !privateMode
        draggableState.snapto(DismissAnchors.Resting)
    }

    return draggableState
}