package ne.cleanmasterpro.core

import java.io.File
import java.util.Locale

/** Règles de classement, sans dépendance Android (testables). */

enum class Famille(val titre: String) {
    IMAGES("Images"), VIDEOS("Vidéos"), AUDIO("Audio"), PDF("Documents PDF"),
    DOCUMENTS("Autres documents"), ZIP("Archives ZIP"), APK("Fichiers APK"), AUTRES("Autres fichiers")
}

/** [sur] : coché d'office, car la suppression ne touche aucun contenu personnel. */
enum class Categorie(val titre: String, val explication: String, val sur: Boolean) {
    TEMPORAIRES("Fichiers temporaires", "Fichiers .tmp, journaux et téléchargements interrompus de plus de 7 jours", true),
    RESIDUS("Fichiers résiduels", "Miniatures régénérables et traces laissées par d'autres systèmes", true),
    DOSSIERS_VIDES("Dossiers vides", "Dossiers qui ne contiennent rien", true),
    DOUBLONS("Fichiers en double", "Contenu strictement identique (empreinte SHA-256). Un exemplaire est toujours conservé", false),
    APK_ANCIENS("Anciens fichiers APK", "Installateurs de plus de 30 jours", false),
    TELECHARGEMENTS("Téléchargements oubliés", "Fichiers du dossier Download de plus de 90 jours", false),
    CAPTURES("Anciennes captures d'écran", "Captures de plus de 90 jours", false),
    VOLUMINEUX("Fichiers volumineux", "Vérifiez chaque fichier avant de cocher", false)
}

data class Element(
    val chemin: String,
    val taille: Long,
    val modifie: Long,
    val dossier: Boolean = false
) {
    val nom: String get() = chemin.substringAfterLast('/')
}

private const val JOUR = 86_400_000L

private val EXT = mapOf(
    Famille.IMAGES to setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp"),
    Famille.VIDEOS to setOf("mp4", "mkv", "avi", "mov", "3gp", "webm", "m4v"),
    Famille.AUDIO to setOf("mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "amr"),
    Famille.PDF to setOf("pdf"),
    Famille.DOCUMENTS to setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "txt", "csv", "rtf", "epub"),
    Famille.ZIP to setOf("zip", "rar", "7z", "tar", "gz"),
    Famille.APK to setOf("apk", "apks", "xapk")
)

fun extension(nom: String) = nom.substringAfterLast('.', "").lowercase(Locale.ROOT)

fun famille(nom: String): Famille {
    val e = extension(nom)
    return EXT.entries.firstOrNull { e in it.value }?.key ?: Famille.AUTRES
}

/** Fichiers à ne jamais proposer : sauvegardes de messageries et marqueurs système. */
fun protege(chemin: String): Boolean {
    val c = chemin.lowercase(Locale.ROOT)
    val nom = c.substringAfterLast('/')
    return nom == ".nomedia" || ".crypt" in nom ||
        (("whatsapp" in c || "telegram" in c) && ("/databases/" in c || "/backups/" in c))
}

/** Catégories d'un fichier (les doublons sont calculés à part). [relatif] part de la racine du stockage. */
fun categories(relatif: String, taille: Long, modifie: Long, maintenant: Long, seuilGros: Long): List<Categorie> {
    if (protege("/$relatif")) return emptyList()
    val chemin = "/" + relatif.lowercase(Locale.ROOT)
    val nom = chemin.substringAfterLast('/')
    val age = (maintenant - modifie) / JOUR
    val ext = extension(nom)
    val resultat = mutableListOf<Categorie>()

    if (ext in setOf("tmp", "temp") && age >= 1) resultat += Categorie.TEMPORAIRES
    else if (ext in setOf("log", "crdownload", "part", "partial") && age >= 7) resultat += Categorie.TEMPORAIRES

    if ("/.thumbnails/" in chemin || "/lost.dir/" in chemin || nom == "thumbs.db" || nom == ".ds_store")
        resultat += Categorie.RESIDUS

    if (resultat.isNotEmpty()) return resultat // un fichier inutile n'est listé qu'une fois

    if (famille(nom) == Famille.APK && age >= 30) resultat += Categorie.APK_ANCIENS
    else if (chemin.startsWith("/download/") && age >= 90) resultat += Categorie.TELECHARGEMENTS
    if ("/screenshots/" in chemin && famille(nom) == Famille.IMAGES && age >= 90) resultat += Categorie.CAPTURES
    if (taille >= seuilGros) resultat += Categorie.VOLUMINEUX
    return resultat
}

/** Un dossier vide n'est proposé que s'il n'est ni un dossier standard, ni dans Android/, ni caché. */
fun dossierVideSupprimable(relatif: String): Boolean {
    val parties = relatif.split('/')
    val standards = setOf(
        "Android", "DCIM", "Pictures", "Download", "Documents", "Movies", "Music", "Alarms",
        "Notifications", "Ringtones", "Podcasts", "Audiobooks", "Recordings"
    )
    if (parties.size == 1 && parties[0] in standards) return false
    if (parties[0] == "Android") return false
    if (parties.any { it.startsWith(".") }) return false
    return !(parties.size == 2 && parties[0] == "DCIM" && parties[1] == "Camera")
}

fun estDossierInterdit(racine: File, dossier: File): Boolean {
    val r = dossier.path.removePrefix(racine.path).trimStart('/')
    return r == "Android/data" || r == "Android/obb"
}
