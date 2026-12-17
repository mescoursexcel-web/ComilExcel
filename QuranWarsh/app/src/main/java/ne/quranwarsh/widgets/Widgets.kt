package ne.quranwarsh.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Bundle
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.res.ResourcesCompat
import ne.quranwarsh.MainActivity
import ne.quranwarsh.R
import ne.quranwarsh.data.Carnet
import ne.quranwarsh.data.IntegriteCoran
import ne.quranwarsh.data.StockReglages
import java.io.File
import java.time.LocalDate
import kotlin.random.Random

/** Demandes d'ouverture transmises à l'application par les widgets. */
object Ouverture {
    const val EXTRA = "ne.quranwarsh.OUVRIR"
    const val REPRENDRE = "reprendre"
    const val HIFZ = "hifz"
    const val VERSET = "verset"           // + EXTRA_SOURATE, EXTRA_VERSET
    const val EXTRA_SOURATE = "ne.quranwarsh.SOURATE"
    const val EXTRA_VERSET = "ne.quranwarsh.VERSET"

    fun intention(ctx: Context, quoi: String, code: Int, sourate: Int = 0, verset: Int = 0): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).apply {
            action = "ne.quranwarsh.WIDGET.$quoi"
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA, quoi); putExtra(EXTRA_SOURATE, sourate); putExtra(EXTRA_VERSET, verset)
        }
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

/** Lecture rapide dans la base du Coran déjà installée (vérifiée à chaque ouverture de l'application). */
private object Base {
    fun ouvrir(ctx: Context): SQLiteDatabase? {
        val f = File(ctx.noBackupFilesDir, "quran_warsh_v${IntegriteCoran.VERSION_BASE}.db")
        if (!f.exists()) return null
        return try { SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY) } catch (e: Exception) { null }
    }

    data class InfoSourate(val nomAr: String, val nomLat: String)

    fun sourate(db: SQLiteDatabase, n: Int): InfoSourate? =
        db.rawQuery("SELECT nom_ar, nom_lat FROM sourates WHERE numero=?", arrayOf("$n")).use { c ->
            if (c.moveToFirst()) InfoSourate(c.getString(0), c.getString(1)) else null
        }

    /** Même verset du jour que la carte de l'accueil (même tirage, même liste de versets). */
    fun versetDuJour(db: SQLiteDatabase): Triple<Int, Int, String>? {
        val ids = ArrayList<Int>()
        db.rawQuery("SELECT id FROM versets WHERE length(texte) BETWEEN 45 AND 230 ORDER BY id", null).use { c ->
            while (c.moveToNext()) ids += c.getInt(0)
        }
        if (ids.isEmpty()) return null
        val id = ids[Random(LocalDate.now().toEpochDay()).nextInt(ids.size)]
        return db.rawQuery("SELECT sourate, verset, texte FROM versets WHERE id=?", arrayOf("$id")).use { c ->
            if (c.moveToFirst()) Triple(c.getInt(0), c.getInt(1), c.getString(2)) else null
        }
    }
}

object Widgets {
    /** Met à jour tous les widgets placés sur l'écran d'accueil. */
    fun actualiser(ctx: Context, vararg seulement: Class<out AppWidgetProvider>) {
        val am = AppWidgetManager.getInstance(ctx)
        val classes = if (seulement.isEmpty()) listOf(WidgetReprendre::class.java, WidgetVerset::class.java, WidgetHifz::class.java) else seulement.toList()
        classes.forEach { cls ->
            val ids = am.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isNotEmpty()) ctx.sendBroadcast(Intent(ctx, cls).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            })
        }
    }

    /**
     * Dessine le texte coranique avec la police officielle Warsh dans une image :
     * les widgets ne peuvent pas utiliser directement une police de l'application.
     */
    fun imageCoran(ctx: Context, texte: String, largeurDp: Int, hauteurMaxDp: Int, couleur: Int): Bitmap {
        val d = ctx.resources.displayMetrics.density
        val largeur = (largeurDp * d).toInt().coerceIn(200, 1400)
        val hauteurMax = (hauteurMaxDp * d).toInt().coerceAtLeast(80)
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            typeface = ResourcesCompat.getFont(ctx, R.font.warsh)
            color = couleur
        }
        var taille = 22f
        var layout: StaticLayout
        while (true) {
            paint.textSize = taille * d
            layout = StaticLayout.Builder.obtain(texte, 0, texte.length, paint, largeur)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .setLineSpacing(0f, 1.25f)
                .setIncludePad(true)
                .build()
            if (layout.height <= hauteurMax || taille <= 13f) break
            taille -= 1f
        }
        val h = layout.height.coerceAtMost(hauteurMax).coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(largeur, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.TRANSPARENT)
        layout.draw(canvas)
        return bmp
    }

    fun largeurDp(am: AppWidgetManager, id: Int, defaut: Int): Int {
        val o: Bundle = am.getAppWidgetOptions(id)
        return o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).takeIf { it > 0 }
            ?: o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: defaut
    }

    fun hauteurDp(am: AppWidgetManager, id: Int, defaut: Int): Int {
        val o: Bundle = am.getAppWidgetOptions(id)
        return o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).takeIf { it > 0 } ?: defaut
    }
}

/** Widget « Reprendre la lecture » : dernière sourate / page, ouverture directe. */
class WidgetReprendre : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, am: AppWidgetManager, ids: IntArray) {
        val r = StockReglages(ctx).lire()
        val db = Base.ouvrir(ctx)
        val s = db?.let { Base.sourate(it, r.derniereSourate) }
        db?.close()
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.widget_reprendre)
            if (r.dernierMode.isEmpty() || s == null) {
                v.setTextViewText(R.id.w_titre, "Commencer la lecture")
                v.setTextViewText(R.id.w_sourate, "Al-Fâtiha")
                v.setTextViewText(R.id.w_detail, "Page 1")
                v.setTextViewText(R.id.w_arabe, s?.nomAr ?: "")
            } else {
                v.setTextViewText(R.id.w_titre, "Reprendre ma lecture")
                v.setTextViewText(R.id.w_sourate, "${r.derniereSourate}. ${s.nomLat}")
                v.setTextViewText(R.id.w_detail,
                    if (r.dernierMode == "mushaf") "Mushaf · page ${r.dernierePage}" else "Verset ${r.dernierVerset} · page ${r.dernierePage}")
                v.setTextViewText(R.id.w_arabe, s.nomAr)
            }
            v.setOnClickPendingIntent(R.id.w_racine, Ouverture.intention(ctx, Ouverture.REPRENDRE, 101))
            am.updateAppWidget(id, v)
        }
    }
}

/** Widget « Verset du jour » : le même verset que l'accueil, dessiné avec la police Warsh. */
class WidgetVerset : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, am: AppWidgetManager, ids: IntArray) {
        val db = Base.ouvrir(ctx)
        val vj = db?.let { Base.versetDuJour(it) }
        val s = if (db != null && vj != null) Base.sourate(db, vj.first) else null
        db?.close()
        ids.forEach { id -> am.updateAppWidget(id, vue(ctx, am, id, vj, s)) }
    }

    override fun onAppWidgetOptionsChanged(ctx: Context, am: AppWidgetManager, id: Int, newOptions: Bundle) {
        onUpdate(ctx, am, intArrayOf(id))
    }

    private fun vue(ctx: Context, am: AppWidgetManager, id: Int, vj: Triple<Int, Int, String>?, s: Base.InfoSourate?): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_verset)
        if (vj == null) {
            v.setTextViewText(R.id.w_reference, "Ouvrez l'application une première fois")
            v.setViewVisibility(R.id.w_image, View.GONE)
            v.setOnClickPendingIntent(R.id.w_racine, Ouverture.intention(ctx, Ouverture.REPRENDRE, 201))
            return v
        }
        val (sourate, verset, texte) = vj
        val largeur = Widgets.largeurDp(am, id, 300) - 32
        val hauteur = Widgets.hauteurDp(am, id, 150) - 48
        v.setImageViewBitmap(R.id.w_image, Widgets.imageCoran(ctx, texte, largeur, hauteur.coerceAtLeast(60), 0xFFFBF7EC.toInt()))
        v.setViewVisibility(R.id.w_image, View.VISIBLE)
        v.setTextViewText(R.id.w_reference, "${s?.nomLat ?: ""} $sourate:$verset")
        v.setOnClickPendingIntent(R.id.w_racine, Ouverture.intention(ctx, Ouverture.VERSET, 202, sourate, verset))
        return v
    }
}

/** Widget « Mémorisation » : versets à réviser aujourd'hui et versets appris. */
class WidgetHifz : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, am: AppWidgetManager, ids: IntArray) {
        val appris = try { Carnet(ctx).use { it.hifz() } } catch (e: Exception) { emptyList() }
        val auj = LocalDate.now().toEpochDay()
        val dus = appris.count { it.prochaine <= auj }
        ids.forEach { id ->
            val v = RemoteViews(ctx.packageName, R.layout.widget_hifz)
            v.setTextViewText(R.id.w_dus, if (appris.isEmpty()) "Commencez à mémoriser" else if (dus == 0) "Révisions à jour" else "$dus versets à réviser")
            v.setTextViewText(R.id.w_appris, "${appris.size} versets appris sur 6214")
            v.setOnClickPendingIntent(R.id.w_racine, Ouverture.intention(ctx, Ouverture.HIFZ, 301))
            am.updateAppWidget(id, v)
        }
    }
}
