package app.ricochet

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import java.time.LocalDate
import kotlin.math.abs

/** Une date à retrouver, tirée des histoires des dix derniers jours. */
class Question(val histoire: Histoire, val choix: List<Int>, val reponse: Int?) {
    val texte: String = when (reponse) {
        null -> "${histoire.titre} : en quelle année ?"
        histoire.an -> "Exact ! ${histoire.titre}, en ${histoire.an}"
        else -> "C’était en ${histoire.an} : ${histoire.titre}"
    }

    companion object {
        fun duMoment(c: Context): Question {
            // la veille et avant : les histoires du jour sont déjà affichées partout
            val jours = Histoires.parus(c, LocalDate.now().minusDays(1), 10).ifEmpty { listOf(Histoires.du(c).cle) }
            val h = jours.flatMap { Histoires.jour(c, it).histoires }
            val n = LocalDate.now().toEpochDay() * 5 + Creneaux.index(c, 5)
            val x = h[Math.floorMod(n * 7, h.size.toLong()).toInt()]
            val g = abs(x.id.hashCode()) // toujours la même fausse date pour la même histoire
            val ecart = listOf(8, 13, 19, 27, 36, 48)[g % 6]
            val faux = if (g / 6 % 2 == 0 && x.an + ecart <= LocalDate.now().year) x.an + ecart else x.an - ecart
            return Question(x, if (g / 12 % 2 == 0) listOf(x.an, faux) else listOf(faux, x.an), Memoire.reponse(c, x.id))
        }
    }
}

class Modele(val nom: String, val classe: Class<out AppWidgetProvider>, val l: Int, val h: Int, val vue: (Context, Int, Int) -> RemoteViews)

object Widgets {
    val modeles = listOf(
        Modele("Onde ronde", WidgetRonde::class.java, 165, 165) { c, l, h -> image(c, l, h, R.layout.widget_rond, 2, Dessin::ronde) },
        Modele("Coin d’onde", WidgetQuart::class.java, 165, 165) { c, l, h -> image(c, l, h, R.layout.widget_image, 1, Dessin::quart) },
        Modele("Histoire", WidgetLarge::class.java, 350, 165) { c, l, h -> image(c, l, h, R.layout.widget_image, 0, Dessin::large) },
        Modele("Question", WidgetEnigme::class.java, 350, 165, ::question),
        Modele("Mes ondes", WidgetCollection::class.java, 350, 80, ::collection),
    )

    private fun px(c: Context, dp: Int) = (dp * c.resources.displayMetrics.density).toInt()

    private fun image(c: Context, l: Int, h: Int, mise: Int, decalage: Int, dessin: (Context, Histoire, Int, Int) -> Bitmap): RemoteViews {
        val hs = Histoires.du(c).histoires; val i = (Creneaux.index(c, hs.size) + decalage) % hs.size; val x = hs[i]
        return RemoteViews(c.packageName, mise).apply {
            setImageViewBitmap(R.id.image, dessin(c, x, l, h))
            setContentDescription(R.id.image, "${x.an}. ${x.titre}. ${x.texte}")
            setOnClickPendingIntent(android.R.id.background, Encart.ouvrir(c, i))
        }
    }

    private fun question(c: Context, l: Int, h: Int): RemoteViews {
        val q = Question.duMoment(c); val p = q.histoire.palette
        return RemoteViews(c.packageName, R.layout.widget_question).apply {
            setImageViewBitmap(R.id.image, Dessin.question(c, q, l, h, px(c, 64))); setContentDescription(R.id.image, q.texte)
            listOf(R.id.choix0, R.id.choix1).forEachIndexed { i, v ->
                val an = q.choix[i]; val juste = an == q.histoire.an; val fini = q.reponse != null
                setTextViewText(v, an.toString())
                setColorStateList(v, "setBackgroundTintList", ColorStateList.valueOf(if (fini && !juste) p[6] else p.coeur))
                setTextColor(v, if (fini && !juste) p.encre else -1)
                setContentDescription(v, if (!fini) "Répondre $an" else if (juste) "$an, bonne réponse" else "$an, mauvaise réponse")
                if (fini) setOnClickPendingIntent(v, Encart.ouvrir(c, 0)) else setOnClickPendingIntent(v, Encart.diffuser(c, Encart.REPONDRE + i, q.histoire.id, an))
            }
            setOnClickPendingIntent(R.id.image, Encart.ouvrir(c, 0))
        }
    }

    private fun collection(c: Context, l: Int, h: Int): RemoteViews {
        val hs = Memoire.gardees(c).asReversed().mapNotNull { Histoires.parId(c, it) }.take(5)
        return RemoteViews(c.packageName, R.layout.widget_image).apply {
            setImageViewBitmap(R.id.image, Dessin.collection(c, hs, l, h))
            setContentDescription(R.id.image, if (hs.isEmpty()) "Aucune histoire gardée" else "Histoires gardées : " + hs.joinToString { "${it.an}, ${it.titre}" })
            setOnClickPendingIntent(android.R.id.background, Encart.ouvrir(c, 0, "ondes"))
        }
    }

    /** Redessine tous les widgets posés. Renvoie vrai s'il y en a. */
    fun actualiser(c: Context): Boolean {
        val g = c.getSystemService(AppWidgetManager::class.java) ?: return false
        var n = 0
        for (m in modeles) for (id in g.getAppWidgetIds(ComponentName(c, m.classe))) {
            n++
            val o = g.getAppWidgetOptions(id)
            val l = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: m.l
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: m.h
            g.updateAppWidget(id, m.vue(c, px(c, l), px(c, h)))
        }
        return n > 0
    }

    /** Donne au sélecteur de widgets de vrais aperçus (Android 15 et plus), une fois par version. */
    fun apercus(c: Context) {
        if (Build.VERSION.SDK_INT < 35) return
        val app = c.applicationContext; val v = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
        val p = app.getSharedPreferences("apercus", Context.MODE_PRIVATE)
        if (p.getLong("version", 0) == v) return
        Thread {
            try {
                val g = app.getSystemService(AppWidgetManager::class.java)
                val ok = modeles.map { g.setWidgetPreview(ComponentName(app, it.classe), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN or AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD, it.vue(app, px(app, it.l), px(app, it.h))) }
                if (ok.all { it }) p.edit().putLong("version", v).apply()
            } catch (_: Exception) { /* l'aperçu par défaut reste en place */ }
        }.start()
    }
}

abstract class WidgetRicochet : AppWidgetProvider() {
    override fun onUpdate(c: Context, g: AppWidgetManager, ids: IntArray) = Encart.toutActualiser(c)
    override fun onAppWidgetOptionsChanged(c: Context, g: AppWidgetManager, id: Int, o: Bundle) = Encart.toutActualiser(c)
    override fun onDisabled(c: Context) = Encart.toutActualiser(c)
}
class WidgetRonde : WidgetRicochet()
class WidgetQuart : WidgetRicochet()
class WidgetLarge : WidgetRicochet()
class WidgetEnigme : WidgetRicochet()
class WidgetCollection : WidgetRicochet()
