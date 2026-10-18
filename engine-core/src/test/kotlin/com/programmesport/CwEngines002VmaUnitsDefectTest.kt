package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/**
 * CW-ENGINES-002 — DÉFAUT DE SÉCURITÉ DÉMONTRÉ, NON CORRIGÉ dans ce lot (décision requise).
 *
 * RunTrainingZones traite `ShuttleBenchmark.speed(palier)` comme des m/s, alors que cette
 * fonction rend des km/h (8,0 + 0,5 × palier, protocole Luc Léger) : `ShuttleBenchmark.count`
 * (speed × 60 / 72 navettes de 20 m par minute) et `RunningPrograms` (3600 / speed = s/km)
 * l'utilisent en km/h. Le Cooper (`distance × 105 / 12 000`) donne de même une « VMA » de
 * 22,75 m/s pour 2600 m (vitesse moyenne réelle : 3,61 m/s).
 * Effet observé sur le moteur réel : VMA depuis un Léger palier 6 → fractionné prescrit à
 * 87–99 s/km ; depuis un Cooper 2600 m → 42–48 s/km.
 *
 * Non corrigé ici : la correction déplace toutes les allures tempo/seuil/fractionnés/VMA de
 * la matrice golden (160 scénarios « Zones issues du test Luc Léger ») et l'attente existante
 * de RunTrainingZonesTest (`2800 × 105 / 12 000`) ; or le golden ne doit être ni réenregistré
 * ni assoupli, et le coefficient Cooper voulu (105 % de la vitesse moyenne ?) est une règle
 * physiologique à confirmer. Retirer @Ignore : ce test échoue sur le moteur actuel.
 */
class CwEngines002VmaUnitsDefectTest {
    private val S = CwEngines002Scenarios

    @Ignore("CW-ENGINES-002 : défaut d'unité VMA démontré, correction soumise à décision (golden, règle Cooper)")
    @Test fun LegerVmaUsesTheStageSpeedInKmPerHour() {
        val ref = RunTrainingZones.fromShuttle(6, 9, S.NOW)!!
        assertEquals(ShuttleBenchmark.speed(6), ref.vmaKmh, 1e-9)
        val plan = RunSessionsOnDemand.explain(S.pack, S.input(S.history), listOf(S.leger()), S.NOW, RunSessionsOnDemand.Kind.VMA, 60).report.plan!!
        val fastest = plan.steps.filter { it.exercise == "run" }.mapNotNull { it.paceLow }.minOrNull()!!
        // Allure la plus rapide possible à 105 % de la VMA du palier, en s/km.
        assertTrue("allure prescrite $fastest s/km", fastest >= (1000.0 / (1.05 * ShuttleBenchmark.speed(6) / 3.6)).toInt() - 1)
    }

    @Ignore("CW-ENGINES-002 : défaut d'unité VMA démontré, correction soumise à décision (golden, règle Cooper)")
    @Test fun CooperVmaStaysInTheOrderOfTheMeasuredMeanSpeed() {
        val ref = RunTrainingZones.fromCooper(2600.0, S.NOW)!!
        val meanMs = 2600.0 / 720.0
        // Une VMA estimée ne peut pas valoir plusieurs fois la vitesse moyenne tenue 12 minutes.
        assertTrue("VMA ${ref.vmaMs} m/s pour une moyenne de $meanMs m/s", ref.vmaMs < meanMs * 1.5)
    }
}
