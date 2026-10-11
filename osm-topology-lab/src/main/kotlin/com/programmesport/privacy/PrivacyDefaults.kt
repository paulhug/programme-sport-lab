package com.programmesport.privacy

import com.programmesport.nav.LiveGuidance
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Réglages par défaut MINIMAUX et RÉVERSIBLES côté moteur (contrat §13). Ce sont des défauts techniques en attente de confirmation
 * du propriétaire et de Work, et de l'interface de consentement (Claude). Aucun consentement n'est supposé ici.
 */
object PrivacyDefaults {
    /** Version des défauts : toute évolution est explicite et réversible. */
    const val VERSION = 1
    val RESUME_TTL: Duration = Duration.ofDays(7)
}

/** (1) Heures GPS reçues — option B : seulement pour un GPX importé par la personne, en local, supprimées avec l'itinéraire. */
enum class TrackOrigin { IMPORTED_GPX, RECORDED }

class ReceivedTimesStore(private val root: File) {
    sealed interface Put { object Stored : Put; data class Refused(val reasonFr: String) : Put }

    private fun file(routeId: String): File {
        val h = MessageDigest.getInstance("SHA-256").digest(routeId.toByteArray()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it) }
        return File(File(root, "times"), "$h.json")
    }

    @Synchronized fun put(routeId: String, origin: TrackOrigin, times: List<Instant?>): Put {
        if (origin != TrackOrigin.IMPORTED_GPX) return Put.Refused("Heures non conservées pour une trace enregistrée (défaut en attente de validation Work).")
        val f = file(routeId); f.parentFile.mkdirs()
        if (Files.isSymbolicLink(f.parentFile.toPath())) return Put.Refused("Dossier non sûr.")
        val json = buildJsonObject { put("v", 1); put("times", buildJsonArray { times.forEach { add(JsonPrimitive(it?.toEpochMilli())) } }) }
        val tmp = File(f.parentFile, f.name + ".tmp"); tmp.outputStream().use { it.write(json.toString().toByteArray()); it.fd.sync() }
        Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); return Put.Stored
    }
    @Synchronized fun get(routeId: String): List<Instant?>? = file(routeId).takeIf { it.isFile }?.let { f ->
        runCatching { Json.parseToJsonElement(f.readText()).jsonObject["times"]!!.jsonArray.map { (it as? JsonPrimitive)?.content?.toLongOrNull()?.let(Instant::ofEpochMilli) } }.getOrNull() }
    /** À appeler quand l'itinéraire est supprimé : les heures partent avec lui. */
    @Synchronized fun deleteWithRoute(routeId: String): Boolean = file(routeId).delete()
    /** Retour arrière complet de l'option B (passage à A) : tout effacer. */
    @Synchronized fun deleteAll() { File(root, "times").listFiles()?.filter { it.name.endsWith(".json") || it.name.endsWith(".tmp") }?.forEach { it.delete() } }
}

/** (2) Localisation : précise seulement pendant une session de guidage lancée par la personne ; jamais en arrière-plan sans session. */
object LocationPolicy {
    enum class Permission { DENIED, APPROXIMATE, PRECISE }
    data class Decision(val requestUpdates: Boolean, val precise: Boolean, val background: Boolean, val reasonFr: String)

    fun decide(guidanceSessionActive: Boolean, appInForeground: Boolean, permission: Permission): Decision = when {
        permission == Permission.DENIED -> Decision(false, false, false, "Localisation refusée : carte, itinéraires et import restent utilisables ; guidage sans position.")
        !guidanceSessionActive -> Decision(false, false, false, "Aucune session de guidage lancée : aucune position demandée.")
        permission == Permission.APPROXIMATE -> Decision(true, false, !appInForeground, "Position approximative accordée : progression indicative, alertes hors itinéraire moins fiables.")
        else -> Decision(true, true, !appInForeground, "Session de guidage active : position précise, y compris écran éteint, jusqu'à l'arrêt de la session.")
    }
}

/** (3) Conservation : aucun historique de positions ; seul l'instantané de reprise (sans coordonnées) est gardé, purgé à l'arrivée ou après 7 jours. */
class ResumeSnapshotStore(private val root: File, private val clock: () -> Instant = Instant::now, private val ttl: Duration = PrivacyDefaults.RESUME_TTL) {
    private val f get() = File(root, "resume.json")

    @Synchronized fun save(s: LiveGuidance.Snapshot) {
        if (s.state == LiveGuidance.State.FINISHED) { clear(); return }
        root.mkdirs()
        val json = buildJsonObject { put("v", 1); put("savedAt", clock().toEpochMilli()); put("routeKey", s.routeKey); s.alongM?.let { put("alongM", it) }
            put("state", s.state.name); put("movingMs", s.movingMs); put("movingM", s.movingM); s.lastTimeMs?.let { put("lastTimeMs", it) }
            put("reached", buildJsonArray { s.reachedWaypoints.sorted().forEach { add(JsonPrimitive(it)) } }) }
        val tmp = File(root, "resume.json.tmp"); tmp.outputStream().use { it.write(json.toString().toByteArray()); it.fd.sync() }
        Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    /** Instantané encore valide, sinon null (expiré, illisible : supprimé). */
    @Synchronized fun load(): LiveGuidance.Snapshot? {
        if (!f.isFile) return null
        val o = runCatching { Json.parseToJsonElement(f.readText()).jsonObject }.getOrNull() ?: run { clear(); return null }
        return runCatching {
            val saved = Instant.ofEpochMilli(o["savedAt"]!!.jsonPrimitive.content.toLong())
            if (Duration.between(saved, clock()) > ttl || saved.isAfter(clock().plusSeconds(300))) { clear(); return null }
            LiveGuidance.Snapshot(o["routeKey"]!!.jsonPrimitive.content, o["alongM"]?.jsonPrimitive?.content?.toDouble(), LiveGuidance.State.valueOf(o["state"]!!.jsonPrimitive.content),
                o["movingMs"]!!.jsonPrimitive.content.toLong(), o["movingM"]!!.jsonPrimitive.content.toDouble(), o["lastTimeMs"]?.jsonPrimitive?.content?.toLong(),
                o["reached"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet())
        }.getOrElse { clear(); null }
    }
    /** Fin de sortie (arrivée, abandon) : rien ne reste. */
    @Synchronized fun clear() { f.delete(); File(root, "resume.json.tmp").delete() }
}
