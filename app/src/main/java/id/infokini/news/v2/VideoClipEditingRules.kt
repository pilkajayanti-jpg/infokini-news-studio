package id.infokini.news.v2

/**
 * Pure validation rules for the video timeline.
 *
 * Times are entered in whole seconds; durationMs is the source media duration.
 */
internal fun isValidVideoClipRange(
    startSeconds: Long,
    endSeconds: Long,
    durationMs: Long
): Boolean {
    if (startSeconds < 0L || endSeconds < 0L) return false
    if (endSeconds > 0L && endSeconds <= startSeconds) return false
    if (durationMs > 0L) {
        // Compare in seconds without multiplying user input and risking Long overflow.
        val durationWholeSeconds = durationMs / 1000L
        if (startSeconds > durationWholeSeconds) return false
        if (startSeconds == durationWholeSeconds && durationMs % 1000L == 0L) return false
        if (endSeconds > 0L && endSeconds > durationWholeSeconds) return false
    }
    return true
}

/** A split point must leave a non-empty first and second segment. */
internal fun isValidVideoSplit(
    startSeconds: Long,
    endSeconds: Long,
    splitSeconds: Long
): Boolean {
    return startSeconds >= 0L &&
        endSeconds > startSeconds &&
        splitSeconds > startSeconds &&
        splitSeconds < endSeconds
}
