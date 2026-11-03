package com.astroveda.app.ui.settings

/** What flipping the daily-reminder switch should do, given the notification permission state. */
internal object ReminderToggle {

    enum class Action { ENABLE, REQUEST_PERMISSION, OPEN_SETTINGS, DISABLE }

    /**
     * @param notificationsAllowed the app may post notifications right now.
     * @param needsRuntimePermission Android 13+ without POST_NOTIFICATIONS granted.
     * @param permissionAsked the system dialog has been shown before.
     * @param showRationale the system would still show its dialog (Activity.shouldShowRequestPermissionRationale).
     */
    fun onToggle(
        turnOn: Boolean,
        notificationsAllowed: Boolean,
        needsRuntimePermission: Boolean,
        permissionAsked: Boolean,
        showRationale: Boolean,
    ): Action = when {
        !turnOn -> Action.DISABLE
        notificationsAllowed -> Action.ENABLE
        needsRuntimePermission && (!permissionAsked || showRationale) -> Action.REQUEST_PERMISSION
        else -> Action.OPEN_SETTINGS
    }
}
