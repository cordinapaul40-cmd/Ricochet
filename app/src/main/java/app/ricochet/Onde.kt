package app.ricochet

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

fun borne(x: Float, a: Float = 0f, b: Float = 1f) = if (x < a) a else if (x > b) b else x
fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun sortie(t: Float) = 1 - (1 - t).pow(3)
private fun doux(t: Float) = if (t < .5f) 4 * t * t * t else 1 - (-2 * t + 2).pow(3) / 2
private fun rebond(t: Float, k: Float) = 1 + (k + 1) * (t - 1).pow(3) + k * (t - 1).pow(2)

class Cible(val label: String, val palette: Palette)
class Cellule(val label: String, val palette: Palette, val gardee: Boolean, val x: Float, val y: Float, val r: Float)

sealed class Passage(val duree: Float, val fin: () -> Unit) { var t = 0f }
class Saut(val sens: Int, val de: Cible, val vers: Cible, val impact: () -> Unit, fin: () -> Unit) : Passage(1.15f, fin) { var touche = false }
class Jaillir(val x: Float, val y: Float, val vers: Cible, val dessous: (Canvas) -> Unit, fin: () -> Unit) : Passage(.95f, fin)
class Refermer(val de: Cible, val x: Float, val y: Float, val dessous: (Canvas) -> Unit, fin: () -> Unit) : Passage(.75f, fin)

/**
 * Le moteur des ondes. Tout est exprimé sur une largeur de 390 unités :
 * l'appelant met le Canvas à l'échelle. Il sert à l'écran, au fond d'écran et aux images de l'encart.
 */
class Onde(contexte: Context, var cibles: List<Cible>, var cy: Float = 250f, private val k: Float = 1f) {
    private val rayons = floatArrayOf(108f, 140f, 176f, 216f, 262f, 330f, 1400f)
    private val peinture = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trait = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val texte = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = titre(contexte); textAlign = Paint.Align.CENTER; color = -1
    }
    private val chemin = Path()
    private val pts = FloatArray(80)

    val cx = 195f
    var hauteur = 900f
    var p = 0f; var v = 0f; var but = 0
    var glisse = false
    var base: Cible? = null
    var passage: Passage? = null
    var grille = 0f; private var grilleBut = 0f; private var grilleVitesse = 1f
    private var grilleFin: (() -> Unit)? = null
    var cellules: List<Cellule> = emptyList(); var active = 0; var choisie = -1
    var elan = 0f
    var immobile = false
    private var phase = 0f
    private var ampl = 0f

    val repos get() = !glisse && passage == null && v == 0f && p == but.toFloat() && elan < .004f && grille == grilleBut

    fun commencer(x: Passage) { passage = x; if (immobile) x.t = 1f }
    fun versGrille(cible: Float, duree: Float, fin: () -> Unit) { grilleBut = cible; grilleVitesse = 1 / duree; grilleFin = fin; if (immobile) grille = cible }
    fun courant(): Int = Math.floorMod(p.roundToInt(), cibles.size)

    fun avancer(dt: Float) {
        phase += dt * (1.1f + min(6f, abs(v) * 3) + elan * 9)
        elan *= exp(-dt * 4.2f); if (elan < .004f) elan = 0f
        ressort(dt)
        ampl = if (immobile) 0f else .0025f + min(.045f, abs(v) * .011f) + elan * .05f
        if (grille != grilleBut) {
            val d = dt * grilleVitesse
            grille = if (grille < grilleBut) min(grilleBut, grille + d) else max(grilleBut, grille - d)
        }
        if (grille == grilleBut) grilleFin?.let { grilleFin = null; it() }
        passage?.let {
            it.t += dt / it.duree
            if (it is Saut && !it.touche && it.t >= .56f) { it.touche = true; elan = .9f; it.impact() }
            if (it.t >= 1f) { passage = null; it.fin() }
        }
    }

    private fun ressort(dt: Float) {
        if (glisse) return
        if (immobile) { p = but.toFloat(); v = 0f; return }
        val n = max(1, ceil(dt / .008f).toInt()); val h = dt / n
        repeat(n) { v += (-92f * (p - but) - 15.5f * v) * h; p += v * h }
        if (abs(p - but) < .0006f && abs(v) < .004f) { p = but.toFloat(); v = 0f }
    }

    private fun forme(c: Canvas, x: Float, y: Float, r: Float, a: Float, s: Float) {
        if (r <= 0f) return
        if (r > 700f || a < .0006f) { c.drawCircle(x, y, r, peinture); return }
        val n = 40
        for (i in 0 until n) {
            val t = i / n.toFloat() * 6.28318f
            val w = r * (1 + a * (sin(3 * t + phase + s * .9f) + .7f * sin(5 * t - phase * 1.4f + s * 1.7f) + .5f * sin(2 * t + phase * .7f - s)))
            pts[2 * i] = x + cos(t) * w; pts[2 * i + 1] = y + sin(t) * w
        }
        chemin.rewind()
        chemin.moveTo((pts[2 * n - 2] + pts[0]) / 2, (pts[2 * n - 1] + pts[1]) / 2)
        for (i in 0 until n) {
            val j = (i + 1) % n
            chemin.quadTo(pts[2 * i], pts[2 * i + 1], (pts[2 * i] + pts[2 * j]) / 2, (pts[2 * i + 1] + pts[2 * j + 1]) / 2)
        }
        chemin.close(); c.drawPath(chemin, peinture)
    }

    private fun ecrire(c: Canvas, s: String, x: Float, y: Float, taille: Float, alpha: Float, couleur: Int = -1) {
        if (alpha <= .01f || taille < 2f) return
        texte.textSize = taille; texte.color = couleur; texte.alpha = (borne(alpha) * 255).toInt()
        c.drawText(s, x, y + taille * .36f, texte)
    }

    private inline fun groupe(c: Canvas, g: Palette, x: Float, y: Float, alpha: Float, label: String, taille: Float, f: (Int) -> Float) {
        for (j in 6 downTo 0) {
            val r = rayons[j] * k * f(j)
            if (r < .5f) continue
            peinture.color = g[j]; forme(c, x, y, r, ampl * (1.1f - j * .1f), j.toFloat())
        }
        ecrire(c, label, x, y, 44f * k * taille, alpha)
    }

    fun dessiner(c: Canvas) {
        when (val s = passage) {
            is Saut -> saut(c, s)
            is Jaillir -> {
                s.dessous(c); val t = borne(s.t)
                val f = { j: Int -> if (j > 5) borne(t * 1.35f).pow(1.7f) else rebond(borne(t * 1.35f - j * .05f), 1.5f) }
                groupe(c, s.vers.palette, mix(s.x, cx, sortie(t)), mix(s.y, cy, sortie(t)), borne(t * 3 - .6f), s.vers.label, f(0), f)
            }
            is Refermer -> {
                s.dessous(c); val g = 1 - doux(borne(s.t))
                groupe(c, s.de.palette, mix(s.x, cx, g), mix(s.y, cy, g), g * g, s.de.label, g) { j ->
                    borne(g - (1 - g) * j * .02f).pow(if (j > 5) 2.4f else 1.25f)
                }
            }
            null -> when {
                grille > 0f -> collection(c)
                base != null -> calme(c, base!!)
                elan > .02f && !glisse && p == but.toFloat() -> calme(c, cibles[courant()])
                else -> tunnel(c)
            }
        }
    }

    fun calme(c: Canvas, b: Cible) = groupe(c, b.palette, cx, cy, 1f, b.label, 1f) { j -> 1 + elan * .10f * sin(phase * 2.2f - j * .75f) }

    private fun tunnel(c: Canvas) {
        val n = cibles.size; val i = floor(p + 1e-5f).toInt(); val t = borne(p - i)
        val a = cibles[Math.floorMod(i, n)]; val b = cibles[Math.floorMod(i + 1, n)]; val w = borne(v, -6f, 6f)
        val f = { j: Int -> exp(2.6f * borne(t - if (t > 0) w * .011f * j else 0f).pow(1.2f)) }
        groupe(c, a.palette, cx, cy, 1 - borne(t * 3.2f), a.label, f(0), f)
        if (t > 0f) {
            val g = { j: Int -> borne(t - if (t < 1) w * .012f * j else 0f).pow(2.3f) }
            groupe(c, b.palette, cx, cy, borne((t - .45f) * 5), entre(a, b, sortie(borne((t - .5f) / .46f))), g(0), g)
        }
    }

    private fun entre(a: Cible, b: Cible, t: Float): String {
        val x = a.label.toIntOrNull() ?: return b.label; val y = b.label.toIntOrNull() ?: return b.label
        return mix(x.toFloat(), y.toFloat(), t).roundToInt().toString()
    }

    /** La bille saute, la caméra la suit, l'onde naît à l'impact. */
    private fun saut(c: Canvas, s: Saut) {
        val t = borne(s.t); val d = 430f * s.sens; val f = borne(t / .56f); val u = borne((t - .56f) / .44f); val cam = d * doux(f)
        groupe(c, s.de.palette, cx - cam, cy, 1 - borne(f * 2.4f), s.de.label, 1f) { j -> 1 + .05f * sin(borne(f * 3 - j * .12f) * 3.14159f) }
        val bx = { q: Float -> cx + d * q - cam }; val by = { q: Float -> cy - 156 * 4 * q * (1 - q) }
        if (f < 1 || u < .3f) {
            trait.color = s.vers.palette.coeur; trait.alpha = (230 * (1 - borne(u / .3f))).toInt()
            for (i in 0..34) { val q = i / 34f; if (q < f) c.drawCircle(bx(q), by(q), 2.4f, trait) }
        }
        if (f < 1) {
            val e = abs(1 - 2 * f); val r = 25 * min(1f, f * 9)
            c.save(); c.translate(bx(f), by(f))
            c.rotate(Math.toDegrees(atan2(-156f * 4 * (1 - 2 * f), 430f).toDouble()).toFloat() * s.sens)
            c.scale(1 + .32f * e, 1 - .22f * e)
            trait.color = -1; c.drawCircle(0f, 0f, r + 6, trait)
            trait.color = s.vers.palette.coeur; c.drawCircle(0f, 0f, r, trait); c.restore()
        }
        if (u > 0) {
            val g = { j: Int -> if (j > 5) max(.02f, borne(u * 1.5f).pow(1.5f)) else max(.18f * (1 - u), rebond(borne(u * 1.35f - j * .055f), 2.1f)) }
            groupe(c, s.vers.palette, cx, cy, borne(u * 5), entre(s.de, s.vers, sortie(borne(u * 1.5f))), g(0), g)
        }
    }

    /** La grande onde rétrécit et prend sa place parmi les autres. */
    fun collection(c: Canvas) {
        val q = borne(grille); peinture.color = 0xFFF4F6FC.toInt(); c.drawRect(0f, 0f, 390f, hauteur, peinture)
        val a = cellules.getOrNull(active) ?: return
        cellules.forEachIndexed { i, l ->
            if (i == active && q < 1) return@forEachIndexed
            val loin = hypot(l.x - a.x, l.y - a.y) / 400
            petite(c, l, if (q >= 1) 1f else rebond(borne((q - .42f - loin * .22f) * 2.9f), 1.8f), i == choisie)
        }
        if (q < 1) {
            val e = doux(q); val x = mix(cx, a.x, e); val y = mix(cy, a.y, e); val vus = if (a.gardee) 5 else 0
            for (j in 6 downTo 0) {
                if (j > vus && e > .97f) continue
                val m = a.r * (if (a.gardee) .56f + .44f * min(j, 5) / 5 else .62f)
                peinture.color = a.palette[j]
                forme(c, x, y, exp(mix(ln(rayons[j]), ln(m), e)), ampl * 1.5f, j.toFloat())
            }
            ecrire(c, a.label, x, y, mix(44f, a.r * .25f, e), 1f)
        }
    }

    private fun petite(c: Canvas, l: Cellule, s: Float, choix: Boolean) {
        if (s <= 0f) return
        val r = l.r * s
        if (!l.gardee) {
            peinture.color = 0xFFE3E6F0.toInt(); forme(c, l.x, l.y, r * .62f, ampl, 1f)
            ecrire(c, l.label, l.x, l.y, r * .27f, 1f, 0xFF4A4F6A.toInt()); return
        }
        for (j in 5 downTo 0) {
            peinture.color = l.palette[j]
            val w = if (choix) 1 + .07f * sin(phase * 5 - j * .8f) * min(1f, elan * 3) else 1f
            forme(c, l.x, l.y, r * (.56f + .44f * j / 5) * w, ampl * 1.4f, j + l.x)
        }
        ecrire(c, l.label, l.x, l.y, r * .25f, 1f)
    }

    companion object {
        private var t: Typeface? = null; private var n: Typeface? = null; private var g: Typeface? = null
        fun titre(c: Context): Typeface = t ?: c.applicationContext.resources.getFont(R.font.unbounded_bold).also { t = it }
        fun normal(c: Context): Typeface = n ?: c.applicationContext.resources.getFont(R.font.figtree_regular).also { n = it }
        fun gras(c: Context): Typeface = g ?: c.applicationContext.resources.getFont(R.font.figtree_semibold).also { g = it }
    }
}
