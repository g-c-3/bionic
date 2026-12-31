package io.github.gc3.myourai.security

/** When leaving the app locks it. A null wait means only the screen turning off does. */
enum class LockAfter(private val awayMillis: Long?) {
    AT_ONCE(0),
    ONE_MINUTE(60_000),
    FIVE_MINUTES(300_000),
    FIFTEEN_MINUTES(900_000),
    SCREEN_OFF(null),
    ;

    fun locks(away: Long) = awayMillis != null && away >= awayMillis

    companion object {
        /** Anything unknown is the strictest. */
        fun from(name: String?) = entries.firstOrNull { it.name == name } ?: AT_ONCE
    }
}
