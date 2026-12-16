package ne.quranwarsh.audio

/**
 * Récitateurs en riwaya Warsh ‘an Nafi‘ publiés par mp3quran.net (API v3, rewaya = Warsh, 114 sourates).
 * Une sourate = un fichier complet. Le minutage verset par verset vient de l'API « ayat_timing »,
 * en numérotation Warsh (vérifiée dans l'application pour chaque sourate avant usage).
 *
 * Les fichiers verset par verset d'EveryAyah ne sont pas utilisés : leur découpage suit la numérotation Hafs
 * (286 versets pour Al-Baqarah au lieu de 285), ce qui associerait un mauvais passage au texte Warsh.
 */
data class Recitateur(
    val id: Int,            // identifiant du moshaf mp3quran (paramètre « read » du minutage)
    val nom: String,
    val nomAr: String,
    val serveur: String,
) {
    fun url(sourate: Int) = serveur + "%03d.mp3".format(sourate)
    fun urlMinutage(sourate: Int) = "https://mp3quran.net/api/v3/ayat_timing?surah=$sourate&read=$id"
}

object Recitateurs {
    val tous = listOf(
        Recitateur(120, "Mahmoud Khalil Al-Hussary", "محمود خليل الحصري", "https://cdn.mp3quran.net/audio/mahmoud-husary/r3/"),
        Recitateur(14, "Yassine Al-Jazairi", "ياسين الجزائري", "https://cdn.mp3quran.net/audio/yassen-jazairi/r1/"),
        Recitateur(52, "Abdulbasit Abdussamad", "عبد الباسط عبد الصمد", "https://cdn.mp3quran.net/audio/abdulbasit-abdulsamad/r2/"),
        Recitateur(178, "Ibrahim Al-Dossari", "إبراهيم الدوسري", "https://cdn.mp3quran.net/audio/ibrahim-dosari/r1/"),
        Recitateur(80, "Omar Al-Qazabri", "عمر القزابري", "https://cdn.mp3quran.net/audio/omar-kazabri/r1/"),
        Recitateur(16, "Al-Ayoun Al-Kouchi", "العيون الكوشي", "https://cdn.mp3quran.net/audio/laayoun-kouchi/r1/"),
        Recitateur(134, "Mohammed Saayed", "محمد سايد", "https://cdn.mp3quran.net/audio/muhammad-saayed/r1/"),
        Recitateur(27, "Rachid Belalia", "رشيد بلعالية", "https://cdn.mp3quran.net/audio/rachid-belalia/r1/"),
        Recitateur(10920, "Abdelmoujib Benkirane", "عبد المجيب بنكيران", "https://cdn.mp3quran.net/audio/abdelmoujib-benkirane/r1/"),
        Recitateur(10926, "Mustapha Gharbi", "مصطفى الغربي", "https://cdn.mp3quran.net/audio/mustapha-gharbi/r1/"),
    )

    fun parId(id: Int) = tous.firstOrNull { it.id == id } ?: tous.first()
}
