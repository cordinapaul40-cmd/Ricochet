package app.ricochet

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.RemoteViews
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Cinq créneaux par jour, un par histoire. */
object Creneaux {
    private val debuts = listOf(0, 10, 13, 16, 19)
    fun index(c: Context, n: Int): Int = Math.floorMod(debuts.indexOfLast { LocalTime.now().hour >= it } + Memoire.decalage(c), n)
    fun prochain(): Long {
        val h = debuts.firstOrNull { it > LocalTime.now().hour }
        val quand = if (h != null) LocalDate.now().atTime(h, 0) else LocalDate.now().plusDays(1).atTime(0, 1)
        return quand.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
}

/** L'encart : une notification permanente, dessinée par le même moteur que l'appli. */
object Encart {
    private const val CANAL = "encart"
    private const val ID = 1
    const val MAJ = "app.ricochet.MAJ"
    const val SUIVANTE = "app.ricochet.SUIVANTE"
    const val GARDER = "app.ricochet.GARDER"

    fun actualiser(c: Context) {
        if (!Memoire.encart(c)) return
        programmer(c)
        if (c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val g = c.getSystemService(NotificationManager::class.java)
        g.createNotificationChannel(NotificationChannel(CANAL, "Encart de verrouillage", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "L’anecdote du moment, affichée sur l’écran de verrouillage"
            setSound(null, null); enableVibration(false); setShowBadge(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        g.notify(ID, notification(c))
    }

    fun retirer(c: Context) {
        c.getSystemService(NotificationManager::class.java).cancel(ID)
        c.getSystemService(AlarmManager::class.java).cancel(diffuser(c, MAJ))
    }

    private fun diffuser(c: Context, action: String, id: String? = null) = PendingIntent.getBroadcast(
        c, action.hashCode(), Intent(c, Veilleur::class.java).setAction(action).putExtra("id", id), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun programmer(c: Context) = c.getSystemService(AlarmManager::class.java)
        .setWindow(AlarmManager.RTC, Creneaux.prochain(), 10 * 60_000L, diffuser(c, MAJ))

    private fun notification(c: Context): Notification {
        val jour = Histoires.du(c); val i = Creneaux.index(c, jour.histoires.size); val h = jour.histoires[i]
        val ouvrir = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).putExtra("histoire", i)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val petit = RemoteViews(c.packageName, R.layout.encart_petit).apply {
            setImageViewBitmap(R.id.image, Dessin.cible(c, h, 168))
            setTextViewText(R.id.titre, h.titre); setTextViewText(R.id.texte, h.texte)
        }
        val grand = RemoteViews(c.packageName, R.layout.encart_grand).apply {
            setImageViewBitmap(R.id.image, Dessin.paysage(c, h, 1000, 470))
            setContentDescription(R.id.image, "${h.an}. ${h.titre}. ${h.texte}")
        }
        val garde = Memoire.estGardee(c, h.id); val icone = Icon.createWithResource(c, R.drawable.ic_notification)
        return Notification.Builder(c, CANAL)
            .setSmallIcon(R.drawable.ic_notification).setColor(h.palette.coeur)
            .setContentTitle("${h.an} : ${h.titre}").setContentText(h.texte)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(petit).setCustomBigContentView(grand)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_STATUS)
            .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setContentIntent(ouvrir)
            .addAction(Notification.Action.Builder(icone, "Suivante", diffuser(c, SUIVANTE)).build())
            .addAction(Notification.Action.Builder(icone, if (garde) "Gardée" else "Garder", diffuser(c, GARDER, h.id)).build())
            .build()
    }
}

/** Reçoit les créneaux, les boutons de l'encart et le redémarrage du téléphone. */
class Veilleur : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Encart.SUIVANTE -> Memoire.decaler(c)
            Encart.GARDER -> i.getStringExtra("id")?.let { Memoire.garder(c, it, !Memoire.estGardee(c, it)) }
        }
        Encart.actualiser(c)
    }
}

/** Les images fixes de l'encart. */
object Dessin {
    private val r = floatArrayOf(108f, 140f, 176f, 216f, 262f, 330f)

    private fun anneaux(c: Canvas, p: Palette, x: Float, y: Float, k: Float) {
        val q = Paint(Paint.ANTI_ALIAS_FLAG)
        for (j in 5 downTo 0) { q.color = p[j]; c.drawCircle(x, y, r[j] * k, q) }
    }

    private fun an(c: Context, t: Canvas, s: String, x: Float, y: Float, taille: Float) {
        val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Onde.titre(c); color = -1; textSize = taille; textAlign = Paint.Align.CENTER }
        t.drawText(s, x, y + taille * .36f, q)
    }

    fun cible(c: Context, h: Histoire, cote: Int): Bitmap = Bitmap.createBitmap(cote, cote, Bitmap.Config.ARGB_8888).also {
        val t = Canvas(it); val m = cote / 2f; val q = Paint(Paint.ANTI_ALIAS_FLAG)
        for (j in 4 downTo 0) { q.color = h.palette[j]; t.drawCircle(m, m, m * (.70f + .30f * j / 4), q) }
        an(c, t, h.an.toString(), m, m, cote * .17f)
    }

    /** Onde à gauche, texte à droite : la composition du matin. */
    fun paysage(c: Context, h: Histoire, l: Int, ht: Int): Bitmap = Bitmap.createBitmap(l, ht, Bitmap.Config.ARGB_8888).also {
        val t = Canvas(it); val p = h.palette; t.drawColor(p[6])
        val x = ht * .40f; val y = ht / 2f
        anneaux(t, p, x, y, ht * .40f / 112f); an(c, t, h.an.toString(), x, y, ht * .155f)
        val g = ht * 1.05f; val large = (l - g - ht * .09f).toInt()
        var corps = .092f; var titre: StaticLayout; var texte: StaticLayout
        do { // réduit un peu si le texte est long, pour ne jamais le couper
            titre = bloc(h.titre, Onde.titre(c), ht * corps, p.encre, large); texte = bloc(h.texte, Onde.normal(c), ht * corps * .94f, p.encre, large); corps -= .004f
        } while (titre.height + texte.height + ht * .05f > ht * .88f && corps > .06f)
        val haut = (ht - titre.height - texte.height - ht * .05f) / 2
        t.save(); t.translate(g, haut); titre.draw(t); t.translate(0f, titre.height + ht * .05f); texte.draw(t); t.restore()
    }

    fun bloc(s: String, f: android.graphics.Typeface, taille: Float, couleur: Int, large: Int, centre: Boolean = false): StaticLayout {
        val q = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = f; textSize = taille; color = couleur }
        return StaticLayout.Builder.obtain(s, 0, s.length, q, large).setLineSpacing(0f, 1.1f).setIncludePad(false)
            .setAlignment(if (centre) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED).build()
    }
}
