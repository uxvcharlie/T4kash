package com.t4kash.app.ui.screen

import com.google.gson.Gson
import com.t4kash.app.ui.model.ApplicationDto
import com.t4kash.app.ui.model.TaskDto

internal fun task(
    status: String = "PUBLICADA",
    type: String = "TAREA",
    modality: String? = "REMOTA",
    applicationDeadline: String? = "2026-12-30T10:00:00",
    id: Int = 7,
    title: String = "Afiche para la feria",
    categoryId: Int = 1,
    latitude: Double? = null,
    longitude: Double? = null
): TaskDto = Gson().fromJson(
    """{"idTarea":$id,"titulo":"$title","descripcion":"Diseño de un afiche a color",
        "presupuesto":500.0,"fechaPublicacion":"$NOW","estadoTarea":"$status",
        "idCategoria":$categoryId,"idCliente":$CLIENT_ID,"tipoOportunidad":"$type",
        "visibilidad":"PUBLICA"}""",
    TaskDto::class.java
).copy(
    modalidad = modality,
    fechaLimitePostulacion = applicationDeadline,
    fechaLimite = "2027-01-05T10:00:00",
    latitud = latitude,
    longitud = longitude
)

internal fun application(status: String, attempt: Int = 1): ApplicationDto = Gson().fromJson(
    """{"idPostulacion":4,"idTarea":7,"idEstudiante":$STUDENT_ID,"fechaPostulacion":"$NOW",
        "estadoPostulacion":"$status","numeroIntento":$attempt}""",
    ApplicationDto::class.java
)
