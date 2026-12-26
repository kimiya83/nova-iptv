package com.novaiptv.app.data.remote

/** رفتار دکمه OK / Select ریموت */
enum class OkButtonAction {
    PLAY_PAUSE,
    OPEN_DETAILS,
    QUICK_MENU;

    companion object {
        fun fromName(raw: String?): OkButtonAction =
            entries.firstOrNull { it.name == raw } ?: PLAY_PAUSE
    }
}

/** رفتار دکمه Back ریموت */
enum class BackButtonAction {
    EXIT_SCREEN,
    RETURN_TO_CHANNELS,
    EXIT_APP_CONFIRM;

    companion object {
        fun fromName(raw: String?): BackButtonAction =
            entries.firstOrNull { it.name == raw } ?: EXIT_SCREEN
    }
}

/** رفتار دکمه‌های Channel Up / Channel Down */
enum class ChannelZapBehavior {
    INSTANT,
    PREVIEW,
    DISABLED;

    companion object {
        fun fromName(raw: String?): ChannelZapBehavior =
            entries.firstOrNull { it.name == raw } ?: INSTANT
    }
}

/** رفتار نگه‌داشتن طولانی دکمه OK */
enum class LongPressOkAction {
    TOGGLE_FAVORITE,
    LOCK_CHANNEL,
    SHOW_CHANNEL_INFO,
    QUICK_MENU;

    companion object {
        fun fromName(raw: String?): LongPressOkAction =
            entries.firstOrNull { it.name == raw } ?: TOGGLE_FAVORITE
    }
}

/** عملکردهای قابل اختصاص به دکمه‌های رنگی ریموت (قرمز، سبز، زرد، آبی) */
enum class ColorButtonAction {
    NONE,
    FAVORITES,
    SEARCH,
    CATEGORIES,
    SETTINGS,
    EPG,
    INFO,
    HISTORY,
    SPORTS;

    companion object {
        fun fromName(raw: String?): ColorButtonAction =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/** سرعت حرکت فوکوس در رابط تلویزیون */
enum class FocusSpeed(val animationDurationMs: Int) {
    SLOW(320),
    MEDIUM(180),
    FAST(90);

    companion object {
        fun fromName(raw: String?): FocusSpeed =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

/** حساسیت (مدت زمان) نگه‌داشتن طولانی دکمه OK */
enum class LongPressSensitivity(val durationMs: Long) {
    SHORT(600L),
    MEDIUM(1000L),
    LONG(1500L);

    companion object {
        fun fromName(raw: String?): LongPressSensitivity =
            entries.firstOrNull { it.name == raw } ?: SHORT

        fun fromDurationMs(ms: Long): LongPressSensitivity = when {
            ms >= 1300L -> LONG
            ms >= 850L -> MEDIUM
            else -> SHORT
        }
    }
}

/** چرخش بین گزینه‌های enum با پشتیبانی از delta منفی و مثبت */
fun <T : Enum<T>> cycleEnum(entries: List<T>, current: T, delta: Int): T {
    if (entries.isEmpty()) return current
    val index = entries.indexOf(current).coerceAtLeast(0)
    val next = ((index + delta) % entries.size + entries.size) % entries.size
    return entries[next]
}

/** مدل کامل تنظیمات بخش «کنترل تلویزیون / Remote & Control» */
data class RemoteControlSettings(
    // رفتار دکمه‌ها
    val okButtonAction: OkButtonAction = OkButtonAction.PLAY_PAUSE,
    val backButtonAction: BackButtonAction = BackButtonAction.EXIT_SCREEN,
    val channelZapBehavior: ChannelZapBehavior = ChannelZapBehavior.INSTANT,
    val longPressOkAction: LongPressOkAction = LongPressOkAction.TOGGLE_FAVORITE,
    val redButtonAction: ColorButtonAction = ColorButtonAction.FAVORITES,
    val greenButtonAction: ColorButtonAction = ColorButtonAction.SEARCH,
    val yellowButtonAction: ColorButtonAction = ColorButtonAction.CATEGORIES,
    val blueButtonAction: ColorButtonAction = ColorButtonAction.SETTINGS,
    // ناوبری
    val focusSpeed: FocusSpeed = FocusSpeed.MEDIUM,
    val loopChannelList: Boolean = true,
    val fastJumpOnHold: Boolean = true,
    val sideKeyBack: Boolean = true,
    val reverseZap: Boolean = false,
    // سایر تنظیمات
    val vibrateOnPress: Boolean = false,
    val clickSound: Boolean = true,
    val showButtonHints: Boolean = true,
    val longPressSensitivity: LongPressSensitivity = LongPressSensitivity.SHORT
) {
    companion object {
        val Default = RemoteControlSettings()
    }
}
