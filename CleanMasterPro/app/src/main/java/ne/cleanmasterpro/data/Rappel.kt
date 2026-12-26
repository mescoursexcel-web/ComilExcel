package ne.cleanmasterpro.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import ne.cleanmasterpro.MainActivity
import ne.cleanmasterpro.R

/** Rappel hebdomadaire facultatif, avec l'espace libre réel au moment de l'envoi. */
class Rappel : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val gestion = getSystemService(NotificationManager::class.java)
        gestion.createNotificationChannel(
            NotificationChannel("rappel", "Rappel de stockage", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val ouvrir = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val libre = Formatter.formatFileSize(this, Appareil.etat(this).libre)
        gestion.notify(
            1,
            android.app.Notification.Builder(this, "rappel")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Vérifiez votre stockage")
                .setContentText("$libre disponibles sur votre téléphone.")
                .setContentIntent(ouvrir)
                .setAutoCancel(true)
                .build()
        )
        return false
    }

    override fun onStopJob(params: JobParameters?) = false

    companion object {
        fun programmer(c: Context, actif: Boolean) {
            val jobs = c.getSystemService(JobScheduler::class.java)
            if (!actif) jobs.cancel(1)
            else if (jobs.getPendingJob(1) == null) jobs.schedule(
                JobInfo.Builder(1, ComponentName(c, Rappel::class.java))
                    .setPeriodic(7L * 86_400_000)
                    .setPersisted(true)
                    .build()
            )
        }
    }
}
