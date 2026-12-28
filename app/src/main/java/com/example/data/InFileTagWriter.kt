package com.example.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin Scoped Storage in-file audio metadata writer supporting:
 * - **MP3** (`ID3v2.3` frames: TIT2, TPE1, TALB, TPE2, TCON, TYER, TRCK, TCOM, COMM + APIC artwork)
 * - **FLAC** (`fLaC` `VORBIS_COMMENT` metadata block + `PICTURE` block)
 *
 * Uses `MediaStore.createWriteRequest` on Android 11+ / `RecoverableSecurityException` on Android 10
 * when MediaStore denies direct write access (zero broad storage permissions).
 */
object InFileTagWriter {

    data class TagWritePayload(
        val title: String,
        val artist: String,
        val album: String,
        val albumArtist: String = "",
        val genre: String = "",
        val year: String = "",
        val trackNumber: String = "",
        val composer: String = "",
        val comment: String = "",
        val artworkBytes: ByteArray? = null,
        val artworkMimeType: String = "image/jpeg"
    )

    sealed interface WriteOutcome {
        data class Success(val format: String) : WriteOutcome
        data class RequiresSystemConsent(val intentSender: IntentSender) : WriteOutcome
        data class UnsupportedOrFailed(val reason: String) : WriteOutcome
    }

    fun isSupportedUri(uriString: String?, formatLabel: String, isCueChapter: Boolean): Boolean {
        if (isCueChapter || uriString.isNullOrBlank()) return false
        val fmt = formatLabel.uppercase()
        return fmt == "MP3" || fmt == "FLAC" ||
            uriString.endsWith(".mp3", ignoreCase = true) ||
            uriString.endsWith(".flac", ignoreCase = true)
    }

    suspend fun writeTags(
        context: Context,
        uriString: String,
        formatHint: String,
        payload: TagWritePayload
    ): WriteOutcome = withContext(Dispatchers.IO) {
        val uri = try {
            uriString.toUri()
        } catch (_: Exception) {
            return@withContext WriteOutcome.UnsupportedOrFailed("Invalid file URI")
        }

        val resolvedPayload = payload.copy()

        if (uri.scheme == "file") {
            val file = uri.path?.let(::File)
                ?: return@withContext WriteOutcome.UnsupportedOrFailed("Missing file path")
            if (!file.exists() || !file.canWrite()) {
                return@withContext WriteOutcome.UnsupportedOrFailed("File not writable")
            }
            val bytes = try {
                file.readBytes()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                return@withContext WriteOutcome.UnsupportedOrFailed("Unable to read audio file")
            }
            val updated = rewriteBytes(bytes, formatHint, resolvedPayload)
                ?: return@withContext WriteOutcome.UnsupportedOrFailed("Unsupported audio container")
            return@withContext try {
                file.writeBytes(updated)
                WriteOutcome.Success(detectContainer(updated, formatHint))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                WriteOutcome.UnsupportedOrFailed(e.message ?: "Write error")
            }
        }

        // Open content URI with read-write mode; trigger MediaStore consent sheet if needed
        try {
            val originalBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext WriteOutcome.UnsupportedOrFailed("Cannot read audio stream")
            val detected = detectContainer(originalBytes, formatHint)
            if (detected !in listOf("MP3", "FLAC")) {
                return@withContext WriteOutcome.UnsupportedOrFailed("In-file writing supports MP3 & FLAC only")
            }
            val updatedBytes = rewriteBytes(originalBytes, detected, resolvedPayload)
                ?: return@withContext WriteOutcome.UnsupportedOrFailed("Failed to encode $detected tags")

            // Verify writable access first
            try {
                context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                    RandomAccessFile("/proc/self/fd/${pfd.fd}", "rw").use { raf ->
                        raf.setLength(updatedBytes.size.toLong())
                        raf.seek(0L)
                        raf.write(updatedBytes)
                    }
                } ?: return@withContext WriteOutcome.UnsupportedOrFailed("Cannot open write descriptor")
                WriteOutcome.Success(detected)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (sec: SecurityException) {
                requestMediaStoreConsentOrFail(context, uri, sec)
            } catch (_: Exception) {
                // Fallback to OutputStream "wt" for SAF providers that don't expose seekable FD
                try {
                    context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                        out.write(updatedBytes)
                        out.flush()
                    } ?: return@withContext WriteOutcome.UnsupportedOrFailed("Cannot open output stream")
                    WriteOutcome.Success(detected)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (sec2: SecurityException) {
                    requestMediaStoreConsentOrFail(context, uri, sec2)
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (sec: SecurityException) {
            requestMediaStoreConsentOrFail(context, uri, sec)
        } catch (e: Exception) {
            WriteOutcome.UnsupportedOrFailed(e.message ?: "Tag write failed")
        }
    }

    private fun requestMediaStoreConsentOrFail(
        context: Context,
        uri: Uri,
        sec: SecurityException
    ): WriteOutcome {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            uri.scheme == "content" &&
            uri.authority == MediaStore.AUTHORITY
        ) {
            val pi = runCatching {
                MediaStore.createWriteRequest(context.contentResolver, listOf(uri))
            }.getOrNull()
            if (pi != null) {
                return WriteOutcome.RequiresSystemConsent(pi.intentSender)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && sec is RecoverableSecurityException) {
            return WriteOutcome.RequiresSystemConsent(sec.userAction.actionIntent.intentSender)
        }
        return WriteOutcome.UnsupportedOrFailed("Write permission denied by storage provider")
    }

    /**
     * Loads and optionally downscales a small JPEG ByteArray from artwork URI for APIC/PICTURE embedding.
     */
    fun loadArtworkBytes(context: Context, artworkUri: String?): ByteArray? {
        if (artworkUri.isNullOrBlank()) return null
        return runCatching {
            val uri = artworkUri.toUri()
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()?.takeIf { it.isNotEmpty() && it.size <= 3 * 1024 * 1024 }
    }

    internal fun detectContainer(bytes: ByteArray, formatHint: String): String {
        if (bytes.size >= 4 &&
            bytes[0] == 'f'.code.toByte() &&
            bytes[1] == 'L'.code.toByte() &&
            bytes[2] == 'a'.code.toByte() &&
            bytes[3] == 'C'.code.toByte()
        ) {
            return "FLAC"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 'I'.code.toByte() &&
            bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()
        ) {
            return "MP3"
        }
        return formatHint.uppercase()
    }

    internal fun rewriteBytes(
        original: ByteArray,
        formatHint: String,
        payload: TagWritePayload
    ): ByteArray? {
        return when (detectContainer(original, formatHint)) {
            "MP3" -> rewriteMp3Id3v2(original, payload)
            "FLAC" -> rewriteFlacVorbis(original, payload)
            else -> null
        }
    }

    // --- MP3 ID3v2.3 Writer ---

    internal fun rewriteMp3Id3v2(original: ByteArray, payload: TagWritePayload): ByteArray {
        val hasId3 = original.size >= 10 &&
            original[0] == 'I'.code.toByte() &&
            original[1] == 'D'.code.toByte() &&
            original[2] == '3'.code.toByte()

        val oldBodyEnd = if (hasId3) {
            val synchSize = ((original[6].toInt() and 0x7F) shl 21) or
                ((original[7].toInt() and 0x7F) shl 14) or
                ((original[8].toInt() and 0x7F) shl 7) or
                (original[9].toInt() and 0x7F)
            (10 + synchSize).coerceAtMost(original.size)
        } else {
            0
        }

        // Preserve embedded APIC picture frame if user did not pass replacement bytes
        val preservedApicFrame = if (payload.artworkBytes == null && hasId3) {
            extractExistingApicFrame(original, oldBodyEnd)
        } else {
            null
        }

        val framesStream = ByteArrayOutputStream()
        writeId3TextFrame(framesStream, "TIT2", payload.title)
        writeId3TextFrame(framesStream, "TPE1", payload.artist)
        writeId3TextFrame(framesStream, "TALB", payload.album)
        writeId3TextFrame(framesStream, "TPE2", payload.albumArtist)
        writeId3TextFrame(framesStream, "TCON", payload.genre)
        writeId3TextFrame(framesStream, "TYER", payload.year)
        writeId3TextFrame(framesStream, "TRCK", payload.trackNumber)
        writeId3TextFrame(framesStream, "TCOM", payload.composer)
        if (payload.comment.isNotBlank()) {
            writeId3CommFrame(framesStream, payload.comment)
        }
        val art = payload.artworkBytes
        if (art != null && art.isNotEmpty()) {
            writeId3ApicFrame(framesStream, payload.artworkMimeType, art)
        } else if (preservedApicFrame != null) {
            framesStream.write(preservedApicFrame)
        }

        // Add small 256-byte zero padding inside ID3v2 tag for future fast edits
        val rawFrames = framesStream.toByteArray()
        val padding = 256
        val tagSize = rawFrames.size + padding

        val out = ByteArrayOutputStream(10 + tagSize + (original.size - oldBodyEnd))
        out.write('I'.code)
        out.write('D'.code)
        out.write('3'.code)
        out.write(3) // ID3v2.3
        out.write(0)
        out.write(0) // Flags
        // Synchsafe 28-bit integer size
        out.write((tagSize ushr 21) and 0x7F)
        out.write((tagSize ushr 14) and 0x7F)
        out.write((tagSize ushr 7) and 0x7F)
        out.write(tagSize and 0x7F)
        out.write(rawFrames)
        out.write(ByteArray(padding))
        out.write(original, oldBodyEnd, original.size - oldBodyEnd)
        return out.toByteArray()
    }

    private fun writeId3TextFrame(out: ByteArrayOutputStream, frameId: String, value: String) {
        val text = value.trim()
        if (text.isEmpty()) return
        // Encoding byte 0x01 = UTF-16 with BOM (universally supported by ID3v2.3 & Android MediaMetadataRetriever)
        val encoded = text.toByteArray(StandardCharsets.UTF_16)
        val frameSize = 1 + encoded.size
        out.write(frameId.toByteArray(StandardCharsets.US_ASCII), 0, 4)
        out.write((frameSize ushr 24) and 0xFF)
        out.write((frameSize ushr 16) and 0xFF)
        out.write((frameSize ushr 8) and 0xFF)
        out.write(frameSize and 0xFF)
        out.write(0)
        out.write(0)
        out.write(1) // UTF-16 w/ BOM
        out.write(encoded)
    }

    private fun writeId3CommFrame(out: ByteArrayOutputStream, comment: String) {
        val textBytes = comment.trim().toByteArray(StandardCharsets.UTF_16)
        // Encoding(1) + Lang("eng",3) + ShortDesc BOM/Null(4) + Text
        val frameSize = 1 + 3 + 4 + textBytes.size
        out.write("COMM".toByteArray(StandardCharsets.US_ASCII))
        out.write((frameSize ushr 24) and 0xFF)
        out.write((frameSize ushr 16) and 0xFF)
        out.write((frameSize ushr 8) and 0xFF)
        out.write(frameSize and 0xFF)
        out.write(0)
        out.write(0)
        out.write(1) // UTF-16
        out.write("eng".toByteArray(StandardCharsets.US_ASCII))
        out.write(0xFF)
        out.write(0xFE)
        out.write(0)
        out.write(0)
        out.write(textBytes)
    }

    private fun writeId3ApicFrame(out: ByteArrayOutputStream, mimeType: String, imageBytes: ByteArray) {
        val mime = mimeType.ifBlank { "image/jpeg" }.toByteArray(StandardCharsets.ISO_8859_1)
        // Encoding(0x00 ISO-8859-1) + mime + 0x00 + picType(0x03 Cover Front) + desc(0x00) + imageBytes
        val frameSize = 1 + mime.size + 1 + 1 + 1 + imageBytes.size
        out.write("APIC".toByteArray(StandardCharsets.US_ASCII))
        out.write((frameSize ushr 24) and 0xFF)
        out.write((frameSize ushr 16) and 0xFF)
        out.write((frameSize ushr 8) and 0xFF)
        out.write(frameSize and 0xFF)
        out.write(0)
        out.write(0)
        out.write(0) // ISO-8859-1
        out.write(mime)
        out.write(0)
        out.write(3) // Front cover
        out.write(0)
        out.write(imageBytes)
    }

    private fun extractExistingApicFrame(bytes: ByteArray, tagEnd: Int): ByteArray? {
        if (bytes.size < 20 || tagEnd <= 20) return null
        val majorVer = bytes[3].toInt() and 0xFF
        var pos = 10
        while (pos + 10 <= tagEnd) {
            if (bytes[pos] == 0.toByte()) break
            val id = String(bytes, pos, 4, StandardCharsets.US_ASCII)
            val rawSize = if (majorVer >= 4) {
                ((bytes[pos + 4].toInt() and 0x7F) shl 21) or
                    ((bytes[pos + 5].toInt() and 0x7F) shl 14) or
                    ((bytes[pos + 6].toInt() and 0x7F) shl 7) or
                    (bytes[pos + 7].toInt() and 0x7F)
            } else {
                ((bytes[pos + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[pos + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 6].toInt() and 0xFF) shl 8) or
                    (bytes[pos + 7].toInt() and 0xFF)
            }
            if (rawSize <= 0 || pos + 10 + rawSize > tagEnd) break
            if (id == "APIC") {
                val payload = bytes.copyOfRange(pos + 10, pos + 10 + rawSize)
                val rewrapped = ByteArrayOutputStream(10 + payload.size)
                rewrapped.write("APIC".toByteArray(StandardCharsets.US_ASCII))
                rewrapped.write((payload.size ushr 24) and 0xFF)
                rewrapped.write((payload.size ushr 16) and 0xFF)
                rewrapped.write((payload.size ushr 8) and 0xFF)
                rewrapped.write(payload.size and 0xFF)
                rewrapped.write(0)
                rewrapped.write(0)
                rewrapped.write(payload)
                return rewrapped.toByteArray()
            }
            pos += 10 + rawSize
        }
        return null
    }

    // --- FLAC VORBIS_COMMENT + PICTURE Writer ---

    private data class FlacBlock(val type: Int, val data: ByteArray)

    internal fun rewriteFlacVorbis(original: ByteArray, payload: TagWritePayload): ByteArray? {
        if (original.size < 8 ||
            original[0] != 'f'.code.toByte() ||
            original[1] != 'L'.code.toByte() ||
            original[2] != 'a'.code.toByte() ||
            original[3] != 'C'.code.toByte()
        ) {
            return null
        }

        val preservedBlocks = mutableListOf<FlacBlock>()
        var existingPictureBlock: FlacBlock? = null
        var pos = 4
        var reachedLast = false
        while (!reachedLast && pos + 4 <= original.size) {
            val header0 = original[pos].toInt() and 0xFF
            reachedLast = (header0 and 0x80) != 0
            val blockType = header0 and 0x7F
            val len = ((original[pos + 1].toInt() and 0xFF) shl 16) or
                ((original[pos + 2].toInt() and 0xFF) shl 8) or
                (original[pos + 3].toInt() and 0xFF)
            pos += 4
            if (len < 0 || pos + len > original.size) return null
            val blockData = original.copyOfRange(pos, pos + len)
            pos += len
            when (blockType) {
                4, 1 -> Unit // Replace old VORBIS_COMMENT & PADDING
                6 -> existingPictureBlock = FlacBlock(6, blockData)
                else -> preservedBlocks.add(FlacBlock(blockType, blockData))
            }
        }
        if (preservedBlocks.isEmpty()) return null

        val vorbisBytes = buildVorbisCommentBlock(payload)
        val outBlocks = mutableListOf<FlacBlock>()
        outBlocks.addAll(preservedBlocks)
        outBlocks.add(FlacBlock(4, vorbisBytes))
        val art = payload.artworkBytes
        if (art != null && art.isNotEmpty()) {
            outBlocks.add(FlacBlock(6, buildFlacPictureBlock(payload.artworkMimeType, art)))
        } else if (existingPictureBlock != null) {
            outBlocks.add(existingPictureBlock)
        }
        outBlocks.add(FlacBlock(1, ByteArray(256))) // Clean padding block

        val out = ByteArrayOutputStream(original.size + 1024)
        out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))
        outBlocks.forEachIndexed { idx, blk ->
            val isLast = idx == outBlocks.lastIndex
            val hdr = (if (isLast) 0x80 else 0x00) or (blk.type and 0x7F)
            val len = blk.data.size
            out.write(hdr)
            out.write((len ushr 16) and 0xFF)
            out.write((len ushr 8) and 0xFF)
            out.write(len and 0xFF)
            out.write(blk.data)
        }
        out.write(original, pos, original.size - pos)
        return out.toByteArray()
    }

    private fun writeLeInt32(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }

    private fun writeBeInt32(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }

    private fun buildVorbisCommentBlock(payload: TagWritePayload): ByteArray {
        val comments = buildList {
            if (payload.title.isNotBlank()) add("TITLE=${payload.title.trim()}")
            if (payload.artist.isNotBlank()) add("ARTIST=${payload.artist.trim()}")
            if (payload.album.isNotBlank()) add("ALBUM=${payload.album.trim()}")
            if (payload.albumArtist.isNotBlank()) add("ALBUMARTIST=${payload.albumArtist.trim()}")
            if (payload.genre.isNotBlank()) add("GENRE=${payload.genre.trim()}")
            if (payload.year.isNotBlank()) add("DATE=${payload.year.trim()}")
            if (payload.trackNumber.isNotBlank()) add("TRACKNUMBER=${payload.trackNumber.trim()}")
            if (payload.composer.isNotBlank()) add("COMPOSER=${payload.composer.trim()}")
            if (payload.comment.isNotBlank()) add("COMMENT=${payload.comment.trim()}")
        }
        val vendor = "Walkman FLAC TagEngine 1.6".toByteArray(StandardCharsets.UTF_8)
        val out = ByteArrayOutputStream()
        writeLeInt32(out, vendor.size)
        out.write(vendor)
        writeLeInt32(out, comments.size)
        for (c in comments) {
            val cb = c.toByteArray(StandardCharsets.UTF_8)
            writeLeInt32(out, cb.size)
            out.write(cb)
        }
        return out.toByteArray()
    }

    private fun buildFlacPictureBlock(mimeType: String, imageBytes: ByteArray): ByteArray {
        val mime = mimeType.ifBlank { "image/jpeg" }.toByteArray(StandardCharsets.US_ASCII)
        val out = ByteArrayOutputStream(32 + mime.size + imageBytes.size)
        writeBeInt32(out, 3) // Picture type: Front Cover
        writeBeInt32(out, mime.size)
        out.write(mime)
        writeBeInt32(out, 0) // Empty description
        writeBeInt32(out, 0) // Width unknown
        writeBeInt32(out, 0) // Height unknown
        writeBeInt32(out, 24) // Color depth
        writeBeInt32(out, 0) // Indexed colors
        writeBeInt32(out, imageBytes.size)
        out.write(imageBytes)
        return out.toByteArray()
    }
}
