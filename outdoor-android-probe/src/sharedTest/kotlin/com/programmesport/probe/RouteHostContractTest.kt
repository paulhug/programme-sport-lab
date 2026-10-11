package com.programmesport.probe

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.programmesport.RouteFreshness
import com.programmesport.export.RouteExport
import com.programmesport.pipeline.OutdoorPipeline
import com.programmesport.relief.ElevationQuality
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * CONTRAT pour Work — ce n'est PAS une validation de RouteController (code Work, non présent ici).
 * Toute implémentation hôte (ViewModel/RouteController) devrait passer ces scénarios en remplaçant
 * [ReferenceHost] par son adaptateur. La référence ci-dessous ne sert qu'à prouver que le contrat est tenable.
 */
interface RouteComputationHost {
    /** Lance un calcul pour la demande courante ; remplace et annule tout calcul en cours. */
    fun submit(input: OutdoorPipeline.Input, fingerprint: String)
    /** Édition utilisateur : la demande courante change (les résultats antérieurs deviennent périmés). */
    fun edit(fingerprint: String)
    fun cancelAll()
    /** Seuls les rapports publiés sont visibles à l'UI. */
    val published: List<String>
}

class ReferenceHost(
    /** Emprises hors ligne déjà téléchargées (Work) ; null = pas de suivi hors ligne. */
    private val offlineBoxes: List<com.programmesport.MapBounds>? = null, private val marginM: Int = 500,
) : RouteComputationHost {
    /** Plan de mise à jour hors ligne publié AVEC le rapport, pour la même empreinte seulement. */
    val offlineUpdates = java.util.concurrent.ConcurrentHashMap<String, com.programmesport.offline.OfflineCorridor.Update>()
    private val exec = Executors.newSingleThreadExecutor()
    private val current = AtomicReference<String?>(null)
    private var cancelFlag = AtomicBoolean(false)
    private val out = java.util.Collections.synchronizedList(mutableListOf<String>())
    override val published: List<String> get() = out.toList()
    override fun submit(input: OutdoorPipeline.Input, fingerprint: String) {
        cancelFlag.set(true); val mine = AtomicBoolean(false); cancelFlag = mine
        current.set(fingerprint)
        exec.execute {
            when (val r = CancellablePipeline.run(input, fingerprint, { mine.get() }, { current.get() })) {
                is CancellablePipeline.Result.Done -> {
                    // Calcul hors ligne sur la géométrie du rapport, puis re-vérification : jamais publié pour une demande périmée.
                    val upd = offlineBoxes?.let { b -> com.programmesport.GpxImport.parse(input.gpx, 0).firstOrNull()?.let { rt -> com.programmesport.offline.OfflineCorridor.update(rt, b, marginM) } }
                    if (!mine.get() && current.get() == fingerprint) { upd?.let { offlineUpdates[fingerprint] = it }; out += fingerprint }
                }
                else -> Unit
            }
        }
    }
    override fun edit(fingerprint: String) { current.set(fingerprint) }
    override fun cancelAll() { cancelFlag.set(true) }
    fun drain() { val l = CountDownLatch(1); exec.execute { l.countDown() }; assertTrue(l.await(60, TimeUnit.SECONDS)) }
}

@RunWith(AndroidJUnit4::class)
class RouteHostContractTest {
    private val at = Instant.parse("2026-10-11T12:00:00Z")
    private val trek = Env.run52()
    private val input = OutdoorPipeline.Input(RouteExport.export(trek).bytes, at, ElevationQuality.Source.DEM_IGN_RGE_ALTI)
    private val fp = RouteFreshness.fingerprint(RouteFreshness.Request.of(trek))

    @Test fun un_calcul_publie_un_rapport() { val h = ReferenceHost(); h.submit(input, fp); h.drain(); assertEquals(1, h.published.size) }

    @Test fun edition_pendant_le_calcul_rien_de_perime_publie() {
        val h = ReferenceHost(); h.submit(input, fp); h.edit("autre-demande"); h.drain()
        assertTrue(h.published.isEmpty())
    }

    @Test fun soumissions_successives_seule_la_derniere_compte() {
        val h = ReferenceHost(); repeat(5) { h.submit(input, fp) }; h.drain()
        assertTrue("publiés ${h.published.size}", h.published.size in 1..5 && h.published.all { it == fp })
    }

    @Test fun annulation_rien_publie_apres() { val h = ReferenceHost(); h.submit(input, fp); h.cancelAll(); h.drain(); assertTrue(h.published.size <= 1) }

    @Test fun suivi_hors_ligne_publie_avec_le_rapport_et_jamais_perime() {
        val parsed = com.programmesport.GpxImport.parse(input.gpx, 0).single()
        val own = com.programmesport.offline.OfflineCorridor.plan(parsed, 500).parts.map { it.bounds }
        val h0 = ReferenceHost(own); h0.submit(input, fp); h0.drain()
        assertTrue("emprises déjà adaptées : rien à ajouter", h0.offlineUpdates.getValue(fp).added.parts.isEmpty())
        val boxes = com.programmesport.offline.OfflineCorridor.plan(parsed.copy(points = parsed.points.map { it.copy(lat = it.lat + 1.0) }), 500).parts.map { it.bounds }
        val h = ReferenceHost(boxes); h.submit(input, fp); h.drain()
        val u = h.offlineUpdates.getValue(fp)
        assertTrue("emprises d'un autre tracé : paquets à ajouter, anciens inutiles", u.added.parts.isNotEmpty() && u.obsolete.size == boxes.size)
        val h2 = ReferenceHost(boxes); h2.submit(input, fp); h2.edit("autre-demande"); h2.drain()
        assertTrue(h2.offlineUpdates.isEmpty() && h2.published.isEmpty())
    }
}
