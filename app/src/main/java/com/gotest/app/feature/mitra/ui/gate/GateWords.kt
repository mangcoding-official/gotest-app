package com.gotest.app.feature.mitra.ui.gate

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gotest.app.R
import com.gotest.app.feature.mitra.domain.GateKind
import com.gotest.app.feature.mitra.domain.GatePlan

/** The words of each kind on Jenis and Data (web Start CHOICES and Details TITLES); null for an unknown kind. */
internal enum class GateWords(
    val type: String,
    @param:StringRes val choice: Int,
    @param:StringRes val hint: Int,
    @param:StringRes val title: Int,
    @param:StringRes val nameLabel: Int,
    @param:StringRes val placeholder: Int,
) {
    Family(
        GateKind.FAMILY,
        R.string.gate_kind_family,
        R.string.gate_kind_family_hint,
        R.string.gate_details_family_title,
        R.string.gate_details_family_name,
        R.string.gate_details_family_placeholder,
    ),
    Tutor(
        "guru",
        R.string.gate_kind_tutor,
        R.string.gate_kind_tutor_hint,
        R.string.gate_details_tutor_title,
        R.string.gate_details_tutor_name,
        R.string.gate_details_tutor_placeholder,
    ),
    School(
        "sekolah",
        R.string.gate_kind_school,
        R.string.gate_kind_school_hint,
        R.string.gate_details_school_title,
        R.string.gate_details_school_name,
        R.string.gate_details_school_placeholder,
    ),
    Tutoring(
        "bimbel",
        R.string.gate_kind_tutoring,
        R.string.gate_kind_tutoring_hint,
        R.string.gate_details_tutoring_title,
        R.string.gate_details_tutoring_name,
        R.string.gate_details_tutoring_placeholder,
    ),
    ;

    companion object {
        fun of(type: String): GateWords? = entries.firstOrNull { it.type == type }
    }
}

/** "2 orang tua, 5 anak" for a keluarga, "100 siswa" otherwise (web Details planSize). */
@Composable
internal fun planSize(
    type: String,
    plan: GatePlan,
): String {
    val unlimited = stringResource(R.string.gate_plan_unlimited)
    val children = plan.children?.toString() ?: unlimited
    return if (type == GateKind.FAMILY) {
        stringResource(R.string.gate_plan_family_size, plan.adults?.toString() ?: unlimited, children)
    } else {
        stringResource(R.string.gate_plan_student_size, children)
    }
}
