package com.music.bitchord.data

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.data.model.BookmarkReachAction
import com.music.bitchord.data.model.SongBookmark
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-track playback bookmarks, kept on this device only.
 *
 * A bookmark is a place in a song the listener marked: the player can resume
 * from the latest one when the song is opened again, draws a tick for each
 * one on the scrubber, and — for the action picked in its manage sheet —
 * stops, loops or jumps on when playback reaches one.
 */
object BookmarksStore {
    private const val PREF_NAME = "bitchord_bookmarks"
    private const val KEY_BOOKMARKS = "bookmarks_json"
    private const val KEY_ACTIONS = "bookmark_actions_json"

    /** Two taps within this of an existing bookmark are the same mark. */
    private const val DEDUPE_WINDOW_MS = 1_500L

    private lateinit var prefs: SharedPreferences

    private val _bookmarks = MutableStateFlow<Map<String, List<SongBookmark>>>(emptyMap())
    val bookmarks = _bookmarks.asStateFlow()

    private val _actions = MutableStateFlow<Map<String, BookmarkReachAction>>(emptyMap())
    val actions = _actions.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        load()
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val raw = prefs.getString(KEY_BOOKMARKS, null)
            if (raw != null) {
                val bySong = JSONObject(raw)
                val parsed = mutableMapOf<String, List<SongBookmark>>()
                for (videoId in bySong.keys()) {
                    val arr = bySong.getJSONArray(videoId)
                    val marks = mutableListOf<SongBookmark>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        marks.add(
                            SongBookmark(
                                positionMs = obj.optLong("p", -1L),
                                createdAtEpochMs = obj.optLong("c", 0L),
                            ),
                        )
                    }
                    val kept = marks.filter { it.positionMs >= 0 }.sortedBy { it.positionMs }
                    if (kept.isNotEmpty()) parsed[videoId] = kept
                }
                _bookmarks.value = parsed
            }
            val rawActions = prefs.getString(KEY_ACTIONS, null)
            if (rawActions != null) {
                val obj = JSONObject(rawActions)
                val parsed = mutableMapOf<String, BookmarkReachAction>()
                for (videoId in obj.keys()) {
                    runCatching {
                        parsed[videoId] = BookmarkReachAction.valueOf(obj.getString(videoId))
                    }
                }
                _actions.value = parsed
            }
        }
    }

    fun bookmarksFor(videoId: String): List<SongBookmark> =
        _bookmarks.value[videoId].orEmpty()

    fun actionFor(videoId: String): BookmarkReachAction =
        _actions.value[videoId] ?: BookmarkReachAction.CONTINUE

    fun add(videoId: String, positionMs: Long) {
        if (videoId.isBlank() || positionMs < 0) return
        val current = bookmarksFor(videoId)
        if (current.any { kotlin.math.abs(it.positionMs - positionMs) <= DEDUPE_WINDOW_MS }) return
        val updated = current + SongBookmark(positionMs, System.currentTimeMillis())
        _bookmarks.value = _bookmarks.value + (videoId to updated.sortedBy { it.positionMs })
        persistBookmarks()
    }

    fun remove(videoId: String, positionMs: Long) {
        val current = bookmarksFor(videoId) ?: return
        val updated = current.filterNot { it.positionMs == positionMs }
        _bookmarks.value = if (updated.isEmpty()) {
            _bookmarks.value - videoId
        } else {
            _bookmarks.value + (videoId to updated)
        }
        persistBookmarks()
    }

    fun setAction(videoId: String, action: BookmarkReachAction) {
        if (videoId.isBlank()) return
        _actions.value = _actions.value + (videoId to action)
        persistActions()
    }

    private fun persistBookmarks() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val root = JSONObject()
            for ((videoId, marks) in _bookmarks.value) {
                val arr = JSONArray()
                for (mark in marks) {
                    arr.put(
                        JSONObject()
                            .put("p", mark.positionMs)
                            .put("c", mark.createdAtEpochMs),
                    )
                }
                root.put(videoId, arr)
            }
            prefs.edit().putString(KEY_BOOKMARKS, root.toString()).apply()
        }
    }

    private fun persistActions() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val root = JSONObject()
            for ((videoId, action) in _actions.value) root.put(videoId, action.name)
            prefs.edit().putString(KEY_ACTIONS, root.toString()).apply()
        }
    }
}
