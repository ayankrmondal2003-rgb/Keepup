package com.ayan.keepup.domain.model

/**
 * How Stoic looks (Settings → Appearance; light Momentum, step L1). Dark is Stoic's own look and the
 * default; [PHONE] follows the phone's dark mode. The camera screens are always dark.
 */
enum class Appearance(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    PHONE("Same as phone"),
    ;

    /** Whether pages are drawn light, given the phone's own mode. */
    fun isLight(phoneIsDark: Boolean): Boolean = when (this) {
        DARK -> false
        LIGHT -> true
        PHONE -> !phoneIsDark
    }

    companion object {
        val DEFAULT = DARK
    }
}
