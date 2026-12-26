package ne.cleanmasterpro.core

import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** Recherche des contenus identiques : taille, puis début du fichier, puis fichier entier. */
object Doublons {
    private const val DEBUT = 64 * 1024L

    /** Empreinte SHA-256 des [limite] premiers octets, ou null si le fichier est illisible. */
    fun empreinte(fichier: File, limite: Long = Long.MAX_VALUE, controle: () -> Unit = {}): String? = try {
        val md = MessageDigest.getInstance("SHA-256")
        fichier.inputStream().use { flux ->
            val tampon = ByteArray(128 * 1024)
            var reste = limite
            while (reste > 0) {
                controle()
                val n = flux.read(tampon, 0, minOf(reste, tampon.size.toLong()).toInt())
                if (n < 0) break
                md.update(tampon, 0, n)
                reste -= n
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (_: IOException) {
        null
    }

    fun chercher(
        elements: List<Element>,
        controle: () -> Unit = {},
        progression: (Int, Int) -> Unit = { _, _ -> }
    ): List<List<Element>> {
        val memeTaille = elements.filter { it.taille > 0 }.groupBy { it.taille }.values.filter { it.size > 1 }
        val total = memeTaille.sumOf { it.size }
        var fait = 0
        val groupes = mutableListOf<List<Element>>()
        for (lot in memeTaille) {
            val debuts = lot.groupBy {
                progression(++fait, total)
                empreinte(File(it.chemin), DEBUT, controle)
            }
            for ((cle, candidats) in debuts) {
                if (cle == null || candidats.size < 2) continue
                candidats.groupBy { empreinte(File(it.chemin), controle = controle) }
                    .filter { it.key != null && it.value.size > 1 }
                    // Le plus ancien en tête : c'est l'exemplaire proposé à la conservation.
                    .forEach { g -> groupes += g.value.sortedWith(compareBy({ it.modifie }, { it.chemin.length })) }
            }
        }
        return groupes.sortedByDescending { it.first().taille * (it.size - 1) }
    }
}
