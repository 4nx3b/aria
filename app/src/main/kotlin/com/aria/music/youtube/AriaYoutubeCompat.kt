package com.aria.music.youtube

import timber.log.Timber

/** Bridge used by Mochy's copied InnerTubeXStreams & YTPlayerUtils. */
object DataSaver {
    @Volatile
    var enabled: Boolean = false

    fun isActive(metered: Boolean): Boolean = enabled && metered
}

/** Exception reporter used by Mochy's copied YTPlayerUtils & YouTubePlayReporter. */
fun reportException(throwable: Throwable) {
    Timber.tag("AriaPlayback").e(throwable, throwable.message ?: "Playback error")
    PlaybackLogManager.log(
        PlaybackLogLevel.ERROR,
        throwable.javaClass.simpleName,
        throwable.message,
    )
}
