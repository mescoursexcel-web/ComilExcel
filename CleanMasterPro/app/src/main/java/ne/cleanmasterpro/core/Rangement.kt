package ne.cleanmasterpro.core

import java.io.File

data class Deplacement(val de: String, val vers: String)

/** Range les fichiers posés directement dans Download, sans jamais écraser un fichier. */
object Rangement {
    fun plan(racine: File): List<Deplacement> {
        val fichiers = File(racine, "Download").listFiles()?.filter { it.isFile && !it.name.startsWith(".") }
            ?: return emptyList()
        val reserves = mutableSetOf<String>()
        return fichiers.sortedBy { it.name }.mapNotNull { f ->
            val dossier = when (famille(f.name)) {
                Famille.IMAGES -> "Pictures/Rangement"
                Famille.VIDEOS -> "Movies/Rangement"
                Famille.AUDIO -> "Music/Rangement"
                Famille.PDF, Famille.DOCUMENTS -> "Documents/Rangement"
                Famille.ZIP -> "Download/Archives"
                Famille.APK -> "Download/Installateurs"
                Famille.AUTRES -> return@mapNotNull null
            }
            val cible = libre(File(racine, dossier), f.name, reserves)
            reserves += cible.path
            Deplacement(f.path, cible.path)
        }
    }

    private fun libre(dossier: File, nom: String, reserves: Set<String>): File {
        var cible = File(dossier, nom)
        var n = 2
        val base = nom.substringBeforeLast('.')
        val ext = nom.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
        while (cible.exists() || cible.path in reserves) cible = File(dossier, "$base (${n++})$ext")
        return cible
    }

    /** Renvoie seulement les déplacements réellement effectués. */
    fun appliquer(plan: List<Deplacement>): List<Deplacement> = plan.filter { d ->
        val de = File(d.de)
        val vers = File(d.vers)
        vers.parentFile?.mkdirs()
        de.isFile && !vers.exists() && de.renameTo(vers)
    }

    /** Remet les fichiers à leur place ; renvoie ceux qui n'ont pas pu l'être. */
    fun annuler(faits: List<Deplacement>): List<Deplacement> {
        val remis = appliquer(faits.map { Deplacement(it.vers, it.de) }).map { it.vers }.toSet()
        return faits.filter { it.de !in remis }
    }
}
