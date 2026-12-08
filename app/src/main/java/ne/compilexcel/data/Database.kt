package ne.compilexcel.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import ne.compilexcel.engine.ColumnDef
import ne.compilexcel.engine.ColumnType
import ne.compilexcel.engine.AutoFill
import org.json.JSONArray
import org.json.JSONObject

/** Provenance d'un fichier (cahier des charges §4). */
enum class FileSource(val label: String) {
    WHATSAPP("WhatsApp"), TELEGRAM("Telegram"), GMAIL("Gmail"), BLUETOOTH("Bluetooth"),
    INTERNE("Mémoire interne"), CARTE_SD("Carte SD"), TELECHARGEMENTS("Téléchargements"),
    DRIVE("Google Drive"), AUTRE("Autre application");

    companion object {
        fun of(name: String?) = entries.firstOrNull { it.name == name } ?: AUTRE

        /** Devine la provenance à partir de l'application qui a partagé le fichier. */
        fun fromPackage(pkg: String?): FileSource = when {
            pkg == null -> AUTRE
            pkg.startsWith("com.whatsapp") -> WHATSAPP
            pkg.startsWith("org.telegram") || pkg.contains("telegram") -> TELEGRAM
            pkg == "com.google.android.gm" -> GMAIL
            pkg.contains("bluetooth") -> BLUETOOTH
            pkg == "com.google.android.apps.docs" -> DRIVE
            else -> AUTRE
        }
    }
}

enum class FileStatus(val label: String) { EN_ATTENTE("En attente"), COMPILE("Compilé"), ERREUR("Erreur de lecture") }

@Entity(tableName = "files", indices = [Index(value = ["sha256"], unique = true)])
data class ImportedFile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val displayName: String,
    val source: String,
    val importedAt: Long,
    val sizeBytes: Long,
    val rowCount: Int,
    val sha256: String,
    /** Copie privée dans l'application : l'original n'est jamais modifié. */
    val storedPath: String,
    val status: String = FileStatus.EN_ATTENTE.name,
    val templateId: Long? = null,
    val error: String? = null,
)

@Entity(tableName = "templates")
data class TemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val columnsJson: String,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val columns: List<ColumnDef> get() = Json.columnsFrom(columnsJson)
}

/** Correspondance mémorisée : un en-tête de fichier (normalisé) → une colonne du modèle. */
@Entity(tableName = "mappings", indices = [Index(value = ["templateId", "sourceKey"], unique = true)])
data class MappingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long,
    val sourceKey: String,
    val sourceHeader: String,
    val targetColumn: String,
    val updatedAt: Long,
)

@Entity(tableName = "compilations")
data class CompilationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val templateId: Long?,
    val templateName: String,
    val columnsJson: String,
    val createdAt: Long,
    val version: Int,
    val fileCount: Int,
    val fileIdsJson: String,
    val rowCount: Int,
    val duplicateCount: Int,
    val anomalyCount: Int,
    /** Fichier .xlsx interne contenant le tableau compilé. */
    val dataPath: String,
    /** Fichier .xlsx interne contenant le rapport d'anomalies. */
    val anomaliesPath: String,
    /** Identifiant commun à toutes les versions d'une même compilation (id de la version 1). */
    val groupId: Long = 0,
    /** Ce qui a produit cette version : « Compilation initiale », « Ajout de 2 fichier(s) »… */
    val label: String = "",
)

/** Historique des opérations. */
@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val at: Long,
    val action: String,
    val detail: String,
)

/** Référentiel des établissements, avec leurs abréviations (« CES Diori Hamani » = « CES DH »). */
@Entity(tableName = "establishments")
data class EstablishmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Autres écritures, séparées par des virgules. */
    val aliases: String = "",
    /** « Public » ou « Privé » (vide si non renseigné). */
    @ColumnInfo(defaultValue = "") val status: String = "",
) {
    /** Forme utilisée par les listes du modèle : « Nom = alias1, alias2 ». */
    fun asListEntry(): String = if (aliases.isBlank()) name else "$name = $aliases"
}

/** Dossier surveillé (WhatsApp Documents, Téléchargements…), autorisé par l'utilisateur. */
@Entity(tableName = "watched_folders")
data class WatchedFolder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val label: String,
    val source: String,
    val favorite: Boolean = false,
    /** Modèle attendu dans ce dossier (null : tous les modèles). */
    val templateId: Long? = null,
    /** Seuls les fichiers modifiés à partir de cette date sont proposés (0 : pas de limite). */
    @ColumnInfo(defaultValue = "0") val sinceMillis: Long = 0,
)

/** Documents déjà vus dans un dossier surveillé (pour ne proposer que les nouveaux). */
@Entity(tableName = "seen_documents")
data class SeenDocument(@PrimaryKey val key: String, val at: Long)

data class DashboardStats(
    val files: Int,
    val templates: Int,
    val compilations: Int,
    val pending: Int,
    val compiledRows: Int,
    val anomalies: Int,
    val lastCompilation: Long?,
)

@Dao
interface AppDao {
    // Fichiers
    @Query("SELECT * FROM files ORDER BY importedAt DESC") fun files(): Flow<List<ImportedFile>>
    @Query("SELECT * FROM files WHERE id = :id") suspend fun file(id: Long): ImportedFile?
    @Query("SELECT * FROM files WHERE sha256 = :hash LIMIT 1") suspend fun fileByHash(hash: String): ImportedFile?
    @Insert suspend fun insertFile(f: ImportedFile): Long
    @Update suspend fun updateFile(f: ImportedFile)
    @Query("DELETE FROM files WHERE id IN (:ids)") suspend fun deleteFiles(ids: List<Long>)

    // Modèles
    @Query("SELECT * FROM templates ORDER BY name COLLATE NOCASE") fun templates(): Flow<List<TemplateEntity>>
    @Query("SELECT * FROM templates") suspend fun templatesNow(): List<TemplateEntity>
    @Query("SELECT * FROM templates WHERE id = :id") suspend fun template(id: Long): TemplateEntity?
    @Insert suspend fun insertTemplate(t: TemplateEntity): Long
    @Update suspend fun updateTemplate(t: TemplateEntity)
    @Query("DELETE FROM templates WHERE id = :id") suspend fun deleteTemplate(id: Long)

    // Correspondances
    @Query("SELECT * FROM mappings WHERE templateId = :templateId ORDER BY targetColumn") fun mappings(templateId: Long): Flow<List<MappingEntity>>
    @Query("SELECT * FROM mappings WHERE templateId = :templateId") suspend fun mappingsNow(templateId: Long): List<MappingEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertMapping(m: MappingEntity)
    @Query("DELETE FROM mappings WHERE id = :id") suspend fun deleteMapping(id: Long)
    @Query("DELETE FROM mappings WHERE templateId = :templateId") suspend fun deleteMappingsOf(templateId: Long)
    @Query("UPDATE mappings SET targetColumn = :newName WHERE templateId = :templateId AND targetColumn = :oldName")
    suspend fun renameMappingTarget(templateId: Long, oldName: String, newName: String)

    // Compilations : la liste ne montre que la dernière version de chaque compilation
    @Query("SELECT * FROM compilations c WHERE c.id = (SELECT MAX(id) FROM compilations WHERE groupId = c.groupId) ORDER BY createdAt DESC")
    fun compilations(): Flow<List<CompilationEntity>>
    @Query("SELECT * FROM compilations WHERE groupId = :groupId ORDER BY version DESC") fun versions(groupId: Long): Flow<List<CompilationEntity>>
    @Query("SELECT * FROM compilations WHERE groupId = :groupId ORDER BY version DESC") suspend fun versionsNow(groupId: Long): List<CompilationEntity>
    @Query("SELECT * FROM compilations c WHERE c.id = (SELECT MAX(id) FROM compilations WHERE groupId = c.groupId) ORDER BY createdAt DESC")
    suspend fun latestCompilationsNow(): List<CompilationEntity>
    @Update suspend fun updateCompilation(c: CompilationEntity)
    @Query("UPDATE compilations SET name = :name WHERE groupId = :groupId") suspend fun renameGroup(groupId: Long, name: String)
    @Query("UPDATE compilations SET name = :name WHERE id = :id") suspend fun renameCompilation(id: Long, name: String)
    @Query("DELETE FROM compilations WHERE groupId = :groupId") suspend fun deleteGroup(groupId: Long)

    // Historique
    @Insert suspend fun log(h: HistoryEntity)
    @Query("SELECT * FROM history ORDER BY at DESC LIMIT 500") fun history(): Flow<List<HistoryEntity>>
    @Query("DELETE FROM history") suspend fun clearHistory()

    // Établissements
    @Query("SELECT * FROM establishments ORDER BY name COLLATE NOCASE") fun establishments(): Flow<List<EstablishmentEntity>>
    @Query("SELECT * FROM establishments ORDER BY name COLLATE NOCASE") suspend fun establishmentsNow(): List<EstablishmentEntity>
    @Insert suspend fun insertEstablishment(e: EstablishmentEntity): Long
    @Update suspend fun updateEstablishment(e: EstablishmentEntity)
    @Query("DELETE FROM establishments WHERE id IN (:ids)") suspend fun deleteEstablishments(ids: List<Long>)

    // Dossiers surveillés
    @Query("SELECT * FROM watched_folders ORDER BY label") fun folders(): Flow<List<WatchedFolder>>
    @Query("SELECT * FROM watched_folders") suspend fun foldersNow(): List<WatchedFolder>
    @Insert suspend fun insertFolder(f: WatchedFolder): Long
    @Update suspend fun updateFolder(f: WatchedFolder)
    @Query("DELETE FROM watched_folders WHERE id = :id") suspend fun deleteFolder(id: Long)
    @Query("SELECT COUNT(*) FROM seen_documents WHERE `key` = :key") suspend fun seen(key: String): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun markSeen(d: SeenDocument)
    @Query("SELECT * FROM compilations WHERE id = :id") suspend fun compilation(id: Long): CompilationEntity?
    @Insert suspend fun insertCompilation(c: CompilationEntity): Long
    @Query("DELETE FROM compilations WHERE id = :id") suspend fun deleteCompilation(id: Long)

    @Query(
        """SELECT (SELECT COUNT(*) FROM files) AS files,
                  (SELECT COUNT(*) FROM templates) AS templates,
                  (SELECT COUNT(DISTINCT groupId) FROM compilations) AS compilations,
                  (SELECT COUNT(*) FROM files WHERE status = 'EN_ATTENTE') AS pending,
                  (SELECT COALESCE(SUM(rowCount), 0) FROM compilations c WHERE c.id = (SELECT MAX(id) FROM compilations WHERE groupId = c.groupId)) AS compiledRows,
                  (SELECT COALESCE(SUM(anomalyCount), 0) FROM compilations c WHERE c.id = (SELECT MAX(id) FROM compilations WHERE groupId = c.groupId)) AS anomalies,
                  (SELECT MAX(createdAt) FROM compilations) AS lastCompilation"""
    )
    fun stats(): Flow<DashboardStats>
}

@Database(
    entities = [ImportedFile::class, TemplateEntity::class, MappingEntity::class, CompilationEntity::class,
        HistoryEntity::class, EstablishmentEntity::class, WatchedFolder::class, SeenDocument::class],
    version = 4, exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): AppDao

    companion object {
        fun create(context: Context): AppDatabase =
            // La version 1 n'a jamais pu être mise à jour sans désinstaller (signature) : pas de données à migrer.
            Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigrationFrom(1)
                .build()

        /** v3 : statut Public / Privé des établissements. Les données existantes sont conservées. */
        /** v4 : modèle attendu et date de départ par dossier surveillé. */
        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE watched_folders ADD COLUMN templateId INTEGER")
                db.execSQL("ALTER TABLE watched_folders ADD COLUMN sinceMillis INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE establishments ADD COLUMN status TEXT NOT NULL DEFAULT ''")
            }
        }

        const val DB_NAME = "compilexcel.db"
    }
}

/** Sérialisation JSON des colonnes de modèle (org.json fourni par Android). */
object Json {
    fun columnsTo(cols: List<ColumnDef>): String = JSONArray().apply {
        cols.forEach { c ->
            put(JSONObject().apply {
                put("name", c.name); put("type", c.type.name); put("required", c.required)
                put("duplicateKey", c.duplicateKey); put("listValues", JSONArray(c.listValues))
                put("auto", c.auto.name); c.autoFrom?.let { put("autoFrom", it) }; c.listRef?.let { put("listRef", it) }
            })
        }
    }.toString()

    fun columnsFrom(json: String): List<ColumnDef> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val lv = o.optJSONArray("listValues")
            ColumnDef(
                name = o.getString("name"),
                type = ColumnType.fromName(o.optString("type")),
                required = o.optBoolean("required"),
                duplicateKey = o.optBoolean("duplicateKey"),
                listValues = if (lv == null) emptyList() else (0 until lv.length()).map { lv.getString(it) },
                auto = AutoFill.fromName(o.optString("auto")),
                autoFrom = o.optString("autoFrom").ifEmpty { null },
                listRef = o.optString("listRef").ifEmpty { null },
            )
        }
    }

    fun longsTo(ids: List<Long>): String = JSONArray(ids).toString()
    fun longsFrom(json: String): List<Long> = JSONArray(json).let { a -> (0 until a.length()).map { a.getLong(it) } }
}
