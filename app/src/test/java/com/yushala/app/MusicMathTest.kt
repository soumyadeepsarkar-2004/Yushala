package com.yushala.app

import com.yushala.app.data.PitchName
import com.yushala.app.data.RagaCatalog
import com.yushala.app.data.Swara
import com.yushala.app.data.TaalCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicMathTest {
    @Test
    fun a4PitchIs440HzByDefault() {
        val freq = PitchName.A3.frequencyHz(440.0, 0.0)
        assertEquals(220.0, freq, 0.01)
    }

    @Test
    fun allTaalsHaveMatchingBolCount() {
        TaalCatalog.all.forEach { taal ->
            assertEquals("Taal ${taal.name} bol length", taal.matras, taal.bols.size)
            assertEquals("Taal ${taal.name} vibhag sum", taal.matras, taal.vibhags.sum())
        }
    }

    @Test
    fun allRagasDefineNonEmptyArohaAndAvaroha() {
        RagaCatalog.all.forEach { raga ->
            assertTrue("Raga ${raga.name} aroha", raga.aroha.isNotEmpty())
            assertTrue("Raga ${raga.name} avaroha", raga.avaroha.isNotEmpty())
            assertTrue(Swara.fromSemitone(raga.vadi.semitone) == raga.vadi)
        }
    }
}
