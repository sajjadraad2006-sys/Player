package dev.auralis.studio.library

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class EmbeddedTrackMetadata(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
) {
    val hasAny: Boolean get() = !title.isNullOrBlank() || !artist.isNullOrBlank() || !album.isNullOrBlank()
}

/**
 * Pure-Kotlin cover art + text metadata embedder/reader for MP4/M4A
 * (`moov/udta/meta/ilst/{covr,©nam,©ART,©alb}`) and MP3 (ID3v2.3 / ID3v2.4 `{APIC,TIT2,TPE1,TALB}`).
 *
 * Embedding tags directly inside downloaded audio files guarantees title, artist, album,
 * and artwork survive app uninstall/reinstall and stay readable by MediaStore and any player
 * with zero extra image storage permissions.
 */
object EmbeddedArtworkWriter {

    private const val MAX_FILE_BYTES = 80 * 1024 * 1024
    private const val MP4_TYPE_UTF8 = 1
    private const val MP4_TYPE_JPEG = 13
    private const val MP4_TYPE_PNG = 14

    private val MP4_NAM_TYPE = byteArrayOf(0xA9.toByte(), 'n'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte())
    private val MP4_ART_TYPE = byteArrayOf(0xA9.toByte(), 'A'.code.toByte(), 'R'.code.toByte(), 'T'.code.toByte())
    private val MP4_ALB_TYPE = byteArrayOf(0xA9.toByte(), 'a'.code.toByte(), 'l'.code.toByte(), 'b'.code.toByte())

    fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()

    fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    fun isValidImage(bytes: ByteArray): Boolean = bytes.size >= 64 && (isJpeg(bytes) || isPng(bytes))

    fun embedCoverArt(audioBytes: ByteArray, imageBytes: ByteArray): ByteArray? =
        embedMetadataAndCover(audioBytes, imageBytes = imageBytes, metadata = null)

    fun embedMetadataAndCover(
        audioBytes: ByteArray,
        imageBytes: ByteArray? = null,
        metadata: EmbeddedTrackMetadata? = null,
    ): ByteArray? {
        val validImg = imageBytes?.takeIf(::isValidImage)
        val hasMeta = metadata?.hasAny == true
        if (validImg == null && !hasMeta) return null
        if (audioBytes.size < 16 || audioBytes.size > MAX_FILE_BYTES) return null
        return when {
            isMp4(audioBytes) -> embedMp4Tags(audioBytes, validImg, metadata)
            isMp3(audioBytes) -> embedMp3Tags(audioBytes, validImg, metadata)
            else -> null
        }
    }

    fun embedCoverArt(file: File, imageBytes: ByteArray): Boolean =
        embedMetadataAndCover(file, imageBytes = imageBytes, metadata = null)

    fun embedMetadataAndCover(
        file: File,
        imageBytes: ByteArray? = null,
        metadata: EmbeddedTrackMetadata? = null,
    ): Boolean {
        if (!file.exists() || !file.isFile || file.length() !in 16..MAX_FILE_BYTES.toLong()) return false
        return runCatching {
            val original = file.readBytes()
            val updated = embedMetadataAndCover(original, imageBytes, metadata) ?: return@runCatching false
            val tmp = File(file.parentFile, "${file.name}.cover_tmp")
            tmp.writeBytes(updated)
            if (tmp.length() < original.size) {
                tmp.delete()
                return@runCatching false
            }
            if (!tmp.renameTo(file)) {
                file.writeBytes(updated)
                tmp.delete()
            }
            true
        }.getOrDefault(false)
    }

    fun embedCoverArt(context: Context, uri: Uri, imageBytes: ByteArray): Boolean =
        embedMetadataAndCover(context, uri, imageBytes = imageBytes, metadata = null)

    fun embedMetadataAndCover(
        context: Context,
        uri: Uri,
        imageBytes: ByteArray? = null,
        metadata: EmbeddedTrackMetadata? = null,
    ): Boolean {
        val validImg = imageBytes?.takeIf(::isValidImage)
        if (validImg == null && metadata?.hasAny != true) return false
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val path = uri.path ?: return false
            return embedMetadataAndCover(File(path), validImg, metadata)
        }
        return runCatching {
            val original = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > MAX_FILE_BYTES) return@runCatching false
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return@runCatching false
            val updated = embedMetadataAndCover(original, validImg, metadata) ?: return@runCatching false
            if (updated.size < 16) return@runCatching false
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(updated)
                out.flush()
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    fun extractCoverArt(audioBytes: ByteArray): ByteArray? = when {
        isMp4(audioBytes) -> extractMp4CoverArt(audioBytes)
        isMp3(audioBytes) -> extractMp3CoverArt(audioBytes)
        else -> null
    }

    fun extractMetadata(audioBytes: ByteArray): EmbeddedTrackMetadata? = when {
        isMp4(audioBytes) -> extractMp4Metadata(audioBytes)
        isMp3(audioBytes) -> extractMp3Metadata(audioBytes)
        else -> null
    }

    fun isMp4(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()

    fun isMp3(bytes: ByteArray): Boolean {
        if (bytes.size < 10) return false
        if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
            return true
        }
        return bytes[0] == 0xFF.toByte() && (bytes[1].toInt() and 0xE0) == 0xE0
    }

    // ── MP4 / M4A `moov/udta/meta/ilst/{covr,©nam,©ART,©alb}` ───────────────

    private data class Atom(val type: String, val rawType: ByteArray, val start: Int, val size: Int, val headerSize: Int) {
        val payloadStart: Int get() = start + headerSize
        val end: Int get() = start + size
    }

    private fun parseAtoms(bytes: ByteArray, from: Int, to: Int): List<Atom>? {
        val list = mutableListOf<Atom>()
        var pos = from
        while (pos + 8 <= to) {
            val rawSize = readUInt32(bytes, pos)
            val rawType = bytes.copyOfRange(pos + 4, pos + 8)
            val type = String(rawType, Charsets.ISO_8859_1)
            val headerSize: Int
            val size: Int
            if (rawSize == 1L) {
                if (pos + 16 > to) return null
                val large = readInt64(bytes, pos + 8)
                if (large < 16L || large > Int.MAX_VALUE) return null
                headerSize = 16
                size = large.toInt()
            } else if (rawSize == 0L) {
                headerSize = 8
                size = to - pos
            } else {
                if (rawSize < 8L || rawSize > Int.MAX_VALUE) return null
                headerSize = 8
                size = rawSize.toInt()
            }
            if (pos + size > to) return null
            list.add(Atom(type, rawType, pos, size, headerSize))
            pos += size
        }
        return if (pos == to) list else list.takeIf { it.isNotEmpty() }
    }

    private fun makeAtom(type: String, payload: ByteArray): ByteArray =
        makeAtom(type.toByteArray(Charsets.ISO_8859_1), payload)

    private fun makeAtom(rawType: ByteArray, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        writeUInt32(out, 0, out.size.toLong())
        rawType.copyInto(out, 4, 0, 4)
        payload.copyInto(out, 8)
        return out
    }

    private fun makeCovrAtom(imageBytes: ByteArray): ByteArray {
        val dataType = if (isPng(imageBytes)) MP4_TYPE_PNG else MP4_TYPE_JPEG
        val dataPayload = ByteArray(8 + imageBytes.size)
        writeUInt32(dataPayload, 0, dataType.toLong())
        imageBytes.copyInto(dataPayload, 8)
        return makeAtom("covr", makeAtom("data", dataPayload))
    }

    private fun makeMp4TextAtom(rawType: ByteArray, text: String): ByteArray {
        val utf8 = text.toByteArray(Charsets.UTF_8)
        val dataPayload = ByteArray(8 + utf8.size)
        writeUInt32(dataPayload, 0, MP4_TYPE_UTF8.toLong())
        utf8.copyInto(dataPayload, 8)
        return makeAtom(rawType, makeAtom("data", dataPayload))
    }

    private fun makeMdirHdlrAtom(): ByteArray {
        val payload = ByteArray(25)
        "mdir".toByteArray(Charsets.ISO_8859_1).copyInto(payload, 8)
        "appl".toByteArray(Charsets.ISO_8859_1).copyInto(payload, 12)
        return makeAtom("hdlr", payload)
    }

    private fun embedMp4Tags(
        fileBytes: ByteArray,
        imageBytes: ByteArray?,
        metadata: EmbeddedTrackMetadata?,
    ): ByteArray? {
        val topAtoms = parseAtoms(fileBytes, 0, fileBytes.size) ?: return null
        val moov = topAtoms.firstOrNull { it.type == "moov" } ?: return null
        if (moov.headerSize != 8) return null
        val mdat = topAtoms.firstOrNull { it.type == "mdat" }

        val replacedKeys = mutableSetOf<String>()
        val newIlstAtoms = ByteArrayOutputStream()
        if (imageBytes != null) {
            replacedKeys.add("covr")
            newIlstAtoms.write(makeCovrAtom(imageBytes))
        }
        metadata?.title?.takeIf { it.isNotBlank() }?.let {
            replacedKeys.add(String(MP4_NAM_TYPE, Charsets.ISO_8859_1))
            newIlstAtoms.write(makeMp4TextAtom(MP4_NAM_TYPE, it.trim()))
        }
        metadata?.artist?.takeIf { it.isNotBlank() }?.let {
            replacedKeys.add(String(MP4_ART_TYPE, Charsets.ISO_8859_1))
            newIlstAtoms.write(makeMp4TextAtom(MP4_ART_TYPE, it.trim()))
        }
        metadata?.album?.takeIf { it.isNotBlank() }?.let {
            replacedKeys.add(String(MP4_ALB_TYPE, Charsets.ISO_8859_1))
            newIlstAtoms.write(makeMp4TextAtom(MP4_ALB_TYPE, it.trim()))
        }
        val appendedIlstBytes = newIlstAtoms.toByteArray()

        val moovChildren = parseAtoms(fileBytes, moov.payloadStart, moov.end) ?: return null
        val existingUdta = moovChildren.firstOrNull { it.type == "udta" }

        val newUdta = if (existingUdta != null && existingUdta.headerSize == 8) {
            val udtaChildren = parseAtoms(fileBytes, existingUdta.payloadStart, existingUdta.end) ?: return null
            val existingMeta = udtaChildren.firstOrNull { it.type == "meta" }
            val newMeta = if (existingMeta != null && existingMeta.headerSize == 8 && existingMeta.size >= 12) {
                val metaHeader4 = fileBytes.copyOfRange(existingMeta.payloadStart, existingMeta.payloadStart + 4)
                val metaChildren = parseAtoms(fileBytes, existingMeta.payloadStart + 4, existingMeta.end) ?: return null
                val hasHdlr = metaChildren.any { it.type == "hdlr" }
                val existingIlst = metaChildren.firstOrNull { it.type == "ilst" }
                val metaOut = ByteArrayOutputStream()
                metaOut.write(metaHeader4)
                if (!hasHdlr) metaOut.write(makeMdirHdlrAtom())
                for (child in metaChildren) {
                    if (child === existingIlst && existingIlst.headerSize == 8) {
                        val ilstChildren = parseAtoms(fileBytes, existingIlst.payloadStart, existingIlst.end) ?: return null
                        val ilstOut = ByteArrayOutputStream()
                        for (ic in ilstChildren) {
                            if (ic.type !in replacedKeys) ilstOut.write(fileBytes, ic.start, ic.size)
                        }
                        ilstOut.write(appendedIlstBytes)
                        metaOut.write(makeAtom("ilst", ilstOut.toByteArray()))
                    } else {
                        metaOut.write(fileBytes, child.start, child.size)
                    }
                }
                if (existingIlst == null) {
                    metaOut.write(makeAtom("ilst", appendedIlstBytes))
                }
                makeAtom("meta", metaOut.toByteArray())
            } else {
                val metaOut = ByteArrayOutputStream()
                metaOut.write(ByteArray(4))
                metaOut.write(makeMdirHdlrAtom())
                metaOut.write(makeAtom("ilst", appendedIlstBytes))
                makeAtom("meta", metaOut.toByteArray())
            }

            val udtaOut = ByteArrayOutputStream()
            for (child in udtaChildren) {
                if (child === existingMeta) udtaOut.write(newMeta)
                else udtaOut.write(fileBytes, child.start, child.size)
            }
            if (existingMeta == null) udtaOut.write(newMeta)
            makeAtom("udta", udtaOut.toByteArray())
        } else {
            val metaOut = ByteArrayOutputStream()
            metaOut.write(ByteArray(4))
            metaOut.write(makeMdirHdlrAtom())
            metaOut.write(makeAtom("ilst", appendedIlstBytes))
            makeAtom("udta", makeAtom("meta", metaOut.toByteArray()))
        }

        val moovPayloadOut = ByteArrayOutputStream()
        for (child in moovChildren) {
            if (child === existingUdta) moovPayloadOut.write(newUdta)
            else moovPayloadOut.write(fileBytes, child.start, child.size)
        }
        if (existingUdta == null) moovPayloadOut.write(newUdta)

        val newMoov = makeAtom("moov", moovPayloadOut.toByteArray())
        val delta = (newMoov.size - moov.size).toLong()

        if (mdat != null && moov.start < mdat.start && delta != 0L) {
            val threshold = moov.end.toLong()
            if (!shiftMp4ChunkOffsets(newMoov, 8, newMoov.size, threshold, delta)) {
                return null
            }
        }

        val result = ByteArrayOutputStream(fileBytes.size + delta.toInt().coerceAtLeast(0))
        result.write(fileBytes, 0, moov.start)
        result.write(newMoov)
        result.write(fileBytes, moov.end, fileBytes.size - moov.end)
        return result.toByteArray()
    }

    private fun shiftMp4ChunkOffsets(
        bytes: ByteArray,
        from: Int,
        to: Int,
        thresholdOffset: Long,
        delta: Long,
    ): Boolean {
        val children = parseAtoms(bytes, from, to) ?: return true
        for (atom in children) {
            when (atom.type) {
                "trak", "mdia", "minf", "stbl", "edts", "dinf" -> {
                    if (!shiftMp4ChunkOffsets(bytes, atom.payloadStart, atom.end, thresholdOffset, delta)) {
                        return false
                    }
                }
                "stco" -> {
                    if (atom.payloadStart + 8 > atom.end) return false
                    val count = readUInt32(bytes, atom.payloadStart + 4).toInt()
                    var pos = atom.payloadStart + 8
                    if (pos + count * 4L > atom.end) return false
                    for (i in 0 until count) {
                        val oldOffset = readUInt32(bytes, pos)
                        if (oldOffset >= thresholdOffset) {
                            val newOffset = oldOffset + delta
                            if (newOffset < 0L || newOffset > 0xFFFFFFFFL) return false
                            writeUInt32(bytes, pos, newOffset)
                        }
                        pos += 4
                    }
                }
                "co64" -> {
                    if (atom.payloadStart + 8 > atom.end) return false
                    val count = readUInt32(bytes, atom.payloadStart + 4).toInt()
                    var pos = atom.payloadStart + 8
                    if (pos + count * 8L > atom.end) return false
                    for (i in 0 until count) {
                        val oldOffset = readInt64(bytes, pos)
                        if (oldOffset >= thresholdOffset) {
                            val newOffset = oldOffset + delta
                            if (newOffset < 0L) return false
                            writeInt64(bytes, pos, newOffset)
                        }
                        pos += 8
                    }
                }
            }
        }
        return true
    }

    private fun findMp4IlstAtoms(bytes: ByteArray): List<Atom>? {
        val top = parseAtoms(bytes, 0, bytes.size) ?: return null
        val moov = top.firstOrNull { it.type == "moov" } ?: return null
        val udta = parseAtoms(bytes, moov.payloadStart, moov.end)?.firstOrNull { it.type == "udta" } ?: return null
        val meta = parseAtoms(bytes, udta.payloadStart, udta.end)?.firstOrNull { it.type == "meta" } ?: return null
        if (meta.payloadStart + 4 > meta.end) return null
        val ilst = parseAtoms(bytes, meta.payloadStart + 4, meta.end)?.firstOrNull { it.type == "ilst" } ?: return null
        return parseAtoms(bytes, ilst.payloadStart, ilst.end)
    }

    private fun extractMp4CoverArt(bytes: ByteArray): ByteArray? {
        val covr = findMp4IlstAtoms(bytes)?.firstOrNull { it.type == "covr" } ?: return null
        val data = parseAtoms(bytes, covr.payloadStart, covr.end)?.firstOrNull { it.type == "data" } ?: return null
        if (data.payloadStart + 8 >= data.end) return null
        return bytes.copyOfRange(data.payloadStart + 8, data.end)
    }

    private fun extractMp4Metadata(bytes: ByteArray): EmbeddedTrackMetadata? {
        val ilstAtoms = findMp4IlstAtoms(bytes) ?: return null
        fun readText(rawType: ByteArray): String? {
            val atom = ilstAtoms.firstOrNull { it.rawType.contentEquals(rawType) } ?: return null
            val data = parseAtoms(bytes, atom.payloadStart, atom.end)?.firstOrNull { it.type == "data" } ?: return null
            if (data.payloadStart + 8 >= data.end) return null
            return String(bytes, data.payloadStart + 8, data.end - (data.payloadStart + 8), Charsets.UTF_8)
                .takeIf { it.isNotBlank() }
        }
        val meta = EmbeddedTrackMetadata(
            title = readText(MP4_NAM_TYPE),
            artist = readText(MP4_ART_TYPE),
            album = readText(MP4_ALB_TYPE),
        )
        return meta.takeIf { it.hasAny }
    }

    // ── MP3 ID3v2.3 / ID3v2.4 `{APIC,TIT2,TPE1,TALB}` ───────────────────────

    private fun embedMp3Tags(
        fileBytes: ByteArray,
        imageBytes: ByteArray?,
        metadata: EmbeddedTrackMetadata?,
    ): ByteArray? {
        val hasId3 = fileBytes.size >= 10 &&
            fileBytes[0] == 'I'.code.toByte() &&
            fileBytes[1] == 'D'.code.toByte() &&
            fileBytes[2] == '3'.code.toByte()

        val major = if (hasId3) (fileBytes[3].toInt() and 0xFF) else 3
        if (major != 3 && major != 4) return null
        val v24 = (major == 4)

        val replacedIds = mutableSetOf<String>()
        val addedFrames = ByteArrayOutputStream()
        if (imageBytes != null) {
            replacedIds.add("APIC")
            val mime = if (isPng(imageBytes)) "image/png" else "image/jpeg"
            addedFrames.write(buildId3ApicFrame(mime, imageBytes, v24 = v24))
        }
        metadata?.title?.takeIf { it.isNotBlank() }?.let {
            replacedIds.add("TIT2")
            addedFrames.write(buildId3TextFrame("TIT2", it.trim(), v24 = v24))
        }
        metadata?.artist?.takeIf { it.isNotBlank() }?.let {
            replacedIds.add("TPE1")
            addedFrames.write(buildId3TextFrame("TPE1", it.trim(), v24 = v24))
        }
        metadata?.album?.takeIf { it.isNotBlank() }?.let {
            replacedIds.add("TALB")
            addedFrames.write(buildId3TextFrame("TALB", it.trim(), v24 = v24))
        }

        if (!hasId3) {
            val body = addedFrames.toByteArray()
            val header = buildId3Header(majorVersion = 3, flags = 0, bodySize = body.size)
            return header + body + fileBytes
        }

        val flags = fileBytes[5].toInt() and 0xFF
        val tagBodySize = readSynchsafeInt(fileBytes, 6)
        val hasFooter = (flags and 0x10) != 0
        val totalTagSize = 10 + tagBodySize + if (hasFooter) 10 else 0
        if (totalTagSize > fileBytes.size) return null

        val bodyEnd = 10 + tagBodySize
        val keptFrames = ByteArrayOutputStream()
        var pos = 10
        if ((flags and 0x40) != 0 && pos + 4 <= bodyEnd) {
            val extSize = if (v24) readSynchsafeInt(fileBytes, pos) else readUInt32(fileBytes, pos).toInt()
            pos += if (v24) extSize else (extSize + 4)
        }
        while (pos + 10 <= bodyEnd) {
            if (fileBytes[pos] == 0.toByte()) break
            val frameId = String(fileBytes, pos, 4, Charsets.ISO_8859_1)
            if (!frameId.all { it in 'A'..'Z' || it in '0'..'9' }) break
            val frameSize = if (v24) readSynchsafeInt(fileBytes, pos + 4) else readUInt32(fileBytes, pos + 4).toInt()
            if (frameSize < 0 || pos + 10 + frameSize > bodyEnd) break
            if (frameId !in replacedIds) {
                keptFrames.write(fileBytes, pos, 10 + frameSize)
            }
            pos += 10 + frameSize
        }
        keptFrames.write(addedFrames.toByteArray())
        val bodyBytes = keptFrames.toByteArray()
        val header = buildId3Header(majorVersion = major, flags = flags and 0xCF, bodySize = bodyBytes.size)
        val audioPayload = fileBytes.copyOfRange(totalTagSize, fileBytes.size)
        return header + bodyBytes + audioPayload
    }

    private fun extractMp3CoverArt(bytes: ByteArray): ByteArray? {
        if (bytes.size < 10 || bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) {
            return null
        }
        val v24 = (bytes[3].toInt() and 0xFF) == 4
        val flags = bytes[5].toInt() and 0xFF
        val bodyEnd = (10 + readSynchsafeInt(bytes, 6)).coerceAtMost(bytes.size)
        var pos = 10
        if ((flags and 0x40) != 0 && pos + 4 <= bodyEnd) {
            val extSize = if (v24) readSynchsafeInt(bytes, pos) else readUInt32(bytes, pos).toInt()
            pos += if (v24) extSize else (extSize + 4)
        }
        while (pos + 10 <= bodyEnd) {
            if (bytes[pos] == 0.toByte()) break
            val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (v24) readSynchsafeInt(bytes, pos + 4) else readUInt32(bytes, pos + 4).toInt()
            if (frameSize <= 0 || pos + 10 + frameSize > bodyEnd) break
            if (frameId == "APIC") {
                val payloadStart = pos + 10
                val payloadEnd = payloadStart + frameSize
                val encoding = bytes[payloadStart].toInt() and 0xFF
                var cursor = payloadStart + 1
                while (cursor < payloadEnd && bytes[cursor] != 0.toByte()) cursor++
                cursor += 2
                if (encoding == 1 || encoding == 2) {
                    while (cursor + 1 < payloadEnd && !(bytes[cursor] == 0.toByte() && bytes[cursor + 1] == 0.toByte())) {
                        cursor += 2
                    }
                    cursor += 2
                } else {
                    while (cursor < payloadEnd && bytes[cursor] != 0.toByte()) cursor++
                    cursor += 1
                }
                if (cursor < payloadEnd) return bytes.copyOfRange(cursor, payloadEnd)
            }
            pos += 10 + frameSize
        }
        return null
    }

    private fun extractMp3Metadata(bytes: ByteArray): EmbeddedTrackMetadata? {
        if (bytes.size < 10 || bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) {
            return null
        }
        val v24 = (bytes[3].toInt() and 0xFF) == 4
        val flags = bytes[5].toInt() and 0xFF
        val bodyEnd = (10 + readSynchsafeInt(bytes, 6)).coerceAtMost(bytes.size)
        var pos = 10
        if ((flags and 0x40) != 0 && pos + 4 <= bodyEnd) {
            val extSize = if (v24) readSynchsafeInt(bytes, pos) else readUInt32(bytes, pos).toInt()
            pos += if (v24) extSize else (extSize + 4)
        }
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        while (pos + 10 <= bodyEnd) {
            if (bytes[pos] == 0.toByte()) break
            val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
            val frameSize = if (v24) readSynchsafeInt(bytes, pos + 4) else readUInt32(bytes, pos + 4).toInt()
            if (frameSize <= 1 || pos + 10 + frameSize > bodyEnd) break
            if (frameId == "TIT2" || frameId == "TPE1" || frameId == "TALB") {
                val enc = bytes[pos + 10].toInt() and 0xFF
                val raw = bytes.copyOfRange(pos + 11, pos + 10 + frameSize)
                val decoded = when (enc) {
                    1 -> String(raw, Charsets.UTF_16)
                    2 -> String(raw, Charsets.UTF_16BE)
                    3 -> String(raw, Charsets.UTF_8)
                    else -> String(raw, Charsets.ISO_8859_1)
                }.trimEnd('\u0000').trim()
                if (decoded.isNotBlank()) {
                    when (frameId) {
                        "TIT2" -> title = decoded
                        "TPE1" -> artist = decoded
                        "TALB" -> album = decoded
                    }
                }
            }
            pos += 10 + frameSize
        }
        return EmbeddedTrackMetadata(title, artist, album).takeIf { it.hasAny }
    }

    private fun buildId3Header(majorVersion: Int, flags: Int, bodySize: Int): ByteArray {
        val header = ByteArray(10)
        header[0] = 'I'.code.toByte()
        header[1] = 'D'.code.toByte()
        header[2] = '3'.code.toByte()
        header[3] = majorVersion.toByte()
        header[4] = 0
        header[5] = flags.toByte()
        writeSynchsafeInt(header, 6, bodySize)
        return header
    }

    private fun buildId3TextFrame(frameId: String, value: String, v24: Boolean): ByteArray {
        val body = if (v24) {
            byteArrayOf(3) + value.toByteArray(Charsets.UTF_8) // UTF-8
        } else {
            val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
            byteArrayOf(1) + utf16LeBom + value.toByteArray(Charsets.UTF_16LE) // UTF-16 w/ BOM (full Arabic support in v2.3!)
        }
        val frame = ByteArray(10 + body.size)
        frameId.toByteArray(Charsets.ISO_8859_1).copyInto(frame, 0, 0, 4)
        if (v24) writeSynchsafeInt(frame, 4, body.size) else writeUInt32(frame, 4, body.size.toLong())
        body.copyInto(frame, 10)
        return frame
    }

    private fun buildId3ApicFrame(mime: String, imageBytes: ByteArray, v24: Boolean): ByteArray {
        val mimeBytes = mime.toByteArray(Charsets.ISO_8859_1)
        val payload = ByteArrayOutputStream(1 + mimeBytes.size + 1 + 1 + 1 + imageBytes.size)
        payload.write(0)
        payload.write(mimeBytes)
        payload.write(0)
        payload.write(3)
        payload.write(0)
        payload.write(imageBytes)
        val body = payload.toByteArray()
        val frame = ByteArray(10 + body.size)
        "APIC".toByteArray(Charsets.ISO_8859_1).copyInto(frame, 0, 0, 4)
        if (v24) writeSynchsafeInt(frame, 4, body.size) else writeUInt32(frame, 4, body.size.toLong())
        body.copyInto(frame, 10)
        return frame
    }

    private fun readUInt32(bytes: ByteArray, offset: Int): Long =
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL

    private fun writeUInt32(bytes: ByteArray, offset: Int, value: Long) {
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.BIG_ENDIAN).putInt(value.toInt())
    }

    private fun readInt64(bytes: ByteArray, offset: Int): Long =
        ByteBuffer.wrap(bytes, offset, 8).order(ByteOrder.BIG_ENDIAN).long

    private fun writeInt64(bytes: ByteArray, offset: Int, value: Long) {
        ByteBuffer.wrap(bytes, offset, 8).order(ByteOrder.BIG_ENDIAN).putLong(value)
    }

    private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun writeSynchsafeInt(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value shr 21) and 0x7F).toByte()
        bytes[offset + 1] = ((value shr 14) and 0x7F).toByte()
        bytes[offset + 2] = ((value shr 7) and 0x7F).toByte()
        bytes[offset + 3] = (value and 0x7F).toByte()
    }
}
