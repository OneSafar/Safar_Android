package com.safarparmar.app.notifications

import java.net.URI

/** Presentation only: never starts a timer or performs an action until the user taps. */
data class NotificationCta(val label: String, val deepLink: String) {
    companion object {
        fun resolve(data: Map<String, String>): NotificationCta? {
            val link = data["deepLink"]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val uri = runCatching { URI(link) }.getOrNull() ?: return null
            // App route hosts include underscores (study_planner, focus_shield),
            // which java.net.URI does not expose through its DNS-only host field.
            val validDestination = when (uri.scheme) {
                "safar" -> uri.rawAuthority?.matches(Regex("[A-Za-z0-9_-]+")) == true
                "https" -> !uri.host.isNullOrBlank() && uri.rawUserInfo == null
                else -> false
            }
            if (!validDestination) return null

            val explicit = data["ctaLabel"]?.trim()?.takeIf { it.isNotEmpty() }?.let {
                // Keep older Ekagra payloads concise too.
                if (it == "Start Ekagra Session") "Start Ekagra" else it
            }
            if (explicit != null) {
                if (explicit.length > 16 || explicit.contains('\n') || explicit.contains('\r')) return null
                return NotificationCta(explicit, link)
            }
            // Legacy/custom composers already send a destination. No message-text
            // matching, scheduled campaigns, or changes to other push types.
            val custom = data["type"] in setOf("announcements", "announcement", "app_update", "maintenance", "custom")
            return if (custom && uri.scheme == "safar" && uri.host == "ekagra" && uri.path.orEmpty().trim('/').isEmpty()) {
                NotificationCta("Start Ekagra", link)
            } else null
        }
    }
}
