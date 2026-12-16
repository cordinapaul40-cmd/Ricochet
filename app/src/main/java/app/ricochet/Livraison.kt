package app.ricochet

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Va chercher les nouvelles histoires dans le dépôt, une fois par jour quand il y a du réseau.
 * Sans réseau, ou si le fichier reçu est abîmé, l'appli garde ce qu'elle a déjà.
 */
object Livraison {
    private const val ADRESSE = "https://raw.githubusercontent.com/cordinapaul40-cmd/Ricochet/main/app/src/main/assets/histoires.json"
    private const val LIMITE = 5_000_000
    private const val JOUR = 24 * 3600_000L
    private val enCours = AtomicBoolean(false)

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("livraison", Context.MODE_PRIVATE)
    private fun fichier(c: Context) = File(c.applicationContext.filesDir, "histoires.json")
    private fun version(c: Context) = c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode

    /** Les histoires reçues, ou null pour utiliser celles fournies avec l'appli. */
    fun recues(c: Context): JSONObject? {
        val f = fichier(c); if (!f.exists()) return null
        // après l'installation d'une nouvelle version, ses propres histoires sont les plus récentes
        if (prefs(c).getLong("version", 0) != version(c)) { f.delete(); prefs(c).edit().clear().apply(); return null }
        return try { JSONObject(f.readText()) } catch (_: Exception) { f.delete(); null }
    }

    fun programmer(c: Context) {
        val s = c.getSystemService(JobScheduler::class.java)
        if (s.getPendingJob(1) == null) s.schedule(
            JobInfo.Builder(1, ComponentName(c, Livreur::class.java)).setPeriodic(JOUR)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
        if (System.currentTimeMillis() - prefs(c).getLong("verifie", 0) > JOUR * 5 / 6) Thread { chercher(c.applicationContext) }.start()
    }

    fun chercher(c: Context) {
        if (!enCours.compareAndSet(false, true)) return
        var lien: HttpURLConnection? = null
        try {
            lien = (URL(ADRESSE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000; readTimeout = 20_000; instanceFollowRedirects = false
                if (fichier(c).exists()) prefs(c).getString("etiquette", null)?.let { setRequestProperty("If-None-Match", it) }
            }
            when (lien.responseCode) {
                200 -> {
                    val octets = lien.inputStream.use { it.readNBytes(LIMITE + 1) }
                    require(octets.size <= LIMITE) { "fichier trop gros" }
                    val texte = octets.toString(Charsets.UTF_8); val n = verifier(JSONObject(texte))
                    val tmp = File(c.filesDir, "histoires.tmp"); tmp.writeText(texte)
                    check(tmp.renameTo(fichier(c))) { "écriture impossible" }
                    prefs(c).edit().putString("etiquette", lien.getHeaderField("ETag")).putLong("version", version(c)).putLong("verifie", System.currentTimeMillis()).apply()
                    Histoires.oublier(); Log.i("Ricochet", "$n jours reçus")
                }
                304 -> prefs(c).edit().putLong("verifie", System.currentTimeMillis()).apply()
                else -> Log.w("Ricochet", "réponse ${lien.responseCode}")
            }
        } catch (e: Exception) { Log.w("Ricochet", "histoires non reçues : $e") } finally { lien?.disconnect(); enCours.set(false) }
    }

    /** Refuse un fichier incomplet : il remplacerait des histoires qui marchent. */
    private fun verifier(o: JSONObject): Int {
        val jours = o.keys().asSequence().toList(); require(jours.size >= 40) { "trop peu de jours" }
        for (j in jours) {
            require(Regex("\\d{2}-\\d{2}").matches(j)) { "date illisible" }
            val d = o.getJSONObject(j); require(d.getString("source").startsWith("https://"))
            val h = d.getJSONArray("histoires"); val r = d.getJSONArray("ricochet")
            require(h.length() == 5 && r.length() in 3..4) { "$j incomplet" }
            for (l in listOf(h, r)) for (i in 0 until l.length()) l.getJSONObject(i).apply {
                getInt("an"); require(getString("titre").isNotBlank() && getString("texte").isNotBlank() && getString("dom").isNotBlank())
                optString("source").let { require(it.isEmpty() || it.startsWith("https://")) }
            }
        }
        return jours.size
    }
}

class Livreur : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        Thread { Livraison.chercher(applicationContext); Encart.toutActualiser(applicationContext); jobFinished(p, false) }.start()
        return true
    }
    override fun onStopJob(p: JobParameters) = true
}
