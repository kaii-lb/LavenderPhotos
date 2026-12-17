package com.kaii.photos

import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import com.kaii.photos.presentation.single_photos_views.DismissAnchors
import com.kaii.photos.presentation.single_photos_views.DismissDragState
import com.kaii.photos.presentation.single_photos_views.buildSinglePhotoAnchors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DismissDragStateTest {
    @Test
    fun upwardDragsReachInfoAndDownwardDragsReachDismissed() {
        val anchors = buildSinglePhotoAnchors(2000f, privacyMode = false)

        assertEquals(-700f, anchors.positionOf(DismissAnchors.Info), 0f)
        assertEquals(0f, anchors.positionOf(DismissAnchors.Resting), 0f)
        assertEquals(2000f, anchors.positionOf(DismissAnchors.Dismissed), 0f)
        assertEquals(DismissAnchors.Info, anchors.closestAnchor(-500f))
        assertEquals(DismissAnchors.Resting, anchors.closestAnchor(-50f))
        assertEquals(DismissAnchors.Dismissed, anchors.closestAnchor(1500f))
    }

    @Test
    fun privacyModeOnlyRemovesDismissedAnchor() {
        val anchors = buildSinglePhotoAnchors(2000f, privacyMode = true)

        assertEquals(-700f, anchors.positionOf(DismissAnchors.Info), 0f)
        assertEquals(0f, anchors.positionOf(DismissAnchors.Resting), 0f)
        assertFalse(anchors.hasAnchorFor(DismissAnchors.Dismissed))
        assertEquals(DismissAnchors.Resting, anchors.closestAnchor(1500f))
    }

    @Test
    fun progressOnlyTracksEnabledDownwardDrags() = runBlocking {
        val state = AnchoredDraggableState(
            initialValue = DismissAnchors.Resting,
            anchors = buildSinglePhotoAnchors(2000f, privacyMode = false)
        )
        val drag = DismissDragState(
            state = state,
            flingBehavior = object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float) = initialVelocity
            },
            screenHeightPx = 2000f
        )

        state.anchoredDrag { _ -> dragTo(-500f) }
        assertEquals(-500f, state.requireOffset(), 0f)
        assertEquals(0f, drag.progress, 0f)
        state.anchoredDrag { _ -> dragTo(500f) }
        assertEquals(0.25f, drag.progress, 0f)
        state.anchoredDrag { _ -> dragTo(2000f) }
        assertEquals(1f, drag.progress, 0f)
        drag.enabled = false
        assertEquals(0f, drag.progress, 0f)
    }
}
