package app.ricochet

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.text.LineBreaker
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedDispatcher
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

@SuppressLint("SetTextI18n")
class MainActivity : Activity() {
    private enum class Ecran { JOUR, RICOCHET, ONDES, VERROU }

    private lateinit var jour: Jour
    private var date = LocalDate.now()
    private lateinit var onde: Onde
    private lateinit var vue: OndeView
    private lateinit var racine: FrameLayout
    private var ecran = Ecran.JOUR
    private var etape = 0
    private var u = 1f                       // pixels pour une unité de 390
    private var haut = 0; private var bas = 0
    private var histoires = listOf<LinearLayout>()
    private var rebonds = listOf<LinearLayout>()
    private var garder = listOf<TextView>()
    private lateinit var entete: LinearLayout
    private lateinit var enteteRicochet: LinearLayout
    private lateinit var points: List<View>
    private lateinit var nav: LinearLayout
    private lateinit var onglets: List<Pair<View, TextView>>
    private lateinit var panneauOndes: FrameLayout
    private lateinit var compte: TextView
    private lateinit var quoi: TextView
    private lateinit var detail: TextView
    private lateinit var verrou: LinearLayout
    private lateinit var bouton: TextView
    private var idsCellules = listOf<String>()
    private var vu = -1
    private val courbe = PathInterpolator(.2f, .9f, .2f, 1f)
    private val retour = { reculer() }
    private var retourPose = false

    override fun onCreate(etat: Bundle?) {
        super.onCreate(etat)
        window.setDecorFitsSystemWindows(false)
        racine = FrameLayout(this)
        setContentView(racine)
        window.insetsController?.setSystemBarsAppearance(
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
        )
        val b = windowManager.currentWindowMetrics
        val i = b.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        haut = i.top; bas = i.bottom; u = b.bounds.width() / 390f
        construire(b.bounds.height())
        Encart.toutActualiser(this); Widgets.apercus(this); Livraison.programmer(this)
        ouvrirDepuis(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); ouvrirDepuis(i) }

    /** L'encart et le fond d'écran ouvrent l'histoire qu'ils affichent. */
    private fun ouvrirDepuis(i: Intent?) {
        if (i?.getStringExtra("ecran") == "ondes" && ecran == Ecran.JOUR) { racine.postDelayed({ versOndes() }, 350); return }
        val n = i?.getIntExtra("histoire", -1) ?: -1
        if (n in jour.histoires.indices && ecran == Ecran.JOUR) { onde.but = n; onde.p = n.toFloat(); onde.v = 0f; onde.elan = .8f; suivre(); vue.reveiller() }
    }

    override fun onResume() {
        super.onResume()
        onde.immobile = !ValueAnimator.areAnimatorsEnabled()
        if (date != LocalDate.now()) { date = LocalDate.now(); recreate(); return }
        majEncart(); vue.reveiller()
    }

    // ---------- construction ----------

    private fun px(v: Float) = (v * u).toInt()
    private fun coins(couleur: Int, r: Float) = GradientDrawable().apply { setColor(couleur); cornerRadius = r * u }

    private fun texte(t: String, taille: Float, gras: Int = 0, couleur: Int = 0) = TextView(this).apply {
        text = t; includeFontPadding = false
        typeface = when (gras) { 2 -> Onde.titre(context); 1 -> Onde.gras(context); else -> Onde.normal(context) }
        // Suit la taille de texte du téléphone, sans dépasser la place disponible
        setTextSize(TypedValue.COMPLEX_UNIT_PX, taille * u * resources.configuration.fontScale.coerceIn(.9f, 1.25f))
        if (gras == 2) { letterSpacing = -.02f; breakStrategy = LineBreaker.BREAK_STRATEGY_BALANCED }
        setLineSpacing(0f, if (gras == 2) 1.08f else 1.22f)
        if (couleur != 0) setTextColor(couleur)
    }

    private fun pilule(t: String, fond: Int, encre: Int, clic: () -> Unit) = texte(t, 18f, 1, encre).apply {
        gravity = Gravity.CENTER; isClickable = true; isFocusable = true
        background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), coins(fond, 28f), null)
        accessibilityDelegate = commeBouton
        setOnClickListener { clic() }
    }

    private val commeBouton = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(v: View, n: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(v, n); n.className = "android.widget.Button"
        }
    }

    private fun icone(res: Int, nom: String, encre: Int, clic: () -> Unit) = ImageButton(this).apply {
        setImageResource(res); background = null; contentDescription = nom; setColorFilter(encre); setOnClickListener { clic() }
        layoutParams = LinearLayout.LayoutParams(px(48f), px(48f))
    }

    private fun colonne() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; clipChildren = false }
    private fun ligne() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; clipChildren = false }
    private fun LinearLayout.mettre(v: View, l: Int = -1, h: Int = -2, poids: Float = 0f, marge: Float = 0f) =
        addView(v, LinearLayout.LayoutParams(l, h, poids).apply { topMargin = px(marge) })

    private fun construire(hauteurPx: Int) {
        jour = Histoires.du(this, date)
        val hu = hauteurPx / u
        onde = Onde(this, jour.histoires.map { Cible(it.an.toString(), it.palette) }, cy = max(262f, haut / u + 212f))
        onde.kickInitial()
        vue = OndeView(this, onde).apply { image = ::suivre; glissable = { ecran == Ecran.JOUR && onde.passage == null && onde.grille == 0f }; toucher = ::toucherOnde }
        racine.addView(vue, FrameLayout.LayoutParams(-1, -1))
        racine.clipChildren = false

        val basNav = bas + px(6f)
        val basTexte = basNav + px(76f)
        val hautTexte = px(onde.cy + 234f)
        fun zone(h: Int, b: Int) = FrameLayout.LayoutParams(-1, hauteurPx - h - b).apply { topMargin = h; leftMargin = px(26f); rightMargin = px(26f) }

        val boutons = mutableListOf<TextView>()
        histoires = jour.histoires.mapIndexed { i, h ->
            colonne().apply {
                val p = h.palette
                mettre(texte(h.titre, 25f, 2, p.encre).apply { gravity = Gravity.CENTER; isAccessibilityHeading = true; contentDescription = "${h.an}. ${h.titre}" })
                mettre(texte(h.texte, 18f, 0, p.encre).apply { gravity = Gravity.CENTER }, marge = 12f)
                mettre(texte("Source", 15f, 1, p.encre).apply {
                    gravity = Gravity.CENTER; minHeight = px(44f); setPadding(px(20f), 0, px(20f), 0); paint.isUnderlineText = true
                    contentDescription = "Ouvrir la source"; accessibilityDelegate = commeBouton
                    setOnClickListener { ouvrir(h.source.ifEmpty { jour.source }) }
                }, l = -2)
                addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
                val l = ligne()
                if (i == 0) l.addView(pilule("Faire ricocher", p.coeur, -1) { commencerRicochet() }, LinearLayout.LayoutParams(0, px(56f), 1.35f).apply { marginEnd = px(10f) })
                val g = pilule("Garder", p.doux, p.encre) { garder(i) }
                boutons += g; l.addView(g, LinearLayout.LayoutParams(0, px(56f), 1f))
                mettre(l)
                visibility = if (i == 0) View.VISIBLE else View.INVISIBLE
                racine.addView(this, zone(hautTexte, basTexte))
            }
        }
        garder = boutons; majGarder()

        rebonds = jour.ricochet.mapIndexed { i, h ->
            colonne().apply {
                val p = h.palette
                mettre(texte(h.lien, 17f, 1, p.encre).apply { gravity = Gravity.CENTER })
                mettre(texte(h.titre, 25f, 2, p.encre).apply { gravity = Gravity.CENTER; contentDescription = "${h.an}. ${h.titre}" }, marge = 8f)
                mettre(texte(h.texte, 18f, 0, p.encre).apply { gravity = Gravity.CENTER }, marge = 12f)
                addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
                mettre(pilule(if (i < jour.ricochet.lastIndex) "Rebondir" else "Revenir à aujourd’hui", p.coeur, -1) { rebondir(1) }, h = px(56f))
                visibility = View.INVISIBLE
                racine.addView(this, zone(hautTexte - px(14f), bas + px(24f)))
            }
        }

        val encre = jour.histoires[0].palette.encre
        entete = ligne().apply {
            addView(texte(if (jour.rejoue) "Histoires déjà parues" else Histoires.dateLongue(date), 19f, 1, encre), LinearLayout.LayoutParams(0, -2, 1f))
            addView(icone(R.drawable.ic_haut, "Histoire précédente", encre) { aller(-1) })
            addView(icone(R.drawable.ic_bas, "Histoire suivante", encre) { aller(1) })
        }
        racine.addView(entete, FrameLayout.LayoutParams(-1, px(48f)).apply { topMargin = haut + px(4f); leftMargin = px(26f); rightMargin = px(14f) })

        points = List(jour.ricochet.size) { View(this).apply { background = coins(encre, 7f) } }
        enteteRicochet = ligne().apply {
            addView(icone(R.drawable.ic_gauche, "Rebond précédent", encre) { rebondir(-1) })
            addView(ligne().apply {
                gravity = Gravity.CENTER
                points.forEach { addView(it, LinearLayout.LayoutParams(px(14f), px(14f)).apply { marginStart = px(4f); marginEnd = px(4f) }) }
            }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(icone(R.drawable.ic_fermer, "Quitter le ricochet", encre) { quitterRicochet() })
            visibility = View.INVISIBLE
        }
        racine.addView(enteteRicochet, FrameLayout.LayoutParams(-1, px(48f)).apply { topMargin = haut + px(4f); leftMargin = px(14f); rightMargin = px(14f) })

        // Mes ondes
        val marine = Palettes.bleu.encre
        panneauOndes = FrameLayout(this).apply { visibility = View.INVISIBLE; clipChildren = false }
        compte = texte("", 18f, 0, marine)
        quoi = texte("Touche une onde", 19f, 1, marine).apply { gravity = Gravity.CENTER; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        detail = texte("", 16f, 0, 0xFF4A4F6A.toInt()).apply { gravity = Gravity.CENTER }
        panneauOndes.addView(colonne().apply { gravity = Gravity.START; mettre(texte("Mes ondes", 30f, 2, marine).apply { isAccessibilityHeading = true }); mettre(compte, marge = 8f) },
            FrameLayout.LayoutParams(-1, -2).apply { topMargin = haut + px(14f) })
        panneauOndes.addView(colonne().apply { mettre(quoi); mettre(detail, marge = 4f) }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply { bottomMargin = basTexte + px(8f) })
        racine.addView(panneauOndes, FrameLayout.LayoutParams(-1, -1).apply { leftMargin = px(26f); rightMargin = px(26f) })
        hauteurUnites = hu

        // Verrouillage
        val b = Palettes.bleu
        bouton = pilule("", b.coeur, -1) { basculerEncart() }
        verrou = colonne().apply {
            mettre(texte("Garde l’histoire sous les yeux", 23f, 2, b.encre).apply { gravity = Gravity.CENTER; isAccessibilityHeading = true })
            mettre(texte("Sur l’écran verrouillé avec l’encart, ou partout avec le fond et les widgets.", 17f, 0, b.encre).apply { gravity = Gravity.CENTER }, marge = 12f)
            addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))
            mettre(bouton, h = px(56f)); mettre(ligne().apply {
                addView(pilule("Fond vivant", b.doux, b.encre) { choisirFond() }, LinearLayout.LayoutParams(0, px(56f), 1f).apply { marginEnd = px(10f) })
                addView(pilule("Widgets", b.doux, b.encre) { choisirWidget() }, LinearLayout.LayoutParams(0, px(56f), 1f))
            }, marge = 10f)
            visibility = View.INVISIBLE
        }
        racine.addView(verrou, zone(hautTexte, basTexte))

        val tabs = listOf(Triple("Aujourd’hui", Ecran.JOUR, ::versJour), Triple("Mes ondes", Ecran.ONDES, ::versOndes), Triple("Écrans", Ecran.VERROU, ::versVerrou))
        val liste = mutableListOf<Pair<View, TextView>>()
        nav = ligne().apply {
            tabs.forEach { (nom, _, aller) ->
                val point = View(context).apply { background = coins(encre, 7f) }
                val t = texte(nom, 15f, 1, encre).apply { gravity = Gravity.CENTER }
                liste += point to t
                addView(colonne().apply {
                    gravity = Gravity.CENTER; isClickable = true; isFocusable = true; contentDescription = nom; accessibilityDelegate = commeBouton
                    addView(point, LinearLayout.LayoutParams(px(14f), px(14f))); mettre(t, marge = 5f)
                    setOnClickListener { aller() }
                }, LinearLayout.LayoutParams(0, -1, 1f))
            }
        }
        onglets = liste
        racine.addView(nav, FrameLayout.LayoutParams(-1, px(60f), Gravity.BOTTOM).apply { bottomMargin = basNav; leftMargin = px(14f); rightMargin = px(14f) })
        majNav(); teinter(jour.histoires[0].palette)
    }

    private var hauteurUnites = 844f
    private fun Onde.kickInitial() { elan = 1.1f }

    // ---------- aujourd'hui ----------

    /** Appelé à chaque image : les textes suivent l'onde. */
    private fun suivre() {
        if (ecran != Ecran.JOUR || onde.passage != null || onde.grille > 0f) return
        val n = histoires.size
        histoires.forEachIndexed { i, b ->
            var d = onde.p - i; d = ((d + n / 2f) % n + n) % n - n / 2f
            val a = abs(d)
            if (a > .46f) { if (b.visibility != View.INVISIBLE) b.visibility = View.INVISIBLE; return@forEachIndexed }
            b.visibility = View.VISIBLE
            for (j in 0 until b.childCount) b.getChildAt(j).apply {
                animate().cancel(); translationX = 0f
                alpha = borne(1 - a * (2.7f + j * .4f)); translationY = d * (90 + j * 40) * u; scaleX = 1 + d * .28f; scaleY = scaleX
            }
        }
        val c = onde.courant()
        if (c != vu) {
            if (vu >= 0) vue.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            vu = c; teinter(jour.histoires[c].palette)
        }
    }

    private fun aller(sens: Int) { if (ecran == Ecran.JOUR && onde.passage == null && onde.grille == 0f) { onde.but += sens; vue.reveiller() } }

    private fun garder(i: Int) {
        val id = jour.histoires[i].id
        Memoire.garder(this, id, !Memoire.estGardee(this, id)); majGarder(); Encart.toutActualiser(this)
        onde.elan = 1f; vue.performHapticFeedback(HapticFeedbackConstants.CONFIRM); vue.reveiller()
    }

    private fun majGarder() = garder.forEachIndexed { i, b ->
        val oui = Memoire.estGardee(this, jour.histoires[i].id)
        b.text = if (oui) "Gardée" else "Garder"; b.stateDescription = if (oui) "Dans mes ondes" else null
    }

    private fun ouvrir(url: String) = try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "Aucun navigateur pour ouvrir la source", Toast.LENGTH_SHORT).show()
    }

    // ---------- ricochet ----------

    private fun cible(h: Histoire) = Cible(h.an.toString(), h.palette)

    private fun commencerRicochet() {
        if (onde.passage != null || ecran != Ecran.JOUR) return
        changer(Ecran.RICOCHET); etape = 0; onde.p = 0f; onde.but = 0; onde.v = 0f; onde.base = cible(jour.ricochet[0])
        histoires.forEach { cacher(it, -70f, 0f) }; cacher(entete, 0f, -16f); cacher(nav, 0f, 40f); montrer(enteteRicochet, 0f, -20f, 150); majPoints()
        rebondir(1)
    }

    private fun rebondir(sens: Int) {
        if (onde.passage != null) return
        val a = etape; val b = a + sens
        if (b !in jour.ricochet.indices) { quitterRicochet(); return }
        etape = b; rebonds.forEach { cacher(it, -90f * sens, 0f) }
        val vers = cible(jour.ricochet[b])
        onde.commencer(Saut(sens, cible(jour.ricochet[a]), vers, impact = {
            vue.performHapticFeedback(HapticFeedbackConstants.CONFIRM); majPoints(); teinter(vers.palette)
            if (b > 0) montrer(rebonds[b], 70f * sens, 0f, 60)
        }) { onde.base = vers; if (b == 0) quitterRicochet() })
        vue.reveiller()
    }

    private fun quitterRicochet() {
        if (onde.passage != null) return
        val de = cible(jour.ricochet[etape]); val ici = cible(jour.histoires[0])
        rebonds.forEach { cacher(it, 0f, 30f) }; cacher(enteteRicochet, 0f, -20f)
        onde.base = ici
        onde.commencer(Refermer(de, onde.cx, onde.cy, { onde.calme(it, ici) }) {
            onde.base = null; onde.elan = .7f; changer(Ecran.JOUR); revenirAuJour(0)
        })
        vue.reveiller()
    }

    private fun majPoints() = points.forEachIndexed { i, v ->
        v.animate().scaleX(if (i == etape) 1f else .45f).scaleY(if (i == etape) 1f else .45f).alpha(if (i <= etape) 1f else .5f).setDuration(300).start()
    }

    private fun revenirAuJour(i: Int) {
        onde.p = i.toFloat(); onde.but = i; onde.v = 0f; vu = i
        montrer(histoires[i], 0f, 34f, 0); montrer(entete, 0f, -16f, 0)
        if (nav.visibility != View.VISIBLE) montrer(nav, 0f, 30f, 0)
        teinter(jour.histoires[i].palette); majNav()
    }

    // ---------- mes ondes ----------

    private val places = arrayOf(
        floatArrayOf(76f, 232f, 50f), floatArrayOf(190f, 206f, 44f), floatArrayOf(304f, 246f, 56f), floatArrayOf(112f, 342f, 42f), floatArrayOf(214f, 326f, 46f), floatArrayOf(322f, 374f, 44f),
        floatArrayOf(60f, 442f, 46f), floatArrayOf(170f, 440f, 54f), floatArrayOf(284f, 484f, 50f), floatArrayOf(84f, 552f, 48f), floatArrayOf(198f, 564f, 44f), floatArrayOf(314f, 592f, 44f),
    )

    private fun preparerCellules() {
        val g = Memoire.gardees(this); val auj = jour.histoires
        val anciennes = g.filter { id -> auj.none { it.id == id } }.asReversed().mapNotNull { Histoires.parId(this, it) }.take(places.size - auj.size)
        val tout = auj + anciennes; idsCellules = tout.map { it.id }
        val debut = haut / u + 96f; val fin = hauteurUnites - bas / u - 160f
        val e = (fin - debut) / (640f - 150f)
        onde.cellules = tout.mapIndexed { i, h -> places[i].let { Cellule(h.an.toString(), h.palette, h.id in g, it[0], debut + (it[1] - 150f) * e, it[2]) } }
        compte.text = when (g.size) { 0 -> "Garde une histoire pour la retrouver ici"; 1 -> "1 histoire gardée"; else -> "${g.size} histoires gardées" }
        quoi.text = "Touche une onde"; detail.text = "En couleur, les histoires que tu gardes"
    }

    private fun versOndes() {
        if (ecran == Ecran.ONDES || onde.passage != null || onde.grille != 0f && onde.grille != 1f) return
        val avant = ecran; preparerCellules(); onde.choisie = -1; onde.active = onde.courant()
        quitter(avant); changer(Ecran.ONDES); teinter(Palettes.bleu)
        if (avant == Ecran.VERROU) {
            onde.base = null; onde.grille = 1f; onde.versGrille(1f, .1f) {}
            onde.commencer(Refermer(cibleVerrou(), 325f, hauteurUnites - 40f, { onde.collection(it) }) { onde.elan = .4f })
        } else onde.versGrille(1f, .9f) { onde.elan = .35f }
        montrer(panneauOndes, 0f, 24f, 380); vue.reveiller()
    }

    private fun toucherOnde(x: Float, y: Float) {
        if (ecran != Ecran.ONDES || onde.passage != null || onde.grille != 1f) return
        val i = onde.cellules.indexOfFirst { hypot(it.x - x, it.y - y) < it.r + 6 }
        if (i < 0) return
        if (i < jour.histoires.size) { rouvrir(i); return }
        val h = Histoires.parId(this, idsCellules[i]) ?: return
        onde.choisie = i; onde.elan = .9f; quoi.text = h.titre; detail.text = h.texte
        vue.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); vue.reveiller()
    }

    private fun versJour() = rouvrir(onde.courant())
    private fun rouvrir(i: Int) {
        if (ecran == Ecran.JOUR || onde.passage != null || onde.grille != 0f && onde.grille != 1f) return
        val avant = ecran; quitter(avant); teinter(jour.histoires[i].palette)
        onde.p = i.toFloat(); onde.but = i; onde.v = 0f
        val arrivee = { onde.base = null; onde.elan = .5f; changer(Ecran.JOUR); revenirAuJour(i) }
        if (avant == Ecran.ONDES) { onde.active = i; onde.versGrille(0f, .76f) { arrivee() } }
        else {
            val ici = cible(jour.histoires[i]); onde.base = ici
            onde.commencer(Refermer(cibleVerrou(), 325f, hauteurUnites - 40f, { onde.calme(it, ici) }) { arrivee() })
        }
        vue.reveiller()
    }

    // ---------- verrouillage ----------

    private fun cibleVerrou() = Cible(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), Palettes.bleu)

    private fun versVerrou() {
        if (ecran == Ecran.VERROU || onde.passage != null || onde.grille != 0f && onde.grille != 1f) return
        val avant = ecran; val ici = cible(jour.histoires[onde.courant()]); val c = cibleVerrou()
        quitter(avant); changer(Ecran.VERROU); teinter(Palettes.bleu); majEncart()
        onde.commencer(Jaillir(325f, hauteurUnites - 40f, c, { if (avant == Ecran.ONDES) onde.collection(it) else onde.calme(it, ici) }) {
            onde.versGrille(0f, .01f) {}; onde.grille = 0f; onde.base = c
        })
        montrer(verrou, 0f, 40f, 420); vue.reveiller()
    }

    private fun basculerEncart() {
        if (Memoire.encart(this)) { Memoire.encart(this, false); Encart.retirer(this); Encart.toutActualiser(this); majEncart(); return }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1); return
        }
        allumerEncart()
    }

    private fun allumerEncart() {
        Memoire.encart(this, true); Encart.toutActualiser(this); majEncart()
        onde.elan = 1.2f; vue.performHapticFeedback(HapticFeedbackConstants.CONFIRM); vue.reveiller()
    }

    override fun onRequestPermissionsResult(code: Int, p: Array<out String>, r: IntArray) {
        super.onRequestPermissionsResult(code, p, r)
        if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) allumerEncart()
        else if (!shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            Toast.makeText(this, "Autorise les notifications de Ricochet pour afficher l’encart", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        }
    }

    private fun majEncart() { bouton.text = if (Memoire.encart(this)) "Retirer l’encart" else "Afficher l’encart" }

    private fun choisirFond() = try {
        startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, FondVivant::class.java)))
    } catch (_: ActivityNotFoundException) { Toast.makeText(this, "Choisis Ricochet dans les fonds d’écran animés", Toast.LENGTH_LONG).show() }

    private fun choisirWidget() {
        val g = getSystemService(AppWidgetManager::class.java)
        if (!g.isRequestPinAppWidgetSupported) { Toast.makeText(this, "Appuie longtemps sur ton écran d’accueil, puis Widgets", Toast.LENGTH_LONG).show(); return }
        AlertDialog.Builder(this).setTitle("Quel widget ajouter ?")
            .setItems(Widgets.modeles.map { it.nom }.toTypedArray()) { _, i -> g.requestPinAppWidget(ComponentName(this, Widgets.modeles[i].classe), null, null) }
            .setNegativeButton("Annuler", null).show()
    }

    // ---------- communs ----------

    private fun quitter(e: Ecran) = when (e) {
        Ecran.JOUR -> { histoires.forEach { cacher(it, 0f, 40f) }; cacher(entete, 0f, -16f) }
        Ecran.ONDES -> cacher(panneauOndes, 0f, 20f)
        Ecran.VERROU -> cacher(verrou, 0f, 30f)
        Ecran.RICOCHET -> {}
    }

    private fun changer(e: Ecran) {
        ecran = e; majNav()
        val d = onBackInvokedDispatcher
        if (e != Ecran.JOUR && !retourPose) { d.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, retour); retourPose = true }
        if (e == Ecran.JOUR && retourPose) { d.unregisterOnBackInvokedCallback(retour); retourPose = false }
    }

    private fun reculer() { if (ecran == Ecran.RICOCHET) quitterRicochet() else versJour() }

    private fun majNav() {
        val actif = when (ecran) { Ecran.ONDES -> 1; Ecran.VERROU -> 2; else -> 0 }
        onglets.forEachIndexed { i, (p, _) ->
            p.animate().scaleX(if (i == actif) 1f else .36f).scaleY(if (i == actif) 1f else .36f).alpha(if (i == actif) 1f else .5f).setDuration(420).setInterpolator(PathInterpolator(.2f, 1.8f, .4f, 1f)).start()
            (nav.getChildAt(i)).isSelected = i == actif
        }
    }

    private var teinte = intArrayOf(0, 0); private var fondu: ValueAnimator? = null
    private fun teinter(p: Palette) {
        val de = teinte.copyOf(); val vers = intArrayOf(p.encre, p.coeur); val m = ArgbEvaluator()
        fondu?.cancel()
        if (de[0] == 0) { appliquer(vers[0], vers[1]); return }
        fondu = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260
            addUpdateListener { val t = it.animatedFraction; appliquer(m.evaluate(t, de[0], vers[0]) as Int, m.evaluate(t, de[1], vers[1]) as Int) }
            start()
        }
    }

    private fun appliquer(encre: Int, coeur: Int) {
        teinte = intArrayOf(encre, coeur)
        onglets.forEach { (p, t) -> (p.background as GradientDrawable).setColor(coeur); t.setTextColor(encre) }
        (entete.getChildAt(0) as TextView).setTextColor(encre)
        listOf(entete, enteteRicochet).forEach { l -> for (i in 0 until l.childCount) (l.getChildAt(i) as? ImageButton)?.setColorFilter(encre) }
        points.forEach { (it.background as GradientDrawable).setColor(encre) }
    }

    private fun montrer(b: ViewGroup, dx: Float, dy: Float, attente: Long) {
        b.visibility = View.VISIBLE; b.tag = true
        for (i in 0 until b.childCount) b.getChildAt(i).apply {
            animate().cancel(); alpha = 0f; translationX = dx * u; translationY = dy * u; scaleX = 1f; scaleY = 1f
            animate().alpha(1f).translationX(0f).translationY(0f).setDuration(520).setStartDelay(attente + i * 55L).setInterpolator(courbe).start()
        }
    }

    private fun cacher(b: ViewGroup, dx: Float, dy: Float) {
        if (b.visibility != View.VISIBLE) return
        b.tag = false
        for (i in 0 until b.childCount) b.getChildAt(i).apply { animate().cancel(); animate().alpha(0f).translationX(dx * u).translationY(dy * u).setDuration(170).setStartDelay(i * 18L).start() }
        b.postDelayed({ if (b.tag == false) b.visibility = View.INVISIBLE }, 290)
    }
}
