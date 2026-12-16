package app.ricochet

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Sept anneaux du cœur vers l'extérieur, puis la couleur du texte. */
class Palette(vararg hex: String) {
    private val c = IntArray(hex.size) { Color.parseColor(hex[it]) }
    operator fun get(i: Int) = c[i]
    val coeur get() = c[0]
    val doux get() = c[4]
    val encre get() = c[7]
}

object Palettes {
    private val parDomaine = mapOf(
        "societe" to Palette("#D81E3A", "#F2483B", "#FF7A45", "#FFA96B", "#FFD0A3", "#FFE6CE", "#FFF4E8", "#3B0D0A"),
        "quotidien" to Palette("#C24100", "#EE6A00", "#FF9416", "#FFBC3B", "#FFDA80", "#FFEEC0", "#FFF9E6", "#3D1A00"),
        "arts" to Palette("#5B1AA0", "#8B35D6", "#BE5CE6", "#E48DE3", "#F6BCE4", "#FBDCF0", "#FEF1F9", "#2F0A42"),
        "sciences" to Palette("#1A1FA8", "#2F4BE8", "#4A86FF", "#7FB8FF", "#B5DBFF", "#DAEEFF", "#F0F8FF", "#0B1250"),
        "exploration" to Palette("#005B66", "#007F78", "#2FB58B", "#7AD3A0", "#B5E7BE", "#DBF4DC", "#F1FBF0", "#03302A"),
    )
    private val noms = mapOf(
        "societe" to "Société", "quotidien" to "Vie quotidienne", "arts" to "Arts et lettres",
        "sciences" to "Sciences", "exploration" to "Exploration",
    )
    val bleu = parDomaine.getValue("sciences")
    fun de(domaine: String) = parDomaine[domaine] ?: bleu
    fun nom(domaine: String) = noms[domaine] ?: ""
}

data class Histoire(
    val id: String, val an: Int, val domaine: String, val titre: String, val texte: String, val lien: String = "", val source: String = "",
) {
    val palette get() = Palettes.de(domaine)
}

class Jour(val cle: String, val source: String, val histoires: List<Histoire>, val ricochet: List<Histoire>, val rejoue: Boolean)

object Histoires {
    @Volatile private var json: JSONObject? = null
    private val formatCle = DateTimeFormatter.ofPattern("MM-dd")

    private fun tout(c: Context): JSONObject = json ?: (Livraison.recues(c) ?: JSONObject(
        c.applicationContext.assets.open("histoires.json").bufferedReader().use { it.readText() }
    )).also { json = it }

    /** Relit les histoires à la prochaine demande. */
    fun oublier() { json = null }

    private fun liste(a: JSONArray, cle: String, prefixe: String) = List(a.length()) { i ->
        val o = a.getJSONObject(i)
        Histoire("$cle/$prefixe$i", o.getInt("an"), o.getString("dom"), o.getString("titre"), o.getString("texte"), o.optString("lien"), o.optString("source"))
    }

    private fun lire(c: Context, cle: String, rejoue: Boolean): Jour {
        val o = tout(c).getJSONObject(cle)
        val h = liste(o.getJSONArray("histoires"), cle, "")
        return Jour(cle, o.getString("source"), h, listOf(h[0]) + liste(o.getJSONArray("ricochet"), cle, "r"), rejoue)
    }

    private val debut: LocalDate = LocalDate.of(2026, 12, 16)

    /** Les jours déjà parus, du plus récent au plus ancien. Un jour à venir n'y est jamais. */
    fun parus(c: Context, date: LocalDate = LocalDate.now(), max: Int = 366): List<String> =
        generateSequence(date) { it.minusDays(1) }.take(max).takeWhile { !it.isBefore(debut) }
            .map { it.format(formatCle) }.filter { tout(c).has(it) }.distinct().toList()

    /** Le jour demandé ou, s'il n'a pas encore de contenu, un jour déjà paru. */
    fun du(c: Context, date: LocalDate = LocalDate.now()): Jour {
        val cle = date.format(formatCle)
        if (tout(c).has(cle)) return lire(c, cle, false)
        val cles = parus(c, date).ifEmpty { listOf(debut.format(formatCle)) }
        return lire(c, cles[Math.floorMod(date.toEpochDay(), cles.size.toLong()).toInt()], true)
    }

    fun jour(c: Context, cle: String) = lire(c, cle, false)

    fun parId(c: Context, id: String): Histoire? {
        val (cle, i) = id.split("/").takeIf { it.size == 2 } ?: return null
        if (!tout(c).has(cle)) return null
        return lire(c, cle, false).histoires.getOrNull(i.toIntOrNull() ?: return null)
    }

    fun dateLongue(d: LocalDate = LocalDate.now()): String =
        d.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)).replaceFirstChar { it.uppercase() }
}

/** Ce que le téléphone retient : les histoires gardées et l'état de l'encart. */
object Memoire {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("ricochet", Context.MODE_PRIVATE)

    fun gardees(c: Context): List<String> = p(c).getString("gardees", "").orEmpty().split("|").filter { it.isNotEmpty() }
    fun estGardee(c: Context, id: String) = id in gardees(c)
    fun garder(c: Context, id: String, oui: Boolean) {
        val l = gardees(c).filter { it != id } + if (oui) listOf(id) else emptyList()
        p(c).edit().putString("gardees", l.joinToString("|")).apply()
    }

    fun encart(c: Context) = p(c).getBoolean("encart", false)
    fun encart(c: Context, oui: Boolean) = p(c).edit().putBoolean("encart", oui).apply()

    /** Décalage ajouté quand on touche « Suivante » dans l'encart, remis à zéro chaque jour. */
    fun decalage(c: Context): Int =
        if (p(c).getLong("decalageJour", 0) == LocalDate.now().toEpochDay()) p(c).getInt("decalage", 0) else 0
    fun decaler(c: Context) {
        val d = decalage(c) + 1
        p(c).edit().putLong("decalageJour", LocalDate.now().toEpochDay()).putInt("decalage", d).apply()
    }

    /** Dernière réponse donnée au widget « Question » : « identifiant:année choisie ». */
    fun reponse(c: Context, id: String): Int? =
        p(c).getString("reponse", "").orEmpty().split(":").takeIf { it.size == 2 && it[0] == id }?.get(1)?.toIntOrNull()
    fun repondre(c: Context, id: String, an: Int) = p(c).edit().putString("reponse", "$id:$an").apply()
}
