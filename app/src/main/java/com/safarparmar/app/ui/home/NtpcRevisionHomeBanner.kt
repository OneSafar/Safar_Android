package com.safarparmar.app.ui.home

import com.safarparmar.app.R
import com.safarparmar.app.ui.studyplanner.revision.NtpcRevisionExam
import com.safarparmar.app.ui.studyplanner.revision.RrbRevisionWindow

internal fun ntpcRevisionBannerAudience(): Int? {
    val graduateOpen = RrbRevisionWindow.isOpen(NtpcRevisionExam.GRADUATE)
    val undergraduateOpen = RrbRevisionWindow.isOpen(NtpcRevisionExam.UNDERGRADUATE)
    return when {
        graduateOpen && undergraduateOpen -> R.string.home_banner_ntpc_both
        graduateOpen -> R.string.home_banner_ntpc_graduate
        undergraduateOpen -> R.string.home_banner_ntpc_undergraduate
        else -> null
    }
}
