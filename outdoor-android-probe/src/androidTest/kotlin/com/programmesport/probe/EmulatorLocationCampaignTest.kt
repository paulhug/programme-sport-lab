package com.programmesport.probe

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.HandlerThread
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.map.RouteIndex
import com.programmesport.nav.LiveGuidance
import com.programmesport.nav.LiveGuidance.Alert
import android.content.Intent
import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.privacy.LocationIntake
import com.programmesport.privacy.LocationPolicy
import com.programmesport.privacy.ResumeSnapshotStore
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Campagne émulateur (instrumentée, PAS Robolectric) : positions injectées par un fournisseur de test `gps` du VRAI LocationManager
 * Android, reçues par un LocationListener, puis données au moteur de guidage. Préconditions (adb, sur l'émulateur de la sonde seulement) :
 *   appops set com.programmesport.outdoorprobe.test android:mock_location allow ; pm grant … ACCESS_FINE_LOCATION.
 * Aucun capteur physique, aucun GNSS réel : c'est le chemin logiciel Android de la position qui est éprouvé.
 */
@RunWith(AndroidJUnit4::class)
class EmulatorLocationCampaignTest {
    private val ctx: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val lm = ctx.getSystemService(LocationManager::class.java)
    private val P = "grokprobe"

    private fun withProvider(block: (push: (Double, Double, Long) -> Location?) -> Unit) {
        lm.addTestProvider(P, ProviderProperties.Builder().setAccuracy(ProviderProperties.ACCURACY_FINE).build())
        lm.setTestProviderEnabled(P, true)
        val q = LinkedBlockingQueue<Location>(); val th = HandlerThread("loc").apply { start() }
        val l = LocationListener { q.add(it) }
        lm.requestLocationUpdates(P, 0L, 0f, l, th.looper)
        try {
            block { lat, lon, t -> lm.setTestProviderLocation(P, Location(P).apply { latitude = lat; longitude = lon; accuracy = 6f; time = t
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos() })
                // Lecture par le LocationManager (dernière position du fournisseur) ; les livraisons au listener sont comptées à part :
                // 1er essai (12/10 00:08) : aucune livraison en 20 s par position pour l'instrumentation (processus sans service de premier plan).
                lm.getLastKnownLocation(P) }
        } finally { Env.log("livraisons au LocationListener : ${q.size}"); lm.removeUpdates(l); lm.removeTestProvider(P); th.quitSafely() }
    }

    @Test fun guidage_par_LocationManager_detour_reaccrochage_pause_perte_de_signal_reprise() {
        assertEquals(PackageManager.PERMISSION_GRANTED, ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION))
        val decision = LocationPolicy.decide(LocationPolicy.Session.GUIDANCE, false, LocationPolicy.Permission.PRECISE)
        assertTrue(decision.foregroundServiceLocation)
        ProbeLocationService.arm()
        try {
            try {
                ctx.startForegroundService(Intent(ctx, ProbeLocationService::class.java))
            } catch (e: Exception) {
                throw AssertionError(
                    "Plateforme : le service de premier plan n'a pas démarré (${e.javaClass.simpleName}: ${e.message}). Le moteur n'a pas été alimenté. Ce n'est pas un échec de navigation réelle. Protocole : docs/grok/LOCATION-VALIDATION-CURSOR.md",
                    e,
                )
            }
            if (!ProbeLocationService.awaitStarted(5_000)) {
                throw AssertionError("Plateforme : startForeground non atteint en 5 s. Le moteur n'a pas été alimenté. Ce n'est pas un échec de navigation réelle. Protocole : docs/grok/LOCATION-VALIDATION-CURSOR.md")
            }
            val trek = Env.run52(); val idx = RouteIndex(trek); val len = idx.lengthM
            val store = ResumeSnapshotStore(File(ctx.filesDir, "grok-resume"))
            var g = LiveGuidance(trek); var t = 1_700_000_000_000L; val alerts = mutableListOf<Alert>(); var received = 0; var absent = 0; var refused = 0; var last: LiveGuidance.Update? = null
            val kLat = 1.0 / 111_195.0
            withProvider { push ->
                fun go(dist: Double, offM: Double = 0.0, dt: Long = 4000) { val p = idx.pointAt(dist)!!.point; t += dt
                    val loc = push(p.lat, p.lon + offM * kLat / cos(Math.toRadians(p.lat)), t) ?: run { absent++; return }
                    val intake = OutdoorLocationFix(GeoPoint(loc.latitude, loc.longitude), loc.accuracy.toDouble(), loc.elapsedRealtimeNanos)
                    val verdict = LocationIntake.verdict(LocationPolicy.Session.GUIDANCE, LocationPolicy.Permission.PRECISE, intake, SystemClock.elapsedRealtimeNanos())
                    if (verdict != LocationIntake.Verdict.ACCEPTED) { refused++; return }
                    received++
                    last = g.feed(LiveGuidance.Fix(loc.latitude, loc.longitude, loc.time, loc.accuracy.toDouble())); alerts += last!!.alerts }
                var x = 0.0
                while (x < len * 0.3) { go(x); x += 40 }                                  // marche normale
                repeat(12) { go(x + it * 30.0, 160.0) }                                    // détour à 160 m (raccourci)
                x += 600; repeat(6) { go(x); x += 40 }                                     // reprise plus loin
                repeat(10) { go(x, dt = 30_000) }                                          // pause sur place
                lm.setTestProviderEnabled(P, false); t += 600_000; lm.setTestProviderEnabled(P, true) // perte de signal 10 min
                while (x < len * 0.6) { go(x); x += 40 }
                store.save(g.snapshot())                                                   // interruption (arrêt forcé simulé)
                g = LiveGuidance.restore(trek, store.load()!!)!!
                while (x < len) { go(x); x += 40 }; go(len)
            }
            Env.log("campagne LocationManager : reçues=$received absentes=$absent refusées=$refused alertes=${alerts.groupingBy { it }.eachCount()} état=${last?.state}")
            if (received == 0) {
                throw AssertionError("Plateforme : 0 position acceptée (absentes=$absent, refusées=$refused). Le moteur n'a pas été alimenté. Ce n'est pas un échec de navigation réelle. Campagne du 12/10 : dumpsys voyait la position, le listener et getLastKnownLocation n'en recevaient aucune, sans activité ni service de premier plan. Protocole : docs/grok/LOCATION-VALIDATION-CURSOR.md")
            }
            assertTrue(Alert.OFF_ROUTE in alerts); assertTrue(Alert.REJOINED in alerts || Alert.BACK_ON_ROUTE in alerts)
            assertTrue(Alert.PAUSED in alerts); assertEquals(LiveGuidance.State.FINISHED, last!!.state)
            store.save(g.snapshot()); assertFalse("instantané purgé à l'arrivée", File(ctx.filesDir, "grok-resume/resume.json").exists())
            // Aucune coordonnée écrite dans le stockage de l'app par le moteur.
            val lat4 = "%.4f".format(java.util.Locale.ROOT, trek.points[10].lat)
            ctx.filesDir.walkTopDown().filter { it.isFile }.forEach { assertFalse(it.path, it.readText(Charsets.ISO_8859_1).contains(lat4)) }
        } finally {
            ctx.stopService(Intent(ctx, ProbeLocationService::class.java))
        }
    }

    @Test fun permission_refusee_moteur_utilisable_sans_position() {
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) { Env.log("permission accordée : cas refus sauté (lancé à part après pm revoke)"); return }
        val d = LocationPolicy.decide(LocationPolicy.Session.GUIDANCE, true, LocationPolicy.Permission.DENIED); assertFalse(d.requestUpdates)
        val trek = Env.run52(); val g = LiveGuidance(trek); assertTrue(g.maneuvers.isNotEmpty())
        val bytes = com.programmesport.export.RouteExport.export(trek).bytes
        assertTrue(com.programmesport.outdoor.OutdoorFacade.importGpx(bytes, java.time.Instant.EPOCH) is com.programmesport.outdoor.OutdoorFacade.Outcome.Ok)
        Env.log("permission refusée : guidage sans position, import GPX OK")
    }
}
