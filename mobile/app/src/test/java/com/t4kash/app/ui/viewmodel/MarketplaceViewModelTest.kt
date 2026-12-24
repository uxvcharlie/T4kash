package com.t4kash.app.ui.viewmodel

import com.google.gson.Gson
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.CancelJobRequest
import com.t4kash.app.ui.model.CategoryDto
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.PaymentDisputeDto
import com.t4kash.app.ui.model.PaymentDto
import com.t4kash.app.ui.model.TaskDto
import com.t4kash.app.ui.repository.MarketplaceRepository
import com.t4kash.app.ui.service.ApiErrorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class MarketplaceViewModelTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val api = FakeApi()
    private val viewModel =
        MarketplaceViewModel(MarketplaceRepository(api.create()), scope) { USER }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun creatingTheViewModel_doesNotRequestAnything() {
        assertTrue(api.calls.isEmpty())
    }

    @Test
    fun retry_worksWhileTheFirstLoadIsStillWaiting() {
        api.on("getCategories") { awaitCancellation() }
        api.on("getTasks") { awaitCancellation() }
        viewModel.refresh()
        assertTrue(viewModel.uiState.isLoading)

        api.on("getCategories") { emptyList<CategoryDto>() }
        api.on("getTasks") { listOf(task(1)) }
        viewModel.refresh(force = true)

        assertFalse(viewModel.uiState.isLoading)
        assertEquals(listOf(1), viewModel.uiState.tasks.map { it.idTarea })
    }

    @Test
    fun jobsRetry_worksEvenIfTheListIsRecent() {
        api.on("getJobs") { emptyList<JobDto>() }
        viewModel.refreshJobs()
        api.on("getJobs") { listOf(job()) }

        viewModel.refreshJobs(force = true)

        assertEquals(1, viewModel.uiState.jobs.size)
    }

    @Test
    fun firstLoad_triesAgainAloneWhenTheServerWasSleeping() {
        var attempts = 0
        api.on("getCategories") { emptyList<CategoryDto>() }
        api.on("getTasks") {
            attempts += 1
            if (attempts == 1) throw http(502, "")
            listOf(task(1))
        }

        viewModel.refresh()

        assertEquals(2, attempts)
        assertNull(viewModel.uiState.errorMessage)
        assertEquals(1, viewModel.uiState.tasks.size)
    }

    @Test
    fun failedLoad_saysWhatKindOfErrorItWas() {
        api.on("getCategories") { emptyList<CategoryDto>() }
        api.on("getTasks") { throw http(503, "") }

        viewModel.refresh()

        assertEquals(2, api.count("getTasks"))
        assertEquals(ApiErrorKind.SERVER_WAKING, viewModel.uiState.errorKind)
        assertFalse(viewModel.uiState.isLoading)
    }

    @Test
    fun ownTasks_comeFromTheirOwnRouteInAnyStateAndAllPages() {
        val firstPage = List(100) { task(200 - it) }
        api.on("getMyTasks") { (page) ->
            if (page == 0) firstPage else listOf(task(7, "CANCELADA"))
        }

        viewModel.loadMyTasks()

        assertEquals(101, viewModel.uiState.myTasks.size)
        assertEquals("CANCELADA", viewModel.uiState.taskById(7)?.estadoTarea)
        assertTrue(viewModel.uiState.tasks.isEmpty())
    }

    @Test
    fun publishedTask_isAvailableForItsDetail() {
        api.on("createTask") { task(50) }

        viewModel.publishTask(Gson().fromJson("{}", com.t4kash.app.ui.model.CreateTaskRequest::class.java))
        viewModel.clearPublishFeedback()

        assertNotNull(viewModel.uiState.taskById(50))
        assertEquals(listOf(50), viewModel.uiState.myTasks.map { it.idTarea })
    }

    @Test
    fun taskOutsideTheLists_isLoadedById() {
        api.on("getTask") { (id) -> task(id as Int, "ASIGNADA") }

        viewModel.loadTask(33)

        assertEquals("ASIGNADA", viewModel.uiState.taskById(33)?.estadoTarea)
        assertNull(viewModel.uiState.loadingTaskId)
    }

    @Test
    fun cancelJob_updatesTheJobAndItsTask() {
        val requests = mutableListOf<Any?>()
        api.on("getJobs") { listOf(job()) }
        api.on("getMyTasks") { listOf(task(2, "ASIGNADA")) }
        api.on("cancelJob") { arguments ->
            requests.addAll(arguments)
            job(status = "CANCELADO")
        }
        viewModel.refreshJobs()
        viewModel.loadMyTasks()

        viewModel.cancelJob(1, "  Ya no lo necesito  ")

        assertEquals(listOf(1, CancelJobRequest("Ya no lo necesito")), requests)
        assertEquals("CANCELADO", viewModel.uiState.jobs.single().estadoTrabajo)
        assertEquals("CANCELADA", viewModel.uiState.taskById(2)?.estadoTarea)
        assertNull(viewModel.uiState.cancellingJobId)
        assertNotNull(viewModel.uiState.jobCancelMessage)
    }

    @Test
    fun cancelJob_showsWhyItWasNotPossible() {
        api.on("getJobs") { listOf(job()) }
        api.on("cancelJob") { throw http(409, """{"detail":"El trabajo ya tiene entregas."}""") }
        viewModel.refreshJobs()

        viewModel.cancelJob(1, null)

        assertEquals("El trabajo ya tiene entregas.", viewModel.uiState.jobCancelError)
        assertEquals("EN_PROCESO", viewModel.uiState.jobs.single().estadoTrabajo)
        assertNull(viewModel.uiState.cancellingJobId)
    }

    @Test
    fun withdrawApplication_updatesTheHistory() {
        val answer = CompletableDeferred<Unit>()
        api.on("getMyApplications") { listOf(application("PENDIENTE")) }
        api.on("withdrawApplication") {
            answer.await()
            application("RETIRADA")
        }
        viewModel.loadMyApplications()

        viewModel.withdrawApplication(4)
        assertEquals(4, viewModel.uiState.withdrawingApplicationId)
        viewModel.withdrawApplication(4)
        answer.complete(Unit)

        assertEquals(1, api.count("withdrawApplication"))
        assertEquals("RETIRADA", viewModel.uiState.myApplications.single().estadoPostulacion)
        assertNull(viewModel.uiState.withdrawingApplicationId)
        assertNotNull(viewModel.uiState.withdrawMessage)
    }

    @Test
    fun withdrawApplication_showsWhyItWasNotPossible() {
        api.on("withdrawApplication") {
            throw http(409, """{"detail":"La postulación ya fue aceptada."}""")
        }

        viewModel.withdrawApplication(4)

        assertEquals("La postulación ya fue aceptada.", viewModel.uiState.withdrawError)
        assertNull(viewModel.uiState.withdrawingApplicationId)
    }

    @Test
    fun returningFromPagadito_refreshesThePaymentOfTheOpenJob() {
        api.on("getJobs") { listOf(job(payment = "PENDIENTE_PAGO")) }
        viewModel.refreshJobs()
        api.on("getJobs") { awaitCancellation() }
        api.on("getWallet") { awaitCancellation() }
        api.on("refreshPayment") { payment("FONDOS_RETENIDOS") }

        viewModel.refreshPaymentOnReturn(jobId = 1)

        assertEquals("FONDOS_RETENIDOS", viewModel.uiState.jobs.single().pago?.estadoPago)
        assertNotNull(viewModel.uiState.paymentMessage)
    }

    @Test
    fun returningWithNothingToPay_doesNotCallTheServer() {
        api.on("getJobs") { listOf(job(payment = "PAGO_LIBERADO")) }
        viewModel.refreshJobs()

        viewModel.refreshPaymentOnReturn(jobId = 1)
        viewModel.refreshPaymentOnReturn(jobId = 99)

        assertEquals(1, viewModel.uiState.jobs.size)
        assertEquals(0, api.count("refreshPayment"))
    }

    @Test
    fun returningWithoutHavingPaid_doesNotShowAnError() {
        api.on("getJobs") { listOf(job(payment = "PENDIENTE_PAGO")) }
        api.on("refreshPayment") { throw http(409, """{"detail":"Sin transacción."}""") }
        viewModel.refreshJobs()

        viewModel.refreshPaymentOnReturn(jobId = 1)

        assertEquals(1, api.count("refreshPayment"))
        assertNull(viewModel.uiState.walletError)
        assertNull(viewModel.uiState.processingPaymentId)
    }

    @Test
    fun acceptingAnApplication_saysWhichJobWasCreated() {
        api.on("getApplications") { listOf(application("PENDIENTE")) }
        api.on("acceptApplication") { job("PENDIENTE_PAGO", payment = "PENDIENTE_PAGO") }
        viewModel.loadApplications(2)

        viewModel.acceptApplication(viewModel.uiState.applications.single(), "PAGADITO")

        assertEquals(1, viewModel.uiState.acceptedJobId)
        assertEquals("ACEPTADA", viewModel.uiState.applications.single().estadoPostulacion)
        viewModel.clearAcceptedJob()
        assertNull(viewModel.uiState.acceptedJobId)
    }

    @Test
    fun activeDeliveries_areLoadedOnlyForJobsInProgress() {
        api.on("getJobs") {
            listOf(job(), job("FINALIZADO").copy(idTrabajo = 5), job().copy(idTrabajo = 6))
        }
        api.on("getDeliveries") { (id) ->
            if (id == 6) throw http(500, "")
            listOf(delivery("ENVIADA"))
        }
        viewModel.refreshJobs()

        viewModel.loadActiveDeliveries()

        assertEquals(2, api.count("getDeliveries"))
        assertEquals(setOf(1), viewModel.uiState.activeDeliveries.keys)
        assertNull(viewModel.uiState.jobsError)
    }

    @Test
    fun pendingApplications_areCountedOnlyWhereTheyCanExist() {
        api.on("getMyTasks") {
            listOf(
                task(2),
                task(3, "CERRADA"),
                task(4, "ASIGNADA"),
                task(5).copy(tipoOportunidad = "RAPIDA")
            )
        }
        api.on("getApplications") { (id) ->
            if (id == 3) throw http(500, "")
            listOf(application("PENDIENTE"), application("PENDIENTE"), application("RETIRADA"))
        }
        viewModel.loadMyTasks()

        viewModel.loadPendingApplications()

        assertEquals(2, api.count("getApplications"))
        assertEquals(mapOf(2 to 2), viewModel.uiState.pendingApplications)
        assertNull(viewModel.uiState.myTasksError)
    }

    @Test
    fun approvingADelivery_releasesThePaymentOnScreen() {
        api.on("getJobs") { listOf(job(payment = "FONDOS_RETENIDOS")) }
        api.on("approveDelivery") { delivery("APROBADA") }
        viewModel.refreshJobs()

        viewModel.approveDelivery(delivery("ENVIADA"))

        val job = viewModel.uiState.jobs.single()
        assertEquals("FINALIZADO", job.estadoTrabajo)
        assertEquals("PAGO_LIBERADO", job.pago?.estadoPago)
    }

    @Test
    fun openingADispute_updatesThePaymentOfTheJob() {
        api.on("getJobs") { listOf(job(payment = "FONDOS_RETENIDOS")) }
        viewModel.refreshJobs()
        api.on("getJobs") { awaitCancellation() }
        api.on("getWallet") { awaitCancellation() }
        api.on("openPaymentDispute") {
            Gson().fromJson("{}", PaymentDisputeDto::class.java)
        }

        viewModel.openPaymentDispute(3, "Motivo", "Descripción larga", "REEMBOLSO_CLIENTE")

        assertEquals("EN_DISPUTA", viewModel.uiState.jobs.single().pago?.estadoPago)
        assertNull(viewModel.uiState.openingDisputePaymentId)
        assertNotNull(viewModel.uiState.paymentMessage)
    }

    private fun http(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody()))

    private fun task(id: Int, status: String = "PUBLICADA"): TaskDto = Gson().fromJson(
        """{"idTarea":$id,"titulo":"Tarea $id","estadoTarea":"$status","idCliente":$USER,"fechaPublicacion":"","descripcion":"","tipoOportunidad":"TAREA","visibilidad":"PUBLICA"}""",
        TaskDto::class.java
    )

    private fun job(status: String = "EN_PROCESO", payment: String? = null): JobDto =
        Gson().fromJson(
            """{"idTrabajo":1,"idTarea":2,"idEstudiante":9,"idCliente":$USER,"fechaInicio":"","estadoTrabajo":"$status"}""",
            JobDto::class.java
        ).copy(pago = payment?.let(::payment))

    private fun payment(status: String): PaymentDto = Gson().fromJson(
        """{"idPago":3,"idTrabajo":1,"proveedorPago":"PAGADITO","entornoPago":"SANDBOX","metodoPago":"PAGADITO","monedaCobro":"NIO","fechaCreacion":"","fechaActualizacion":"","estadoPago":"$status"}""",
        PaymentDto::class.java
    )

    private fun application(status: String): ApplicationDto = Gson().fromJson(
        """{"idPostulacion":4,"idTarea":2,"idEstudiante":$USER,"fechaPostulacion":"","estadoPostulacion":"$status","numeroIntento":1}""",
        ApplicationDto::class.java
    )

    private fun delivery(status: String): DeliveryDto = Gson().fromJson(
        """{"idEntrega":8,"idTrabajo":1,"descripcionEntrega":"","fechaEntrega":"","estadoEntrega":"$status","comentarios":[],"revisiones":[]}""",
        DeliveryDto::class.java
    )

    private companion object {
        const val USER = 1
    }
}
