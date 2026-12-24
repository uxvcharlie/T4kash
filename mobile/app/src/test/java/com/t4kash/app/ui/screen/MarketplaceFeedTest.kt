package com.t4kash.app.ui.screen

import com.t4kash.app.ui.service.ApiErrorKind
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketplaceFeedTest {
    private val tasks = listOf(
        task(id = 1, title = "Diseño de menú", categoryId = 1),
        task(id = 2, title = "Clases de álgebra", categoryId = 2),
        task(id = 3, title = "Mandado", type = "RAPIDA"),
        task(id = 4, title = "Asignada", status = "ASIGNADA")
    )

    @Test
    fun onlyOpenOpportunitiesAreListed() {
        assertEquals(listOf(1, 2), openOpportunities(tasks).map { it.idTarea })
    }

    @Test
    fun search_ignoresAccentsCaseAndSpaces() {
        assertEquals(listOf(1), filterOpportunities(tasks, " MENU ", 0).map { it.idTarea })
        assertEquals(listOf(2), filterOpportunities(tasks, "algebra", 2).map { it.idTarea })
        assertEquals(emptyList<Int>(), filterOpportunities(tasks, "algebra", 1).map { it.idTarea })
    }

    @Test
    fun anErrorIsNeverShownAsAnEmptyList() {
        assertEquals(FeedStatus.OFFLINE, status(error = ApiErrorKind.OFFLINE))
        assertEquals(FeedStatus.WAKING, status(error = ApiErrorKind.SERVER_WAKING))
        listOf(
            ApiErrorKind.TIMEOUT,
            ApiErrorKind.SERVER,
            ApiErrorKind.REQUEST,
            ApiErrorKind.UNKNOWN,
            null
        ).forEach {
            assertEquals(FeedStatus.ERROR, status(error = it))
        }
    }

    @Test
    fun loadingAndStartingServer_areDifferent() {
        assertEquals(FeedStatus.LOADING, status(isLoading = true, hasError = false))
        assertEquals(
            FeedStatus.WAKING_LOADING,
            status(isLoading = true, isWaking = true, hasError = false)
        )
    }

    @Test
    fun emptyAndWithoutResults_areDifferent() {
        assertEquals(FeedStatus.EMPTY, status(hasError = false))
        assertEquals(FeedStatus.NO_RESULTS, status(open = 2, visible = 0, hasError = false))
    }

    @Test
    fun whatWasAlreadyLoadedStaysOnScreen() {
        assertEquals(
            FeedStatus.CONTENT,
            status(open = 2, visible = 2, error = ApiErrorKind.OFFLINE)
        )
        assertEquals(FeedStatus.CONTENT, status(open = 2, visible = 1, isLoading = true))
    }

    private fun status(
        open: Int = 0,
        visible: Int = 0,
        isLoading: Boolean = false,
        isWaking: Boolean = false,
        hasError: Boolean = true,
        error: ApiErrorKind? = null
    ) = feedStatus(
        openCount = open,
        visibleCount = visible,
        isLoading = isLoading,
        isWakingServer = isWaking,
        hasError = hasError,
        errorKind = error
    )
}
