package ne.compilexcel.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ne.compilexcel.CompilExcelApp
import ne.compilexcel.MainActivity
import ne.compilexcel.R
import java.util.concurrent.TimeUnit

/** Vérifie régulièrement les dossiers surveillés et signale les nouveaux fichiers Excel (sans les importer). */
class FolderWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = (applicationContext as CompilExcelApp).repo
        // Seuls les fichiers qui correspondent à un modèle sont signalés
        val docs = runCatching { repo.scanFolders().filter { it.template != null } }.getOrElse { return Result.success() }
        if (docs.isNotEmpty()) notify(applicationContext, docs.size)
        return Result.success()
    }

    companion object {
        private const val CHANNEL = "nouveaux_fichiers"
        private const val WORK = "surveillance_dossiers"

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<FolderWatchWorker>(1, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun notify(context: Context, count: Int) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Nouveaux fichiers Excel", NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("$count nouveau(x) fichier(s) à compiler")
                .setContentText("Ils correspondent à vos modèles. Touchez pour les importer.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(1, n) }
        }
    }
}
