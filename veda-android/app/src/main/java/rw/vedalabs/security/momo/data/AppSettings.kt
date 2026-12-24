package rw.vedalabs.security.momo.data

/** LIGHT is the default: a protection app for everyone should feel open and friendly, not like a hacker tool. */
enum class ThemeMode { LIGHT, DARK, SYSTEM }

/**
 * What the user has chosen to be watched. Everything defaults to ON: a protection app should be
 * protective until told otherwise.
 */
data class AppSettings(
    val protectionOn: Boolean = true,
    val watchSms: Boolean = true,
    val watchWhatsapp: Boolean = true,
    val watchTelegram: Boolean = true,
    val watchDialer: Boolean = true,
    val watchOverlay: Boolean = true,
    /** 20-100: how loud the spoken warning is, as a share of the phone's maximum alarm volume. */
    val warningVolume: Int = 100,
    val themeMode: ThemeMode = ThemeMode.LIGHT,
)
