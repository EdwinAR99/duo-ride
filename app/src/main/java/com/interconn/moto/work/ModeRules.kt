package com.interconn.moto.work

/** Un solo modo activo por teléfono: intercom o trabajo (spec companion-link). */
object ModeRules {
    enum class ShareBlock { INTERCOM_ACTIVE, NOT_LINKED, IS_BIKE }

    fun canStartIntercom(work: WorkConfig) = !work.active

    fun canReceive(work: WorkConfig, intercomActive: Boolean) =
        work.linked && work.role == WorkRole.BIKE && !intercomActive

    /** Por qué este teléfono no puede enviar una captura, o null si puede. */
    fun shareBlock(work: WorkConfig, intercomActive: Boolean): ShareBlock? = when {
        intercomActive -> ShareBlock.INTERCOM_ACTIVE
        work.role == WorkRole.BIKE -> ShareBlock.IS_BIKE
        !work.linked -> ShareBlock.NOT_LINKED
        else -> null
    }
}
