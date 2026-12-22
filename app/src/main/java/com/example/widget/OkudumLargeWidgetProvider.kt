package com.example.widget

/**
 * Dedicated 4x2 Okudum Widget entry in the Android widget picker.
 * Shares the exact same rendering, shockwave animation, and reading-guide shortcut engine as [OkudumWidgetProvider],
 * defaulting directly to the 2x4 layout with the bottom Cevşen/Kur'an reading bar.
 */
class OkudumLargeWidgetProvider : OkudumWidgetProvider() {
    override val defaultLarge: Boolean = true
}
