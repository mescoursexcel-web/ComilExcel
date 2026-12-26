package ne.cleanmasterpro.core

/** Photos qui se ressemblent (rafales, copies recompressées) par empreinte visuelle de 64 bits. */
object Similaires {
    /** [gris] : image réduite à 9 × 8 niveaux de gris, ligne par ligne. */
    fun empreinte(gris: IntArray): Long {
        require(gris.size == 72)
        var h = 0L
        var bit = 0
        for (y in 0 until 8) for (x in 0 until 8) {
            if (gris[y * 9 + x] > gris[y * 9 + x + 1]) h = h or (1L shl bit)
            bit++
        }
        return h
    }

    /** Chaque image est comparée à la première du groupe, pour éviter les rapprochements en chaîne. */
    fun grouper(images: List<Pair<Element, Long>>, ecartMax: Int = 5, controle: () -> Unit = {}): List<List<Element>> {
        // Une image uniforme donne une empreinte nulle, qui ne prouve aucune ressemblance.
        val utiles = images.filter { it.second != 0L }.sortedByDescending { it.first.taille }
        val pris = BooleanArray(utiles.size)
        val groupes = mutableListOf<List<Element>>()
        for (i in utiles.indices) {
            if (pris[i]) continue
            controle()
            val groupe = mutableListOf(utiles[i].first)
            for (j in i + 1 until utiles.size) {
                if (!pris[j] && java.lang.Long.bitCount(utiles[i].second xor utiles[j].second) <= ecartMax) {
                    pris[j] = true
                    groupe += utiles[j].first
                }
            }
            if (groupe.size > 1) groupes += groupe // la plus lourde en tête
        }
        return groupes
    }
}
