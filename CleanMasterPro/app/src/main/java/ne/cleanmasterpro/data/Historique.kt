package ne.cleanmasterpro.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "historique")
data class Entree(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val nettoyage: Boolean,
    /** Nettoyage : octets libérés. Analyse : octets récupérables. */
    val octets: Long,
    val fichiers: Int,
    val details: String,
    val utilise: Long,
    val total: Long
)

@Dao
interface HistoriqueDao {
    @Query("SELECT * FROM historique ORDER BY date DESC")
    fun tout(): Flow<List<Entree>>

    @Insert
    suspend fun ajouter(entree: Entree)

    @Query("DELETE FROM historique")
    suspend fun vider()
}

@Database(entities = [Entree::class], version = 1, exportSchema = false)
abstract class Base : RoomDatabase() {
    abstract fun historique(): HistoriqueDao

    companion object {
        fun ouvrir(contexte: Context): Base =
            Room.databaseBuilder(contexte, Base::class.java, "cleanmaster.db").build()
    }
}
