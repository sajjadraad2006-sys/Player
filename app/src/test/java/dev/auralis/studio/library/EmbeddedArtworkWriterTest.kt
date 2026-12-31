package dev.auralis.studio.library

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EmbeddedArtworkWriterTest {

    private fun fakeJpeg(size: Int = 128): ByteArray = ByteArray(size) { idx ->
        when (idx) {
            0 -> 0xFF.toByte()
            1 -> 0xD8.toByte()
            2 -> 0xFF.toByte()
            3 -> 0xE0.toByte()
            else -> (idx and 0x7F).toByte()
        }
    }

    private fun fakePng(size: Int = 128): ByteArray = ByteArray(size) { idx ->
        when (idx) {
            0 -> 0x89.toByte()
            1 -> 0x50.toByte()
            2 -> 0x4E.toByte()
            3 -> 0x47.toByte()
            4 -> 0x0D.toByte()
            5 -> 0x0A.toByte()
            6 -> 0x1A.toByte()
            7 -> 0x0A.toByte()
            else -> ((idx * 3) and 0x7F).toByte()
        }
    }

    private fun box(type: String, payload: ByteArray): ByteArray {
        val out = ByteArray(8 + payload.size)
        ByteBuffer.wrap(out, 0, 4).order(ByteOrder.BIG_ENDIAN).putInt(out.size)
        type.toByteArray(Charsets.ISO_8859_1).copyInto(out, 4)
        payload.copyInto(out, 8)
        return out
    }

    private fun buildMinimalMp4(moovBeforeMdat: Boolean): Triple<ByteArray, Int, Int> {
        val ftyp = box("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42".toByteArray(Charsets.ISO_8859_1))
        val mdatPayload = ByteArray(64) { 0x42 }
        val mdat = box("mdat", mdatPayload)

        val stcoPlaceholder = ByteArray(12) // version/flags(4) + count=1(4) + offset(4)
        ByteBuffer.wrap(stcoPlaceholder, 4, 4).order(ByteOrder.BIG_ENDIAN).putInt(1)
        val initialMdatPayloadOffset = if (moovBeforeMdat) {
            // ftyp + moov(stco inside trak/mdia/minf/stbl) + mdat header(8)
            val tmpMoov = box("moov", box("trak", box("mdia", box("minf", box("stbl", box("stco", stcoPlaceholder))))))
            ftyp.size + tmpMoov.size + 8
        } else {
            ftyp.size + 8
        }
        ByteBuffer.wrap(stcoPlaceholder, 8, 4).order(ByteOrder.BIG_ENDIAN).putInt(initialMdatPayloadOffset)
        val moov = box("moov", box("trak", box("mdia", box("minf", box("stbl", box("stco", stcoPlaceholder))))))

        val out = ByteArrayOutputStream()
        out.write(ftyp)
        if (moovBeforeMdat) {
            out.write(moov)
            out.write(mdat)
        } else {
            out.write(mdat)
            out.write(moov)
        }
        return Triple(out.toByteArray(), moov.size, initialMdatPayloadOffset)
    }

    private fun readFirstStcoOffset(mp4: ByteArray): Int {
        var pos = 0
        while (pos + 8 <= mp4.size) {
            val size = ByteBuffer.wrap(mp4, pos, 4).order(ByteOrder.BIG_ENDIAN).int
            val type = String(mp4, pos + 4, 4, Charsets.ISO_8859_1)
            if (type == "moov" || type == "trak" || type == "mdia" || type == "minf" || type == "stbl") {
                pos += 8
                continue
            }
            if (type == "stco") {
                return ByteBuffer.wrap(mp4, pos + 16, 4).order(ByteOrder.BIG_ENDIAN).int
            }
            pos += size
        }
        throw AssertionError("stco atom not found")
    }

    @Test
    fun mp4Embed_beforeMdat_shiftsStcoAndRoundTripsCover() {
        val (original, oldMoovSize, oldOffset) = buildMinimalMp4(moovBeforeMdat = true)
        val jpeg = fakeJpeg(160)
        val updated = EmbeddedArtworkWriter.embedCoverArt(original, jpeg)
        assertNotNull(updated)
        updated!!

        val delta = updated.size - original.size
        assertTrue(delta > jpeg.size)
        val newOffset = readFirstStcoOffset(updated)
        assertEquals(oldOffset + delta, newOffset)

        val extracted = EmbeddedArtworkWriter.extractCoverArt(updated)
        assertNotNull(extracted)
        assertArrayEquals(jpeg, extracted)

        // Ensure replacing existing cover art keeps offset exact and updates bytes
        val png = fakePng(200)
        val replaced = EmbeddedArtworkWriter.embedCoverArt(updated, png)
        assertNotNull(replaced)
        replaced!!
        val delta2 = replaced.size - original.size
        assertEquals(oldOffset + delta2, readFirstStcoOffset(replaced))
        assertArrayEquals(png, EmbeddedArtworkWriter.extractCoverArt(replaced))
        assertTrue(oldMoovSize > 0)
    }

    @Test
    fun mp4Embed_afterMdat_leavesStcoUnchanged() {
        val (original, _, oldOffset) = buildMinimalMp4(moovBeforeMdat = false)
        val jpeg = fakeJpeg(140)
        val updated = EmbeddedArtworkWriter.embedCoverArt(original, jpeg)
        assertNotNull(updated)
        updated!!
        assertEquals(oldOffset, readFirstStcoOffset(updated))
        assertArrayEquals(jpeg, EmbeddedArtworkWriter.extractCoverArt(updated))
    }

    @Test
    fun mp3Embed_withoutAndWithExistingId3_roundTripsCover() {
        val rawMp3Frame = ByteArray(256) { if (it == 0) 0xFF.toByte() else if (it == 1) 0xFB.toByte() else 0x11 }
        val jpeg = fakeJpeg(150)
        val tagged = EmbeddedArtworkWriter.embedCoverArt(rawMp3Frame, jpeg)
        assertNotNull(tagged)
        tagged!!
        assertArrayEquals(jpeg, EmbeddedArtworkWriter.extractCoverArt(tagged))

        // Replace cover in existing ID3v2.3 tag
        val png = fakePng(180)
        val replaced = EmbeddedArtworkWriter.embedCoverArt(tagged, png)
        assertNotNull(replaced)
        replaced!!
        assertArrayEquals(png, EmbeddedArtworkWriter.extractCoverArt(replaced))
    }

    @Test
    fun embedMetadataAndCover_roundTripsArabicTagsInMp4AndMp3() {
        val meta = EmbeddedTrackMetadata(title = "تملي معاك", artist = "عمرو دياب", album = "تملي معاك")
        val (mp4, _, oldOffset) = buildMinimalMp4(moovBeforeMdat = true)
        val jpeg = fakeJpeg(128)
        val mp4Tagged = EmbeddedArtworkWriter.embedMetadataAndCover(mp4, jpeg, meta)
        assertNotNull(mp4Tagged)
        mp4Tagged!!
        val delta = mp4Tagged.size - mp4.size
        assertEquals(oldOffset + delta, readFirstStcoOffset(mp4Tagged))
        assertArrayEquals(jpeg, EmbeddedArtworkWriter.extractCoverArt(mp4Tagged))
        assertEquals(meta, EmbeddedArtworkWriter.extractMetadata(mp4Tagged))

        val rawMp3 = ByteArray(256) { if (it == 0) 0xFF.toByte() else if (it == 1) 0xFB.toByte() else 0x22 }
        val mp3Tagged = EmbeddedArtworkWriter.embedMetadataAndCover(rawMp3, jpeg, meta)
        assertNotNull(mp3Tagged)
        mp3Tagged!!
        assertArrayEquals(jpeg, EmbeddedArtworkWriter.extractCoverArt(mp3Tagged))
        assertEquals(meta, EmbeddedArtworkWriter.extractMetadata(mp3Tagged))
    }
}
