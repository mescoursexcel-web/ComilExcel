package ne.cleanmasterpro.data

import android.app.AppOpsManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Process
import android.os.storage.StorageManager

data class Appli(
    val paquet: String,
    val nom: String,
    /** null sans l'accès aux données d'utilisation. */
    val taille: Long?,
    val cache: Long?,
    val derniere: Long?,
    val duree7j: Long,
    val installee: Long
)

object Applications {
    fun accesUsage(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Applications installées par l'utilisateur ou visibles dans le lanceur. À appeler hors du fil principal. */
    fun lister(c: Context): List<Appli> {
        val pm = c.packageManager
        val acces = accesUsage(c)
        val maintenant = System.currentTimeMillis()
        val usages = c.getSystemService(UsageStatsManager::class.java)
        val longue = if (acces) usages.queryAndAggregateUsageStats(maintenant - 180L * 86_400_000, maintenant) else emptyMap()
        val courte = if (acces) usages.queryAndAggregateUsageStats(maintenant - 7L * 86_400_000, maintenant) else emptyMap()
        val stats = c.getSystemService(StorageStatsManager::class.java)

        return pm.getInstalledApplications(0)
            .filter {
                it.packageName != c.packageName &&
                    (it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || pm.getLaunchIntentForPackage(it.packageName) != null)
            }
            .map { a ->
                val s = if (!acces) null else try {
                    stats.queryStatsForPackage(StorageManager.UUID_DEFAULT, a.packageName, Process.myUserHandle())
                } catch (_: Exception) {
                    null
                }
                val installee = try {
                    pm.getPackageInfo(a.packageName, 0).firstInstallTime
                } catch (_: Exception) {
                    0L
                }
                Appli(
                    a.packageName,
                    pm.getApplicationLabel(a).toString(),
                    s?.let { it.appBytes + it.dataBytes },
                    s?.cacheBytes,
                    longue[a.packageName]?.lastTimeUsed?.takeIf { it > 0 },
                    courte[a.packageName]?.totalTimeInForeground ?: 0,
                    installee
                )
            }
    }
}
