package ne.cleanmasterpro.core

import java.io.File

data class Bilan(
    val supprimes: List<Element>,
    val ignores: List<Element>,
    val annule: Boolean
) {
    /** Somme des tailles des fichiers réellement supprimés. */
    val libere: Long get() = supprimes.sumOf { it.taille }
}

object Nettoyeur {
    /**
     * Supprime la sélection. Un fichier modifié depuis l'analyse est conservé, et un groupe de
     * doublons ne perd jamais son dernier exemplaire intact.
     */
    fun supprimer(
        selection: List<Element>,
        doublons: List<List<Element>>,
        annule: () -> Boolean = { false },
        progression: (Int, Int) -> Unit = { _, _ -> }
    ): Bilan {
        val choisis = selection.distinctBy { it.chemin }
        val chemins = choisis.map { it.chemin }.toSet()
        val bloques = mutableSetOf<String>()
        for (groupe in doublons) {
            if (groupe.none { it.chemin !in chemins && intact(it) }) {
                // Aucun exemplaire conservé n'est sûr : on protège le premier du groupe.
                bloques += groupe.first().chemin
            }
        }

        val supprimes = mutableListOf<Element>()
        val ignores = mutableListOf<Element>()
        var interrompu = false
        choisis.forEachIndexed { i, e ->
            if (interrompu || annule()) {
                interrompu = true
                return@forEachIndexed
            }
            val f = File(e.chemin)
            val permis = e.chemin !in bloques && !protege(e.chemin) &&
                if (e.dossier) f.isDirectory && f.list()?.isEmpty() == true else intact(e)
            if (permis && f.delete()) supprimes += e else ignores += e
            progression(i + 1, choisis.size)
        }
        return Bilan(supprimes, ignores, interrompu)
    }

    private fun intact(e: Element): Boolean {
        val f = File(e.chemin)
        return f.isFile && f.length() == e.taille && f.lastModified() == e.modifie
    }
}
