package ne.cleanmasterpro.core

import java.io.File
import java.nio.file.Files

data class Options(
    val categories: Set<Categorie>,
    val seuilGros: Long,
    val approfondie: Boolean
)

data class Resultat(
    val approfondie: Boolean,
    val parCategorie: Map<Categorie, List<Element>>,
    val doublons: List<List<Element>>,
    val familles: Map<Famille, List<Element>>,
    val nombreFichiers: Int
) {
    /** Tous les éléments proposés, sans compter deux fois un même fichier ni l'exemplaire conservé. */
    val recuperable: Long
        get() = parCategorie.filterKeys { it != Categorie.VOLUMINEUX }.values.flatten()
            .distinctBy { it.chemin }.sumOf { it.taille }

    /** Le même résultat, privé des fichiers supprimés. */
    fun sans(chemins: Set<String>): Resultat {
        val groupes = doublons.map { g -> g.filter { it.chemin !in chemins } }.filter { it.size > 1 }
        val categories = parCategorie.mapValues { (c, v) ->
            if (c == Categorie.DOUBLONS) groupes.flatMap { it.drop(1) } else v.filter { it.chemin !in chemins }
        }.filterValues { it.isNotEmpty() }
        return copy(
            parCategorie = categories,
            doublons = groupes,
            familles = familles.mapValues { (_, v) -> v.filter { it.chemin !in chemins } }
        )
    }

    val preselection: Set<String>
        get() = parCategorie.filterKeys { it.sur }.values.flatten().map { it.chemin }.toSet()
}

class Analyseur(private val racine: File) {

    fun analyser(
        options: Options,
        maintenant: Long = System.currentTimeMillis(),
        controle: () -> Unit = {},
        progression: (String, Float?) -> Unit = { _, _ -> }
    ): Resultat {
        val trouves = Categorie.entries.associateWith { mutableListOf<Element>() }
        val familles = Famille.entries.associateWith { mutableListOf<Element>() }
        val personnels = mutableListOf<Element>()
        var nombre = 0

        val pile = ArrayDeque<File>()
        pile.add(racine)
        while (pile.isNotEmpty()) {
            controle()
            val dossier = pile.removeLast()
            val enfants = dossier.listFiles() ?: continue
            val relatifDossier = dossier.path.removePrefix(racine.path).trimStart('/')
            if (enfants.isEmpty() && relatifDossier.isNotEmpty() && dossierVideSupprimable(relatifDossier)) {
                trouves.getValue(Categorie.DOSSIERS_VIDES) += Element(dossier.path, 0, dossier.lastModified(), true)
            }
            for (f in enfants) {
                if (Files.isSymbolicLink(f.toPath())) continue
                if (f.isDirectory) {
                    if (!estDossierInterdit(racine, f)) pile.add(f)
                    continue
                }
                nombre++
                if (nombre % 200 == 0) progression("$nombre fichiers examinés", null)
                val e = Element(f.path, f.length(), f.lastModified())
                familles.getValue(famille(e.nom)) += e
                val relatif = f.path.removePrefix(racine.path).trimStart('/')
                val cats = categories(relatif, e.taille, e.modifie, maintenant, options.seuilGros)
                cats.forEach { trouves.getValue(it) += e }
                if (cats.none { it.sur } && !protege(e.chemin) && famille(e.nom) != Famille.AUTRES &&
                    (!relatif.startsWith("Android/") || relatif.startsWith("Android/media/"))
                ) personnels += e
            }
        }

        val doublons = if (options.approfondie && Categorie.DOUBLONS in options.categories) {
            Doublons.chercher(personnels, controle) { fait, total ->
                progression("Comparaison des contenus : $fait / $total", fait.toFloat() / total)
            }
        } else emptyList()
        trouves.getValue(Categorie.DOUBLONS) += doublons.flatMap { it.drop(1) }

        return Resultat(
            approfondie = options.approfondie,
            parCategorie = trouves
                .filter { it.key in options.categories && it.value.isNotEmpty() }
                .mapValues { (_, v) -> v.sortedByDescending { it.taille } },
            doublons = doublons,
            familles = familles.mapValues { (_, v) -> v.sortedByDescending { it.taille } },
            nombreFichiers = nombre
        )
    }
}
