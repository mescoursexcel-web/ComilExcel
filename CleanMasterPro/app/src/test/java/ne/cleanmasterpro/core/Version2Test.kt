package ne.cleanmasterpro.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class Version2Test {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun photosProchesRegroupees() {
        fun e(n: String, t: Long) = Element(n, t, 0)
        val g = Similaires.grouper(
            listOf(e("a", 10) to 0b1111L, e("b", 20) to 0b0111L, e("c", 5) to -1L, e("plate", 1) to 0L)
        )
        assertEquals(listOf(listOf("b", "a")), g.map { l -> l.map { it.chemin } })
    }

    @Test fun rangementSansEcrasementEtAnnulable() {
        val source = File(tmp.root, "Download/cours.pdf").apply { parentFile!!.mkdirs(); writeText("neuf") }
        val existant = File(tmp.root, "Documents/Rangement/cours.pdf").apply { parentFile!!.mkdirs(); writeText("ancien") }
        val faits = Rangement.appliquer(Rangement.plan(tmp.root))
        assertEquals("ancien", existant.readText())
        assertTrue(File(tmp.root, "Documents/Rangement/cours (2).pdf").exists())
        assertTrue(Rangement.annuler(faits).isEmpty())
        assertEquals("neuf", source.readText())
    }
}
