package com.example.cloud

const val PLAY_LISTING = "https://play.google.com/store/apps/details?id=com.byrj.potato"
internal const val PLAY_UPDATE_CODE = "update_play_version_code"
internal const val DEV_UPDATE_CODE = "update_dev_version_code"

internal fun updateCodeKey(developer: Boolean) = if (developer) DEV_UPDATE_CODE else PLAY_UPDATE_CODE

data class UpdatePrompt(
    val targetCode: Long,
    val title: String,
    val message: String,
    val reminderHours: Long
) {
    fun due(installedCode: Int, lastCode: Long, lastShown: Long, now: Long): Boolean {
        if (targetCode !in (installedCode.toLong() + 1)..2_100_000_000L) return false
        if (targetCode != lastCode || now < lastShown) return true
        return now - lastShown >= reminderHours.coerceIn(24L, 720L) * 3_600_000L
    }
}
