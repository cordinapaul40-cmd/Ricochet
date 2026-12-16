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
import kotlin.math.max
import kotlin.math.min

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
    const val REPONDRE = "app.ricochet.REPONDRE"
    const val GARDER = "app.ricochet.GARDER"

    fun actualiser(c: Context) {
        if (!Memoire.encart(c)) return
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
    }

    /** Met à jour l'encart et les widgets, puis prévoit le prochain créneau si l'un d'eux est utilisé. */
    fun toutActualiser(c: Context) {
        actualiser(c); val poses = Widgets.actualiser(c)
        if (poses || Memoire.encart(c)) programmer(c) else c.getSystemService(AlarmManager::class.java).cancel(diffuser(c, MAJ))
    }

    fun diffuser(c: Context, action: String, id: String? = null, an: Int = 0) = PendingIntent.getBroadcast(
        c, action.hashCode(), Intent(c, Veilleur::class.java).setAction(action).putExtra("id", id).putExtra("an", an), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun ouvrir(c: Context, histoire: Int, ecran: String? = null): PendingIntent = PendingIntent.getActivity(
        c, if (ecran == null) histoire + 1 else 100, Intent(c, MainActivity::class.java).putExtra("histoire", histoire).putExtra("ecran", ecran)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun programmer(c: Context) = c.getSystemService(AlarmManager::class.java)
        .setWindow(AlarmManager.RTC, Creneaux.prochain(), 10 * 60_000L, diffuser(c, MAJ))

    private fun notification(c: Context): Notification {
        val jour = Histoires.du(c); val i = Creneaux.index(c, jour.histoires.size); val h = jour.histoires[i]
        val ouvrir = ouvrir(c, i)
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
            Encart.REPONDRE + "0", Encart.REPONDRE + "1" -> i.getStringExtra("id")?.let { Memoire.repondre(c, it, i.getIntExtra("an", 0)) }
            Encart.GARDER -> i.getStringExtra("id")?.let { Memoire.garder(c, it, !Memoire.estGardee(c, it)) }
        }
        Encart.toutActualiser(c)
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

    /** Deux blocs empilés, réduits ensemble jusqu'à tenir dans la hauteur. */
    private fun empiler(c: Context, t: Canvas, un: String, deux: String?, encre: Int, x: Float, y: Float, l: Float, h: Float, taille: Float, centre: Boolean = false, milieu: Boolean = false) {
        var k = taille; var a: StaticLayout; var b: StaticLayout?
        do {
            a = bloc(un, Onde.titre(c), k, encre, l.toInt(), centre); b = deux?.let { bloc(it, Onde.normal(c), k * .98f, encre, l.toInt(), centre) }
            k *= .95f
        } while ((a.height + (b?.height ?: 0) + k * .5f > h || motCoupe(un, a)) && k > taille * .5f)
        val total = a.height + (b?.let { it.height + k * .5f } ?: 0f)
        if (b != null && total > h) { b = null } // plutôt que de couper une phrase
        val haut = a.height + (b?.let { it.height + k * .5f } ?: 0f)
        t.save(); t.translate(x, y + if (milieu) (h - haut) / 2 else 0f); a.draw(t)
        b?.let { t.translate(0f, a.height + k * .5f); it.draw(t) }; t.restore()
    }

    private fun motCoupe(s: String, l: StaticLayout) = (0 until l.lineCount - 1).any { i -> val f = l.getLineEnd(i); f in 1 until s.length && s[f - 1].isLetter() && s[f].isLetter() }

    private fun toile(l: Int, h: Int, f: (Canvas) -> Unit): Bitmap = Bitmap.createBitmap(max(1, l), max(1, h), Bitmap.Config.ARGB_8888).also { f(Canvas(it)) }

    fun ronde(c: Context, h: Histoire, l: Int, ht: Int) = toile(l, ht) { t ->
        val m = min(l, ht) / 2f; val q = Paint(Paint.ANTI_ALIAS_FLAG)
        for (j in 4 downTo 0) { q.color = h.palette[j]; t.drawCircle(l / 2f, ht / 2f, m * (.63f + .37f * j / 4), q) }
        an(c, t, h.an.toString(), l / 2f, ht / 2f, m * .28f)
    }

    fun quart(c: Context, h: Histoire, l: Int, ht: Int) = toile(l, ht) { t ->
        val p = h.palette; val m = min(l, ht).toFloat(); t.drawColor(p[6])
        val x = l - m * .10f; val y = ht - m * .10f; anneaux(t, p, x, y, m * .46f / 108f)
        an(c, t, h.an.toString(), l - m * .27f, ht - m * .21f, m * .115f)
        empiler(c, t, h.titre, null, p.encre, m * .11f, m * .11f, l - m * .2f, ht * .40f, m * .105f)
    }

    fun large(c: Context, h: Histoire, l: Int, ht: Int) = toile(l, ht) { t ->
        val p = h.palette; val m = min(ht.toFloat(), l * .5f); t.drawColor(p[6])
        val x = l - m * .50f; val y = ht / 2f; anneaux(t, p, x, y, m * .40f / 108f); an(c, t, h.an.toString(), x, y, m * .155f)
        empiler(c, t, h.titre, h.texte, p.encre, m * .13f, ht * .09f, l - m * 1.13f, ht * .82f, m * .108f, milieu = true)
    }

    fun question(c: Context, q: Question, l: Int, ht: Int, bas: Int) = toile(l, ht) { t ->
        val p = q.histoire.palette; t.drawColor(p[5]); val g = Paint(Paint.ANTI_ALIAS_FLAG); val y = ht - bas * .55f
        for ((j, k) in listOf(4 to .80f, 3 to .64f)) { g.color = p[j]; t.drawCircle(l * .26f, y, ht * k, g); t.drawCircle(l * .74f, y, ht * k, g) }
        empiler(c, t, q.texte, null, p.encre, l * .07f, ht * .08f, l * .86f, ht - bas - ht * .10f, ht * .115f, centre = true, milieu = true)
    }

    fun collection(c: Context, hs: List<Histoire>, l: Int, ht: Int) = toile(l, ht) { t ->
        t.drawColor(-1); val q = Paint(Paint.ANTI_ALIAS_FLAG); val r = min(ht * .38f, l / 5f * .42f)
        for (i in 0 until 5) {
            val x = l * (i + .5f) / 5.15f + l * .0146f; val h = hs.getOrNull(i)
            if (h == null) { q.color = 0xFFE3E6F0.toInt(); t.drawCircle(x, ht / 2f, r * .62f, q); continue }
            for (j in 5 downTo 0) { q.color = h.palette[j]; t.drawCircle(x, ht / 2f, r * (.64f + .36f * j / 5), q) }
            an(c, t, h.an.toString(), x, ht / 2f, r * .30f)
        }
    }

    fun bloc(s: String, f: android.graphics.Typeface, taille: Float, couleur: Int, large: Int, centre: Boolean = false): StaticLayout {
        val q = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = f; textSize = taille; color = couleur }
        return StaticLayout.Builder.obtain(s, 0, s.length, q, large).setLineSpacing(0f, 1.1f).setIncludePad(false)
            .setAlignment(if (centre) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setBreakStrategy(LineBreaker.BREAK_STRATEGY_BALANCED).build()
    }
}
