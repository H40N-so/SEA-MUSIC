package com.seamusic.playback

import android.content.Context

class SharedPreferencesSessionStore(context: Context) : ActiveSessionStore {
    private val prefs = context.getSharedPreferences("listening_tracker", Context.MODE_PRIVATE)

    override fun getActiveSessionId(): Long? {
        val id = prefs.getLong("active_session_id", -1L)
        return if (id > 0L) id else null
    }

    override fun setActiveSessionId(id: Long) {
        prefs.edit().putLong("active_session_id", id).apply()
    }

    override fun clear() {
        prefs.edit().remove("active_session_id").apply()
    }
}
