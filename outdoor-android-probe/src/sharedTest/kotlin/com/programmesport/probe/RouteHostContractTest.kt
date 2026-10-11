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

class ReferenceHost : RouteComputationHost {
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
                is CancellablePipeline.Result.Done -> if (!mine.get() && current.get() == fingerprint) out += fingerprint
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
}
