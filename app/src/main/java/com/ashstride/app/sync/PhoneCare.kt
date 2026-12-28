package com.ashstride.app.sync

/** What to set on this make of phone so that it does not stop Astride in the background. */
class PhoneCare(val intro: String, val steps: List<String>) {
    companion object {
        private const val HEALTH = "In Health Connect, open App permissions, then Astride, and allow Access data in the background."
        private const val LATE = " If your steps only appear when you open Astride, or alerts arrive late, work through these (wording differs between versions):"

        /** Advice for the maker as the phone gives it (Build.MANUFACTURER) and the name on the phone (Build.BRAND). */
        fun forPhone(manufacturer: String, brand: String): PhoneCare {
            val who = (manufacturer + " " + brand).lowercase()
            fun any(vararg names: String) = names.any { it in who }
            return when {
                any("oneplus", "oppo", "realme") -> PhoneCare(
                    "OxygenOS and ColorOS stop background apps aggressively, and a system update can switch your settings back.$LATE",
                    listOf(
                        "Tap Open app info below, then Battery usage, and choose Allow background activity (Unrestricted).",
                        "In the same app info page, turn on Auto-launch if you see it.",
                        "Open the recent-apps screen and lock Astride (pull its card down, or tap the lock icon) so clearing recents does not kill it.",
                        HEALTH,
                    ),
                )
                any("nothing", "cmf") -> PhoneCare(
                    "Nothing OS may put apps you have not opened for a while to sleep.$LATE",
                    listOf("Tap Open app info below, then App battery usage, turn on Allow background usage and choose Unrestricted.", HEALTH),
                )
                any("samsung") -> PhoneCare(
                    "One UI puts apps to sleep that you have not opened for a while.$LATE",
                    listOf(
                        "Tap Open app info below, then Battery, and choose Unrestricted.",
                        "In the phone's Settings, open Battery, then Background usage limits, and add Astride to Never sleeping apps.",
                        HEALTH,
                    ),
                )
                any("xiaomi", "redmi", "poco") -> PhoneCare(
                    "HyperOS and MIUI stop background apps aggressively.$LATE",
                    listOf(
                        "Tap Open app info below, then Battery saver, and choose No restrictions.",
                        "In the same app info page, turn on Autostart (Background autostart).",
                        "Open the recent-apps screen, press and hold Astride and tap the lock, so clearing recents does not kill it.",
                        HEALTH,
                    ),
                )
                else -> PhoneCare(
                    "Android may put apps you have not opened for a while to sleep.$LATE",
                    listOf("Tap Open app info below, then Battery (App battery usage), and choose Unrestricted.", HEALTH),
                )
            }
        }
    }
}
