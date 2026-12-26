package ne.cleanmasterpro.data

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.app.usage.StorageStatsManager
import android.os.storage.StorageManager

data class Etat(
    val total: Long = 0,
    val libre: Long = 0,
    val ramTotale: Long = 0,
    val ramLibre: Long = 0,
    val ramFaible: Boolean = false,
    val temperature: Float? = null,
    val batterie: Int? = null
) {
    val utilise get() = total - libre

    /** Constats tirés uniquement des mesures ci-dessus. */
    val alertes: List<String>
        get() = buildList {
            if (total > 0 && libre * 10 < total) add("Stockage presque plein (moins de 10 % libres)")
            if (ramFaible) add("Android signale une mémoire vive faible")
            if ((temperature ?: 0f) >= 42f) add("Batterie chaude : laissez le téléphone au repos, à l'ombre")
        }
}

object Appareil {
    fun etat(c: Context): Etat {
        // Capacité annoncée par Android (celle des paramètres) ; StatFs en secours.
        val (total, libre) = try {
            val s = c.getSystemService(StorageStatsManager::class.java)
            s.getTotalBytes(StorageManager.UUID_DEFAULT) to s.getFreeBytes(StorageManager.UUID_DEFAULT)
        } catch (_: Exception) {
            val f = StatFs(Environment.getDataDirectory().path)
            f.totalBytes to f.availableBytes
        }
        val memoire = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(memoire)
        val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val niveau = b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val echelle = b?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return Etat(
            total, libre, memoire.totalMem, memoire.availMem, memoire.lowMemory,
            if (t > 0) t / 10f else null,
            if (niveau >= 0 && echelle > 0) niveau * 100 / echelle else null
        )
    }

    fun accesAutorise(c: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}
