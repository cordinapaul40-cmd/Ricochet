package app.ricochet

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt

/** Affiche le moteur et le fait suivre le doigt. Ne redessine que s'il y a du mouvement. */
@SuppressLint("ViewConstructor")
class OndeView(c: Context, val onde: Onde) : View(c) {
    var image: () -> Unit = {}
    var glissable: () -> Boolean = { false }
    var toucher: (Float, Float) -> Unit = { _, _ -> }
    val u get() = width / 390f
    private var dernier = 0L; private var y0 = 0f; private var p0 = 0f
    private var bouge = false
    private var vitesse: VelocityTracker? = null

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun reveiller() { if (dernier == 0L) { dernier = System.nanoTime(); postInvalidateOnAnimation() } }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) { onde.hauteur = h / (w / 390f) }

    override fun onDraw(canvas: Canvas) {
        if (dernier != 0L) {
            val t = System.nanoTime(); onde.avancer(((t - dernier) / 1e9f).coerceIn(0f, .034f)); dernier = t
            image()
        }
        canvas.save(); canvas.scale(u, u); onde.dessiner(canvas); canvas.restore()
        if (onde.repos) dernier = 0L else postInvalidateOnAnimation()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                y0 = e.y; p0 = onde.p; bouge = false
                vitesse = VelocityTracker.obtain().also { it.addMovement(e) }
            }
            MotionEvent.ACTION_MOVE -> {
                vitesse?.addMovement(e)
                if (!bouge && abs(e.y - y0) > 8 * resources.displayMetrics.density && glissable()) { bouge = true; y0 = e.y; onde.glisse = true; reveiller() }
                if (bouge) {
                    vitesse?.computeCurrentVelocity(1000)
                    onde.p = p0 + (y0 - e.y) / u / 330; onde.v = -(vitesse?.yVelocity ?: 0f) / u / 330
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (bouge) {
                    val r = p0.roundToInt(); val vise = onde.p + onde.v * .14f
                    onde.but = (vise + if (vise > r) .22f else -.22f).roundToInt().coerceIn(r - 1, r + 1)
                    onde.glisse = false; reveiller()
                } else if (e.actionMasked == MotionEvent.ACTION_UP) toucher(e.x / u, e.y / u)
                vitesse?.recycle(); vitesse = null
            }
        }
        return true
    }
}
