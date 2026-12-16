package app.ricochet

import android.service.wallpaper.WallpaperService
import android.text.StaticLayout
import android.view.Choreographer
import android.view.SurfaceHolder
import kotlin.math.abs

/** Le fond d'écran : l'onde du moment s'anime quand l'écran s'allume, puis s'arrête pour économiser la batterie. */
class FondVivant : WallpaperService() {
    override fun onCreateEngine(): Engine = Moteur()

    private inner class Moteur : Engine(), Choreographer.FrameCallback {
        private var jour = Histoires.du(this@FondVivant)
        private var cle = jour.cle
        private val onde = Onde(this@FondVivant, cibles(), cy = 470f, k = 1.12f)
        private var titres = listOf<StaticLayout>(); private var textes = listOf<StaticLayout>()
        private var visible = false; private var dernier = 0L; private var tourne = false
        private var l = 0; private var h = 0

        private fun cibles() = jour.histoires.map { Cible(it.an.toString(), it.palette) }

        private fun mettreEnPage() {
            titres = jour.histoires.map { Dessin.bloc(it.titre, Onde.titre(this@FondVivant), 21f, it.palette.encre, 338, true) }
            textes = jour.histoires.map { Dessin.bloc(it.texte, Onde.normal(this@FondVivant), 16.5f, it.palette.encre, 330, true) }
        }

        override fun onSurfaceChanged(s: SurfaceHolder, f: Int, w: Int, ht: Int) {
            super.onSurfaceChanged(s, f, w, ht); l = w; h = ht
            onde.hauteur = ht / (w / 390f); onde.cy = onde.hauteur * .53f; mettreEnPage(); dessiner()
        }
        override fun onSurfaceRedrawNeeded(s: SurfaceHolder) { super.onSurfaceRedrawNeeded(s); dessiner() }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (!v) { arreter(); return }
            val j = Histoires.du(this@FondVivant)
            if (j.cle != cle) { jour = j; cle = j.cle; onde.cibles = cibles(); onde.p = 0f; onde.but = 0; mettreEnPage() }
            val n = jour.histoires.size; val vise = Creneaux.index(this@FondVivant, n)
            onde.but += Math.floorMod(vise - Math.floorMod(onde.but, n), n) // l'onde plonge jusqu'à l'histoire du moment
            onde.elan = 1.1f; lancer()
        }
        override fun onSurfaceDestroyed(s: SurfaceHolder) { visible = false; arreter(); super.onSurfaceDestroyed(s) }
        override fun onDestroy() { arreter(); super.onDestroy() }

        private fun lancer() { if (!tourne) { tourne = true; dernier = System.nanoTime(); Choreographer.getInstance().postFrameCallback(this) } }
        private fun arreter() { tourne = false; Choreographer.getInstance().removeFrameCallback(this) }

        override fun doFrame(t: Long) {
            if (!visible || !tourne) return
            val m = System.nanoTime(); onde.avancer(((m - dernier) / 1e9f).coerceIn(0f, .034f)); dernier = m
            dessiner()
            if (onde.repos) tourne = false else Choreographer.getInstance().postFrameCallback(this)
        }

        private fun dessiner() {
            if (l == 0 || titres.isEmpty()) return
            val s = surfaceHolder; val c = try { s.lockHardwareCanvas() } catch (_: Exception) { null } ?: return
            try {
                val u = l / 390f; c.save(); c.scale(u, u); onde.dessiner(c)
                val i = onde.courant(); val d = onde.p - Math.round(onde.p); val a = borne(1 - abs(d) * 2.6f)
                titres[i].paint.alpha = (a * 255).toInt(); textes[i].paint.alpha = (a * 255).toInt()
                c.translate(26f, onde.cy + 226f + d * 110); titres[i].draw(c)
                c.translate(4f, titres[i].height + 8f); textes[i].draw(c); c.restore()
            } finally { s.unlockCanvasAndPost(c) }
        }
    }
}
