package ne.compilexcel.engine

import java.time.LocalDate

/** Types de colonnes disponibles dans un modèle (cahier des charges §6). */
enum class ColumnType(val label: String) {
    NOMPROPRE("Nompropre"),
    DATE("Date (jj/mm/aaaa)"),
    TEXTE("Texte"),
    ENTIER("Nombre entier"),
    DECIMAL("Nombre décimal"),
    MONTANT("Montant"),
    TELEPHONE("Téléphone"),
    MATRICULE("Matricule / Identifiant"),
    MATRICULE_AGENT("Matricule ou code d'agent (permanent / contractuel)"),
    LISTE("Liste déroulante"),
    BOOLEEN("Booléen (Oui/Non)");

    companion object {
        fun fromName(name: String): ColumnType = entries.firstOrNull { it.name == name } ?: TEXTE
    }
}

/** Définition d'une colonne de modèle. */
data class ColumnDef(
    val name: String,
    val type: ColumnType = ColumnType.TEXTE,
    val required: Boolean = false,
    val duplicateKey: Boolean = false,
    /** Valeurs autorisées. Une entrée peut porter des équivalences : « Mathématiques = Maths, Math ». */
    val listValues: List<String> = emptyList(),
    /** Remplissage automatique quand la cellule est vide ou la colonne absente du fichier. */
    val auto: AutoFill = AutoFill.AUCUN,
    /** Colonne du modèle servant au calcul (matricule pour le statut, nom pour le sexe). */
    val autoFrom: String? = null,
    /** Liste partagée utilisée à la place de [listValues] (ex. « ETABLISSEMENTS »). */
    val listRef: String? = null,
) {
    /** Forme retenue de chaque valeur, sans les équivalences. */
    val listCanonical: List<String> get() = listValues.map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }
}

/** Colonnes calculées (remplies d'office). */
enum class AutoFill(val label: String, val needsSource: Boolean) {
    AUCUN("Aucun", false),
    STATUT_AGENT("Statut d'après le matricule (Permanent / Contractuel)", true),
    SEXE_TITRE("Sexe d'après le titre (Mme → F, M. → M)", true),
    NOM_FICHIER("D'après le nom du fichier source", false),
    STATUT_ETABLISSEMENT("Statut de l'établissement (Public / Privé)", true);

    companion object {
        fun fromName(n: String?) = entries.firstOrNull { it.name == n } ?: AUCUN
    }
}

/** Valeur brute lue dans un fichier source. */
sealed interface RawValue {
    data object Empty : RawValue
    data class Text(val value: String) : RawValue
    data class Number(val value: Double) : RawValue
    data class DateValue(val value: LocalDate) : RawValue
    data class Bool(val value: Boolean) : RawValue

    fun isBlank(): Boolean = this is Empty || (this is Text && value.isBlank())

    /** Représentation textuelle pour les rapports et la détection des en-têtes. */
    fun display(): String = when (this) {
        Empty -> ""
        is Text -> value
        is Number -> formatNumber(value)
        is DateValue -> DateFormats.format(value)
        is Bool -> if (value) "Oui" else "Non"
    }

    companion object {
        fun formatNumber(d: Double): String =
            if (d == Math.floor(d) && !d.isInfinite() && Math.abs(d) < 1e15) d.toLong().toString()
            else d.toString()
    }
}

/** Ligne d'un fichier source, avec son numéro de ligne d'origine (1 = première ligne Excel). */
data class SourceRow(val lineNumber: Int, val cells: List<RawValue>)

/** Tableau extrait d'un fichier : en-têtes détectés + lignes de données. */
data class SourceTable(
    val sheetName: String,
    val headerLine: Int,
    val headers: List<String>,
    val rows: List<SourceRow>,
    /** Textes des lignes situées au-dessus des en-têtes (titre, « Établissement : … »), une entrée par ligne. */
    val preamble: List<String> = emptyList(),
) {
    fun cell(row: SourceRow, index: Int): RawValue = row.cells.getOrElse(index) { RawValue.Empty }
}

/** Valeur après conversion selon le type de colonne. */
sealed interface TypedValue {
    data object Empty : TypedValue
    data class Text(val value: String) : TypedValue
    data class Number(val value: Double) : TypedValue
    data class DateValue(val value: LocalDate) : TypedValue

    fun display(): String = when (this) {
        Empty -> ""
        is Text -> value
        is Number -> RawValue.formatNumber(value)
        is DateValue -> DateFormats.format(value)
    }
}

/** Catégories d'anomalies (cahier des charges §10). */
enum class AnomalyKind(val label: String) {
    DATE_INVALIDE("Date invalide"),
    DATE_AMBIGUE("Date ambiguë"),
    DATE_CORRIGEE("Date corrigée automatiquement"),
    OBLIGATOIRE_MANQUANTE("Colonne obligatoire manquante"),
    VALEUR_VIDE("Valeur vide"),
    FORMAT_INCORRECT("Format incorrect"),
    DOUBLON_POTENTIEL("Doublon potentiel"),
    COLONNE_NON_RECONNUE("Colonne non reconnue"),
    COLONNE_ABSENTE("Colonne absente"),
    ERREUR_LECTURE("Erreur de lecture"),
    LIGNE_HORS_TABLEAU("Ligne hors tableau ignorée"),
}

data class Anomaly(
    val fileName: String,
    val lineNumber: Int?,
    val column: String?,
    val value: String?,
    val kind: AnomalyKind,
    val message: String,
    val suggestion: String? = null,
)

class ReadException(message: String, cause: Throwable? = null) : Exception(message, cause)
