package com.t4kash.app.ui.screen

import com.t4kash.app.ui.service.ApiErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test

class OpportunityMapStatusTest {

    @Test
    fun map_showsTasksWithoutKnowingWhereThePersonIs() {
        assertEquals(MapStatus.RESULTS, status(hasPermission = false, hasPosition = false))
        assertEquals(MapStatus.RESULTS, status(hasPosition = false))
    }

    @Test
    fun radar_cannotWorkWithoutAPosition() {
        assertEquals(
            MapStatus.NEEDS_PERMISSION,
            status(quick = true, hasPermission = false, hasPosition = false)
        )
        assertEquals(MapStatus.LOCATING, status(quick = true, hasPosition = false))
        assertEquals(
            MapStatus.LOCATION_NOT_FOUND,
            status(quick = true, hasPosition = false, isLocationLate = true)
        )
    }

    @Test
    fun errorIsNotAnEmptyMap() {
        assertEquals(
            MapStatus.OFFLINE,
            status(located = 0, visible = 0, hasError = true, error = ApiErrorKind.OFFLINE)
        )
        assertEquals(MapStatus.ERROR, status(located = 0, visible = 0, hasError = true))
    }

    @Test
    fun whatWasAlreadyLoadedStaysOnTheMap() {
        assertEquals(MapStatus.RESULTS, status(hasError = true, error = ApiErrorKind.OFFLINE))
    }

    @Test
    fun failedRadarSearch_isAnErrorEvenWithOldResults() {
        assertEquals(MapStatus.ERROR, status(quick = true, hasError = true))
    }

    @Test
    fun noTasksWithAPlace_isNotTheSameAsNoneInTheRadius() {
        assertEquals(MapStatus.NOTHING_LOCATED, status(located = 0, visible = 0))
        assertEquals(MapStatus.OUT_OF_RADIUS, status(located = 3, visible = 0))
        assertEquals(MapStatus.OUT_OF_RADIUS, status(quick = true, located = 0, visible = 0))
        assertEquals(MapStatus.LOADING, status(located = 0, visible = 0, isLoading = true))
    }

    private fun status(
        quick: Boolean = false,
        hasPermission: Boolean = true,
        hasPosition: Boolean = true,
        isLocationLate: Boolean = false,
        isLoading: Boolean = false,
        hasError: Boolean = false,
        error: ApiErrorKind? = null,
        located: Int = 3,
        visible: Int = 2
    ) = mapStatus(
        isQuick = quick,
        hasPermission = hasPermission,
        hasPosition = hasPosition,
        isLocationLate = isLocationLate,
        isLoading = isLoading,
        hasError = hasError,
        errorKind = error,
        locatedCount = located,
        visibleCount = visible
    )
}
