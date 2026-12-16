package com.gotest.app.feature.ruang.ui.components

import com.gotest.app.feature.ruang.domain.MitraMembership
import com.gotest.app.feature.ruang.domain.RuangPractice
import com.gotest.app.feature.ruang.domain.RuangRepository

/** Whether the account's Mitra [code] is a keluarga, from its type in `GET /akun`; false when that is not known. */
internal suspend fun RuangRepository.isFamily(code: String): Boolean =
    memberships().getOrNull()?.firstOrNull { it.code == code }?.type == MitraMembership.TYPE_FAMILY

/** A keluarga the account is a child in now. */
internal val MitraMembership.isChildOfFamily: Boolean
    get() = !former && role == MitraMembership.ROLE_STUDENT && type == MitraMembership.TYPE_FAMILY

/** "Belum dikerjakan" for a child (T-071 K23): never finished, or a new try still running. */
internal val RuangPractice.isToDo: Boolean get() = continueAttemptId != null || finishedCount == 0
