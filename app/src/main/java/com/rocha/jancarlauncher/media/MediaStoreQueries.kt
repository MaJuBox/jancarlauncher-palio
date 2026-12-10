package com.rocha.jancarlauncher.media

import android.content.ContentResolver
import android.content.ContentUris
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.MediaStore

/** Um vídeo do aparelho. */
data class VideoItem(val uri: Uri, val title: String, val durationMs: Long)

/** Uma foto do aparelho. */
data class PhotoItem(val uri: Uri, val dateAdded: Long)

/** Áudios do aparelho marcados como música, os mais recentes primeiro. Erro = lista vazia, nunca crash. */
fun queryAudioTracks(cr: ContentResolver): List<Track> = runCatching {
    val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sort = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    buildList {
        cr.query(uri, projection, selection, null, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Sem título"
                val artist = c.getString(artistCol)?.takeIf { it.isNotBlank() } ?: "Artista desconhecido"
                add(Track(ContentUris.withAppendedId(uri, id), title, artist))
            }
        }
    }
}.getOrDefault(emptyList())

/** Vídeos do aparelho, os mais recentes primeiro. Erro = lista vazia, nunca crash. */
fun queryVideos(cr: ContentResolver): List<VideoItem> = runCatching {
    val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.TITLE,
        MediaStore.Video.Media.DURATION,
    )
    val sort = "${MediaStore.Video.Media.DATE_ADDED} DESC"
    buildList {
        cr.query(uri, projection, null, null, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
            val durationCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Sem título"
                add(VideoItem(ContentUris.withAppendedId(uri, id), title, c.getLong(durationCol)))
            }
        }
    }
}.getOrDefault(emptyList())

/** Fotos do aparelho, as mais recentes primeiro. Erro = lista vazia, nunca crash. */
fun queryPhotos(cr: ContentResolver): List<PhotoItem> = runCatching {
    val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_ADDED,
    )
    val sort = "${MediaStore.Images.Media.DATE_ADDED} DESC"
    buildList {
        cr.query(uri, projection, null, null, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (c.moveToNext()) {
                add(PhotoItem(ContentUris.withAppendedId(uri, c.getLong(idCol)), c.getLong(dateCol)))
            }
        }
    }
}.getOrDefault(emptyList())

/** Imagem decodificada com amostragem para caber em [maxDim] px no maior lado. Null = não consegui ler. */
fun loadBitmap(cr: ContentResolver, uri: Uri, maxDim: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    val biggest = maxOf(bounds.outWidth, bounds.outHeight)
    while (biggest / sample > maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()
