package com.yushala.app

import com.yushala.app.audio.AcousticSampleBank
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AcousticSampleBankTest {
    private fun buildTestWav(samples: ShortArray, sampleRate: Int = 44100, channels: Int = 1): ByteArray {
        val dataSize = samples.size * 2
        val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(36 + dataSize)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(1) // PCM
        bb.putShort(channels.toShort())
        bb.putInt(sampleRate)
        bb.putInt(sampleRate * channels * 2)
        bb.putShort((channels * 2).toShort())
        bb.putShort(16)
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataSize)
        for (s in samples) bb.putShort(s)
        return bb.array()
    }

    @Test
    fun decodesMonoPcm16WavAccurately() {
        val samples = shortArrayOf(0, 16384, -16384, 32767)
        val clip = AcousticSampleBank.decodePcm16Wav(buildTestWav(samples), 262.0, true, false)
        assertNotNull(clip)
        assertEquals(4, clip!!.pcm.size)
        assertEquals(44100, clip.sampleRate)
        assertEquals(0.5f, clip.pcm[1], 0.001f)
        assertEquals(-0.5f, clip.pcm[2], 0.001f)
    }

    @Test
    fun octaveFoldsPlaybackRateWithinNaturalRange() {
        val bank = AcousticSampleBank()
        val clip = AcousticSampleBank.SampleClip(FloatArray(16), 44100, 130.81, true, true)
        val rateG3 = bank.computePlaybackRate(clip, 196.0, 44100, foldOctave = true)
        assertTrue("Expected rate in [0.70, 1.42], got $rateG3", rateG3 in 0.70..1.42)
        assertEquals(196.0 / 261.62, rateG3, 0.005)
    }

    @Test
    fun loopInterpolationWrapsCleanly() {
        val bank = AcousticSampleBank()
        val pcm = floatArrayOf(0.0f, 1.0f, 0.0f, -1.0f)
        assertEquals(0.5f, bank.sampleLoopLinear(pcm, 0.5), 0.001f)
        assertEquals(-0.5f, bank.sampleLoopLinear(pcm, 3.5), 0.001f)
    }

    @Test
    fun harmonium22kAnchorComputesExactPlaybackRateWithoutOctaveFolding() {
        val bank = AcousticSampleBank()
        val harmC3 = AcousticSampleBank.SampleClip(FloatArray(16), 22050, 130.81, true, true)
        val rateCSharp3 = bank.computePlaybackRate(harmC3, 138.59, 44100, foldOctave = false, minRate = 0.20, maxRate = 1.85)
        assertEquals((138.59 / 130.81) * 0.5, rateCSharp3, 0.002)
    }
}
