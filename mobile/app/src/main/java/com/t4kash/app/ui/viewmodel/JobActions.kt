package com.t4kash.app.ui.viewmodel

import com.t4kash.app.ui.model.CancelJobRequest
import com.t4kash.app.ui.repository.MarketplaceRepository
import com.t4kash.app.ui.service.ApiResult

internal class JobActions(
    private val repository: MarketplaceRepository,
    private val scope: SessionScope,
    private val state: MarketplaceStateProvider,
    private val updateState: MarketplaceStateUpdater
) {
    fun cancel(jobId: Int, reason: String?, onCancelled: () -> Unit) {
        if (state().cancellingJobId != null) return
        scope.launch {
            updateState {
                it.copy(
                    cancellingJobId = jobId,
                    jobCancelError = null,
                    jobCancelMessage = null
                )
            }
            val request = CancelJobRequest(
                motivo = reason?.trim()?.take(MAX_REASON_LENGTH)?.takeIf { it.isNotEmpty() }
            )
            when (val result = repository.cancelJob(jobId, request)) {
                is ApiResult.Success -> {
                    updateState { current ->
                        current.copy(
                            cancellingJobId = null,
                            jobs = current.jobs.map {
                                if (it.idTrabajo == jobId) {
                                    result.data.copy(pago = result.data.pago ?: it.pago)
                                } else {
                                    it
                                }
                            },
                            jobCancelMessage = "Trabajo cancelado. Le avisamos a la otra persona."
                        ).mapTask(result.data.idTarea) { it.copy(estadoTarea = "CANCELADA") }
                    }
                    onCancelled()
                }

                is ApiResult.Error -> updateState {
                    it.copy(
                        cancellingJobId = null,
                        jobCancelError = result.message
                    )
                }
            }
        }
    }

    fun clearFeedback() {
        updateState { it.copy(jobCancelError = null, jobCancelMessage = null) }
    }

    private companion object {
        const val MAX_REASON_LENGTH = 300
    }
}
