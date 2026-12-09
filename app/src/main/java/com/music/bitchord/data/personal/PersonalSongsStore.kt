package com.music.bitchord.data.personal

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Songs the listener uploaded themselves.
 *
 * The audio (and the cover, when one was picked) is copied into the app's own
 * files, so the song keeps working after the picker closes and no storage
 * permission is ever needed. Each upload becomes an ordinary [Song] with a
 * file-backed [Song.localUri]: it appears in normal search, joins normal
 * playlists and plays like any other track — but exists only on this device,
 * for this listener.
 *
 * The artist is the listener's choice per upload: linked to the real artist
 * page when one was matched, or to a local artist page holding every upload
 * under that name, so several uploads can share one local artist and be
 * shuffled together.
 */
object PersonalSongsStore {

    /** One credited artist on an upload, linked to a page where one matched. */
    data class Credit(val name: String, val browseId: String? = null)

    private const val PREF_NAME = "bitchord_personal_songs"
    private const val KEY_SONGS = "personal_songs_json"
    private const val KEY_ATTACHMENTS = "personal_attachments_json"
    private const val KEY_BUNDLED_SEEDED = "bundled_motherama_seeded"
    private const val DIR_NAME = "personal_songs"
    private const val BUNDLED_ID = "musik-motherama"
    private const val BUNDLED_DIR = "bundled/motherama"

    /** Folder word for local artist pages over these uploads. */
    const val FOLDER_ID = "local:personal"

    private lateinit var prefs: SharedPreferences
    private lateinit var dir: File

    private data class Record(
        val id: String,
        val title: String,
        val artist: String,
        val artistId: String?,
        val credits: List<Credit> = emptyList(),
        val albumName: String?,
        val albumId: String? = null,
        val explicit: Boolean = false,
        /** The quality the listener picked at upload, badge and all. */
        val quality: String? = null,
        /** Transcribe this song on-device when it has no lyrics yet. */
        val autoTranscribe: Boolean = false,
        /** A transcription attempt already came up empty; don't loop on it. */
        val transcribeTried: Boolean = false,
        val lyricsText: String? = null,
        val coverIsVideo: Boolean = false,
        val posterFile: String? = null,
        val stillFile: String? = null,
        val audioFile: String,
        val coverFile: String?,
        val durationMs: Long,
        val addedAtEpochMs: Long,
    )

    private val _records = MutableStateFlow<List<Record>>(emptyList())

    /**
     * Uploads filed under a playlist that lives on YouTube, by that
     * playlist's browse id: an upload has no video id YouTube could hold, so
     * "added to this playlist" is kept here and merged into the page when it
     * opens — it behaves like any other added song, on this device.
     */
    private val _attachments = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val attachments = _attachments

    /** Every upload as a song, newest first. */
    val songs = MutableStateFlow<List<Song>>(emptyList())

    fun init(context: Context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        load()
        loadAttachments()
        refreshSongs()
    }

    private fun loadAttachments() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val raw = prefs.getString(KEY_ATTACHMENTS, null) ?: return
            val obj = JSONObject(raw)
            val parsed = mutableMapOf<String, List<String>>()
            for (browseId in obj.keys()) {
                val arr = obj.getJSONArray(browseId)
                val ids = (0 until arr.length()).map { arr.optString(it) }
                    .filter { it.isNotBlank() }
                if (ids.isNotEmpty()) parsed[browseId] = ids
            }
            _attachments.value = parsed
        }
    }

    private fun persistAttachments() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val root = JSONObject()
            for ((browseId, ids) in _attachments.value) {
                root.put(browseId, JSONArray(ids))
            }
            prefs.edit().putString(KEY_ATTACHMENTS, root.toString()).apply()
        }
    }

    /** Files [song] under the playlist [browseId]; true when newly added. */
    fun attach(browseId: String, song: Song): Boolean {
        if (!isPersonal(song)) return false
        val current = _attachments.value[browseId].orEmpty()
        if (song.videoId in current) return false
        _attachments.value = _attachments.value + (browseId to current + song.videoId)
        persistAttachments()
        return true
    }

    fun detach(browseId: String, song: Song) {
        val current = _attachments.value[browseId] ?: return
        val updated = current.filterNot { it == song.videoId }
        _attachments.value = if (updated.isEmpty()) {
            _attachments.value - browseId
        } else {
            _attachments.value + (browseId to updated)
        }
        persistAttachments()
    }

    fun isAttached(browseId: String, videoId: String): Boolean =
        videoId in _attachments.value[browseId].orEmpty()

    /** Uploads filed under [browseId], in the order they were added. */
    fun attachedSongs(browseId: String): List<Song> {
        val byId = songs.value.associateBy { it.videoId }
        return _attachments.value[browseId].orEmpty().mapNotNull { byId[it] }
    }

    private fun load() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val raw = prefs.getString(KEY_SONGS, null) ?: return
            val arr = JSONArray(raw)
            val parsed = mutableListOf<Record>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                parsed.add(
                    Record(
                        id = obj.getString("id"),
                        title = obj.optString("title", ""),
                        artist = obj.optString("artist", ""),
                        artistId = obj.optString("artistId", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        credits = run {
                            val arr = obj.optJSONArray("credits")
                            if (arr == null) {
                                emptyList()
                            } else {
                                (0 until arr.length()).mapNotNull { i ->
                                    val credit = arr.optJSONObject(i) ?: return@mapNotNull null
                                    val name = credit.optString("n").trim()
                                    if (name.isEmpty()) {
                                        null
                                    } else {
                                        Credit(
                                            name = name,
                                            browseId = credit.optString("id", null)
                                                .takeIf { !it.isNullOrBlank() && it != "null" },
                                        )
                                    }
                                }
                            }
                        },
                        albumName = obj.optString("albumName", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        albumId = obj.optString("albumId", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        explicit = obj.optBoolean("explicit", false),
                        quality = obj.optString("quality", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        autoTranscribe = obj.optBoolean("autoTranscribe", false),
                        transcribeTried = obj.optBoolean("transcribeTried", false),
                        lyricsText = obj.optString("lyricsText", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        coverIsVideo = obj.optBoolean("coverIsVideo", false),
                        posterFile = obj.optString("posterFile", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        stillFile = obj.optString("stillFile", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        audioFile = obj.getString("audioFile"),
                        coverFile = obj.optString("coverFile", null)
                            .takeIf { !it.isNullOrBlank() && it != "null" },
                        durationMs = obj.optLong("durationMs", 0L),
                        addedAtEpochMs = obj.optLong("addedAt", 0L),
                    ),
                )
            }
            _records.value = parsed.sortedByDescending { it.addedAtEpochMs }
        }
    }

    private fun persist() {
        if (!this::prefs.isInitialized) return
        runCatching {
            val arr = JSONArray()
            for (record in _records.value) {
                arr.put(
                    JSONObject()
                        .put("id", record.id)
                        .put("title", record.title)
                        .put("artist", record.artist)
                        .put("artistId", record.artistId)
                        .put(
                            "credits",
                            JSONArray().apply {
                                record.credits.forEach { credit ->
                                    put(JSONObject().put("n", credit.name).put("id", credit.browseId))
                                }
                            },
                        )
                        .put("albumName", record.albumName)
                        .put("albumId", record.albumId)
                        .put("explicit", record.explicit)
                        .put("quality", record.quality)
                        .put("autoTranscribe", record.autoTranscribe)
                        .put("transcribeTried", record.transcribeTried)
                        .put("lyricsText", record.lyricsText)
                        .put("coverIsVideo", record.coverIsVideo)
                        .put("posterFile", record.posterFile)
                        .put("stillFile", record.stillFile)
                        .put("audioFile", record.audioFile)
                        .put("coverFile", record.coverFile)
                        .put("durationMs", record.durationMs)
                        .put("addedAt", record.addedAtEpochMs),
                )
            }
            prefs.edit().putString(KEY_SONGS, arr.toString()).apply()
        }
    }

    private fun recordToSong(record: Record): Song {
        val audio = File(dir, record.audioFile)
        // A video cover's still is its poster frame; a GIF animates as it is.
        val cover = coverFileFor(record)?.takeIf { it.exists() }
        val credits = record.credits.ifEmpty {
            listOf(Credit(record.artist, record.artistId))
        }
        return Song(
            videoId = "personal:${record.id}",
            title = record.title,
            artist = credits.joinToString(", ") { it.name },
            thumbnailUrl = cover?.let { Uri.fromFile(it).toString() },
            durationText = record.durationMs.takeIf { it > 0 }?.let { formatDuration(it) },
            artistId = credits.firstOrNull()?.browseId ?: record.artistId,
            artists = credits.map { com.music.bitchord.data.model.ArtistRef(it.name, it.browseId) },
            // Uploads from before album linking still open their (local)
            // album by name, like any song with an album on it.
            albumId = record.albumId
                ?: record.albumName?.let { localAlbumPageId(it) },
            albumName = record.albumName,
            isExplicit = if (record.explicit) true else null,
            sourceQuality = record.quality,
            sourceHiRes = record.quality == "HIRES",
            localUri = Uri.fromFile(audio).toString(),
            localPath = audio.absolutePath,
            localDateAddedSeconds = record.addedAtEpochMs / 1000,
        )
    }

    private fun refreshSongs() {
        songs.value = _records.value.map(::recordToSong)
    }

    /** The local artist page id for uploads under [artistName]. */
    fun localArtistPageId(artistName: String): String =
        LocalGroups.artistPageId(FOLDER_ID, artistName)

    /** The local album page id for uploads under [albumName]. */
    fun localAlbumPageId(albumName: String): String =
        LocalGroups.albumPageId(FOLDER_ID, albumName)

    fun isPersonal(song: Song): Boolean = song.videoId.startsWith("personal:")

    fun songById(videoId: String): Song? =
        songs.value.firstOrNull { it.videoId == videoId }

    /**
     * Uploads that belong on [artistBrowseId]'s page: linked to it by id, or
     * carrying its name when no link was matched — so an upload shows on the
     * artist's profile either way.
     */
    fun forArtist(artistBrowseId: String, artistName: String?): List<Song> =
        songs.value.filter { song ->
            song.artistId == artistBrowseId ||
                (artistName != null && song.artist.equals(artistName, ignoreCase = true))
        }

    /** Uploads that belong on [albumBrowseId]'s page, by link or by album name. */
    fun forAlbum(albumBrowseId: String, albumName: String?): List<Song> =
        songs.value.filter { song ->
            song.albumId == albumBrowseId ||
                (song.albumId == null && albumName != null &&
                    song.albumName.equals(albumName, ignoreCase = true))
        }

    private fun coverFileFor(record: Record): File? = when {
        // The still the listener picked is what lists and pickers draw; the
        // animated cover itself only plays in the player.
        record.stillFile != null -> File(dir, record.stillFile)
        record.coverIsVideo -> record.posterFile?.let { File(dir, it) }
            ?: record.coverFile?.let { File(dir, it) }
        else -> record.coverFile?.let { File(dir, it) }
    }

    /** The lyrics the listener attached at upload, raw (LRC or plain), if any. */
    fun lyricsTextFor(videoId: String): String? =
        _records.value.firstOrNull { "personal:${it.id}" == videoId }?.lyricsText

    fun wantsTranscription(videoId: String): Boolean =
        _records.value.firstOrNull { "personal:${it.id}" == videoId }
            ?.let { it.autoTranscribe && !it.transcribeTried } == true

    fun transcribeTriedFor(videoId: String): Boolean =
        _records.value.firstOrNull { "personal:${it.id}" == videoId }
            ?.transcribeTried == true

    fun audioUriFor(videoId: String): android.net.Uri? =
        songs.value.firstOrNull { it.videoId == videoId }?.localUri
            ?.let { android.net.Uri.parse(it) }

    /** Stores transcribed (or newly chosen) lyrics for an upload. */
    fun setLyrics(videoId: String, lyricsText: String?) {
        _records.value = _records.value.map { record ->
            if ("personal:${record.id}" == videoId) {
                record.copy(
                    lyricsText = lyricsText?.trim()?.takeIf { it.isNotBlank() },
                    transcribeTried = true,
                )
            } else {
                record
            }
        }
        persist()
        refreshSongs()
    }

    /** Forgets failed attempts, so switching the toggle on retries them. */
    fun clearTranscribeTried() {
        if (_records.value.none { it.transcribeTried }) return
        _records.value = _records.value.map { it.copy(transcribeTried = false) }
        persist()
    }

    fun markTranscribeTried(videoId: String) {
        _records.value = _records.value.map { record ->
            if ("personal:${record.id}" == videoId) {
                record.copy(transcribeTried = true)
            } else {
                record
            }
        }
        persist()
    }

    /** The uploaded animated cover as a playable file, when the cover is a video. */
    fun animatedCoverFile(song: Song): File? {
        if (!isPersonal(song)) return null
        val record = _records.value.firstOrNull { "personal:${it.id}" == song.videoId }
            ?: return null
        if (!record.coverIsVideo) return null
        return record.coverFile?.let { File(dir, it) }?.takeIf { it.exists() }
    }

    /** Uploads matching [query] by title, artist or album, for normal search. */
    fun search(query: String, limit: Int = 8): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        return songs.value.filter { song ->
            song.title.contains(q, ignoreCase = true) ||
                song.artist.contains(q, ignoreCase = true) ||
                song.albumName?.contains(q, ignoreCase = true) == true
        }.take(limit)
    }

    /**
     * Copies [audioUri] (and [coverUri], when picked) into the app's files and
     * adds the upload. [artistId] is the page the artist name opens: the real
     * artist's id when linked, or [localArtistPageId] for a local artist.
     */
    suspend fun import(
        context: Context,
        audioUri: Uri,
        coverUri: Uri?,
        title: String,
        artist: String,
        artistId: String?,
        albumName: String?,
        albumId: String? = null,
        explicit: Boolean = false,
        quality: String? = null,
        autoTranscribe: Boolean = false,
        lyricsText: String? = null,
        stillUri: Uri? = null,
        credits: List<Credit> = emptyList(),
    ): Song = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val audioExt = extensionOf(context, audioUri, "audio")
        val audioFile = File(dir, "$id.$audioExt")
        context.contentResolver.openInputStream(audioUri)?.use { input ->
            audioFile.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Could not read the chosen audio file")

        val coverMime = coverUri?.let { context.contentResolver.getType(it).orEmpty() }.orEmpty()
        val coverIsVideo = coverMime.startsWith("video/")
        val coverFile = coverUri?.let { uri ->
            val ext = extensionOf(context, uri, "jpg")
            val file = File(dir, "$id-cover.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            file
        }
        // A video cover lists and previews from a still frame of it; the clip
        // itself plays in the player like any other animated cover.
        val posterFile = if (coverIsVideo && coverFile != null) {
            extractPoster(coverFile, File(dir, "$id-poster.jpg"))
        } else {
            null
        }
        val stillFile = stillUri?.let { uri ->
            val ext = extensionOf(context, uri, "jpg")
            val file = File(dir, "$id-still.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            file
        }

        val durationMs = probeDuration(audioFile)
        val record = Record(
            id = id,
            title = title.trim().ifBlank { audioFile.nameWithoutExtension },
            artist = artist.trim().ifBlank { "Unknown Artist" },
            artistId = artistId,
            credits = credits.ifEmpty {
                listOf(Credit(artist.trim().ifBlank { "Unknown Artist" }, artistId))
            },
            albumName = albumName?.trim()?.takeIf { it.isNotBlank() },
            albumId = albumId,
            explicit = explicit,
            quality = quality?.takeIf { it.isNotBlank() },
            autoTranscribe = autoTranscribe,
            lyricsText = lyricsText?.trim()?.takeIf { it.isNotBlank() },
            coverIsVideo = coverIsVideo,
            posterFile = posterFile?.name,
            stillFile = stillFile?.name,
            audioFile = audioFile.name,
            coverFile = coverFile?.name,
            durationMs = durationMs,
            addedAtEpochMs = System.currentTimeMillis(),
        )
        _records.value = listOf(record) + _records.value
        persist()
        refreshSongs()
        recordToSong(record)
    }

    /**
     * The song that ships with Musik: "Motherama", seeded once on first
     * launch exactly as if it had been uploaded — same record, same private
     * files, same everything — so it plays, likes, joins playlists and shows
     * on its artist and album pages like any other upload. The audio and
     * animated cover ride in the APK so it is there for every listener, with
     * or without a connection.
     *
     * Real artist and album pages are linked when YouTube can be reached;
     * otherwise the local pages stand in, exactly as an unlinked upload does.
     * The flag is only set on success, so a failed seed retries next launch.
     */
    suspend fun seedBundled(context: Context) = withContext(Dispatchers.IO) {
        if (!this@PersonalSongsStore::prefs.isInitialized) return@withContext
        if (prefs.getBoolean(KEY_BUNDLED_SEEDED, false)) return@withContext
        if (_records.value.any { it.id == BUNDLED_ID }) {
            prefs.edit().putBoolean(KEY_BUNDLED_SEEDED, true).apply()
            return@withContext
        }
        runCatching {
            val audioFile = File(dir, "$BUNDLED_ID.mp3")
            copyAsset(context, "$BUNDLED_DIR/audio.mp3", audioFile)
            val coverFile = File(dir, "$BUNDLED_ID-cover.mp4")
            copyAsset(context, "$BUNDLED_DIR/cover.mp4", coverFile)
            val poster = extractPoster(coverFile, File(dir, "$BUNDLED_ID-poster.jpg"))
            val lyrics = context.assets.open("$BUNDLED_DIR/lyrics.txt")
                .bufferedReader().use { it.readText() }
                .trim()
                .takeIf { it.isNotEmpty() }

            val names = listOf("Kanye West", "SZA")
            val credits = names.map { name ->
                Credit(name, bundledArtistId(name) ?: localArtistPageId(name))
            }
            val albumName = "Graduation"
            val record = Record(
                id = BUNDLED_ID,
                title = "Motherama",
                artist = names.joinToString(", "),
                artistId = credits.first().browseId,
                credits = credits,
                albumName = albumName,
                albumId = bundledAlbumId(albumName, names.first())
                    ?: localAlbumPageId(albumName),
                explicit = true,
                quality = "DOLBY_ATMOS",
                lyricsText = lyrics,
                coverIsVideo = true,
                posterFile = poster?.name,
                audioFile = audioFile.name,
                coverFile = coverFile.name,
                durationMs = probeDuration(audioFile),
                addedAtEpochMs = System.currentTimeMillis(),
            )
            _records.value = listOf(record) + _records.value
            persist()
            refreshSongs()
        }.onSuccess {
            prefs.edit().putBoolean(KEY_BUNDLED_SEEDED, true).apply()
        }
    }

    /** The real artist page for [name] when YouTube answers, else null. */
    private suspend fun bundledArtistId(name: String): String? = runCatching {
        kotlinx.coroutines.withTimeoutOrNull(4_000) {
            com.music.bitchord.data.YtMusicRepository.search(
                name,
                com.music.bitchord.data.model.SearchFilter.ARTISTS,
            ).getOrNull()
        }
    }.getOrNull()
        ?.filterIsInstance<com.music.bitchord.data.model.SearchResult.Browse>()
        ?.firstOrNull { it.item.title.equals(name, ignoreCase = true) }
        ?.item?.browseId

    /** The real album page for [name] by [artist] when YouTube answers, else null. */
    private suspend fun bundledAlbumId(name: String, artist: String): String? = runCatching {
        kotlinx.coroutines.withTimeoutOrNull(4_000) {
            com.music.bitchord.data.YtMusicRepository.search(
                "$name $artist",
                com.music.bitchord.data.model.SearchFilter.ALBUMS,
            ).getOrNull()
        }
    }.getOrNull()
        ?.filterIsInstance<com.music.bitchord.data.model.SearchResult.Browse>()
        ?.firstOrNull { it.item.title.equals(name, ignoreCase = true) }
        ?.item?.browseId

    private fun copyAsset(context: Context, name: String, target: File) {
        context.assets.open(name).use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        }
    }

    fun delete(song: Song) {
        val id = song.videoId.removePrefix("personal:")
        val record = _records.value.firstOrNull { it.id == id } ?: return
        runCatching { File(dir, record.audioFile).delete() }
        record.coverFile?.let { runCatching { File(dir, it).delete() } }
        record.posterFile?.let { runCatching { File(dir, it).delete() } }
        record.stillFile?.let { runCatching { File(dir, it).delete() } }
        _records.value = _records.value.filterNot { it.id == id }
        _attachments.value = _attachments.value.mapValues { (_, ids) ->
            ids.filterNot { it == song.videoId }
        }.filterValues { it.isNotEmpty() }
        persistAttachments()
        persist()
        refreshSongs()
    }

    private fun extensionOf(context: Context, uri: Uri, fallback: String): String {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val fromMime = when {
            mime.startsWith("video/webm") -> "webm"
            mime.startsWith("video/quicktime") -> "mov"
            mime.startsWith("video/") -> "mp4"
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("ogg") || mime.contains("opus") -> "ogg"
            mime.contains("wav") -> "wav"
            mime.contains("flac") || mime.contains("x-flac") -> "flac"
            mime.contains("aac") || mime.contains("mp4") -> "m4a"
            mime.contains("png") -> "png"
            mime.contains("webp") -> "webp"
            mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
            else -> null
        }
        if (fromMime != null) return fromMime
        val segment = uri.lastPathSegment.orEmpty().substringAfterLast('.', "")
        return segment.takeIf { it.isNotBlank() && it.length <= 5 }?.lowercase() ?: fallback
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = ms / 1000
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return if (minutes >= 60) {
            "%d:%02d:%02d".format(minutes / 60, minutes % 60, seconds)
        } else {
            "%d:%02d".format(minutes, seconds)
        }
    }

    private fun extractPoster(video: File, poster: File): File? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(video.absolutePath)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@runCatching null
            poster.outputStream().use { out ->
                @Suppress("DEPRECATION")
                frame.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
            }
            poster.takeIf { it.exists() && it.length() > 0 }
        } finally {
            retriever.release()
        }
    }.getOrNull()

    private fun probeDuration(file: File): Long = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } finally {
            retriever.release()
        }
    }.getOrDefault(0L)
}
