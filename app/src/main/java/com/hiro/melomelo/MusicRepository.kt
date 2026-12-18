package com.hiro.melomelo

import android.content.ContentResolver
import android.net.Uri
import android.provider.MediaStore

class MusicRepository(private val contentResolver: ContentResolver) {
    fun getTracks(): List<Track> {
        val tracks = mutableListOf<Track>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                val albumId = cursor.getLong(albumIdColumn)
                tracks += Track(
                    id = id,
                    title = cursor.getString(titleColumn) ?: "Unknown title",
                    artist = cursor.getString(artistColumn)
                        ?.takeUnless { it == MediaStore.UNKNOWN_STRING }
                        ?: "Unknown artist",
                    album = cursor.getString(albumColumn)
                        ?.takeUnless { it == MediaStore.UNKNOWN_STRING }
                        ?: "Unknown album",
                    durationMs = cursor.getLong(durationColumn),
                    uri = android.content.ContentUris.withAppendedId(collection, id),
                    artworkUri = albumId.takeIf { it > 0L }?.let {
                        Uri.parse("content://media/external/audio/albumart/$it")
                    },
                    filePath = cursor.getString(dataColumn),
                )
            }
        }

        return tracks
    }
}
