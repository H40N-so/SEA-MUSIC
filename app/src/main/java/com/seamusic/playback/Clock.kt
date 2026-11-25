package com.seamusic.playback

/** Clock abstraction to allow deterministic fake clocks in unit tests. */
interface Clock {
    fun currentTimeMillis(): Long
    fun elapsedRealtime(): Long
}

class SystemClock : Clock {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun elapsedRealtime(): Long = android.os.SystemClock.elapsedRealtime()
}

/** Store for tracking open session IDs across process death. */
interface ActiveSessionStore {
    fun getActiveSessionId(): Long?
    fun setActiveSessionId(id: Long)
    fun clear()
}
