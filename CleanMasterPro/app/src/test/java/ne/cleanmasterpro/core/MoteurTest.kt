package ne.cleanmasterpro.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class MoteurTest {
    @get:Rule val tmp = TemporaryFolder()

    private val options = Options(Categorie.entries.toSet(), 1_000_000, true)

    private fun ecrire(chemin: String, contenu: String, jours: Int = 0): File {
        val f = File(tmp.root, chemin)
        f.parentFile!!.mkdirs()
        f.writeText(contenu)
        f.setLastModified(System.currentTimeMillis() - jours * 86_400_000L - 1000)
        return f
    }

    @Test fun doublonsParContenuEtNonParNom() {
        ecrire("Pictures/a.jpg", "identique", 5)
        ecrire("Download/b.jpg", "identique")
        ecrire("DCIM/c.jpg", "different")
        val r = Analyseur(tmp.root).analyser(options)
        assertEquals(1, r.doublons.size)
        assertEquals(listOf("a.jpg", "b.jpg"), r.doublons[0].map { it.nom })
        assertTrue("les doublons ne sont jamais cochés d'office", r.preselection.isEmpty())
    }

    @Test fun doublonsDesMediasWhatsApp() {
        ecrire("Android/media/com.whatsapp/WhatsApp/Media/a.jpg", "photo", 2)
        ecrire("DCIM/b.jpg", "photo")
        assertEquals(1, Analyseur(tmp.root).analyser(options).doublons.size)
    }

    @Test fun resultatMisAJourApresSuppression() {
        ecrire("Pictures/a.jpg", "identique", 5)
        val b = ecrire("Download/b.jpg", "identique")
        val r = Analyseur(tmp.root).analyser(options).sans(setOf(b.path))
        assertTrue(r.doublons.isEmpty())
        assertFalse(Categorie.DOUBLONS in r.parCategorie)
        assertEquals(1, r.familles.getValue(Famille.IMAGES).size)
    }

    @Test fun unExemplaireResteToujours() {
        val a = ecrire("Pictures/a.jpg", "identique", 5)
        val b = ecrire("Download/b.jpg", "identique")
        val r = Analyseur(tmp.root).analyser(options)
        val bilan = Nettoyeur.supprimer(r.doublons[0], r.doublons)
        assertTrue(a.exists())
        assertFalse(b.exists())
        assertEquals(9L, bilan.libere)
    }

    @Test fun fichierModifieApresAnalyseConserve() {
        val f = ecrire("x/vieux.tmp", "abc", 3)
        val r = Analyseur(tmp.root).analyser(options)
        f.writeText("nouveau contenu")
        val bilan = Nettoyeur.supprimer(r.parCategorie.getValue(Categorie.TEMPORAIRES), r.doublons)
        assertTrue(f.exists())
        assertEquals(0L, bilan.libere)
    }

    @Test fun protectionsEtDossiers() {
        ecrire("WhatsApp/Databases/msgstore.db.crypt14", "x", 500)
        ecrire("Pictures/.nomedia", "")
        File(tmp.root, "Download").mkdirs()
        File(tmp.root, "vide").mkdirs()
        ecrire("Android/data/appli/c.tmp", "x", 10)
        val r = Analyseur(tmp.root).analyser(options)
        assertEquals(listOf("vide"), r.parCategorie.getValue(Categorie.DOSSIERS_VIDES).map { it.nom })
        assertEquals(setOf(Categorie.DOSSIERS_VIDES), r.parCategorie.keys)
    }
}
