package com.ubercharged.driverdriver

// Back changes what the user is reviewing. The actual folder, transfer and
// archive checks still determine which actions are available.
internal enum class SimpleReview { FOLDER, DRIVER }
internal enum class SimpleBack(@androidx.annotation.StringRes val label: Int) {
    MODES(R.string.back_mode), FOLDER(R.string.back_folder), DRIVER(R.string.back_driver), PREVIOUS(R.string.previous_driver)
}

internal fun GuideAction.reviewing(review: SimpleReview?): GuideAction = when {
    review == SimpleReview.FOLDER && (this == GuideAction.INSTALL || this == GuideAction.DOWNLOAD ||
        this == GuideAction.TRANSFER) -> GuideAction.REVIEW_FOLDER
    review == SimpleReview.DRIVER && this == GuideAction.INSTALL -> GuideAction.REVIEW_DRIVER
    else -> this
}

internal fun GuideAction.previousStep(hasPrevious: Boolean): SimpleBack = when {
    this == GuideAction.FOLDER || this == GuideAction.REVIEW_FOLDER -> SimpleBack.MODES
    this == GuideAction.INSTALL -> SimpleBack.DRIVER
    hasPrevious -> SimpleBack.PREVIOUS
    this == GuideAction.REVIEW_DRIVER || this == GuideAction.DOWNLOAD || this == GuideAction.TRANSFER -> SimpleBack.FOLDER
    else -> SimpleBack.MODES
}
