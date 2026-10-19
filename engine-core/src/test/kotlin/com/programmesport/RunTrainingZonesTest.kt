package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * RunTrainingZones + RunSessions — P0 famille 2 : zones de course dérivées UNIQUEMENT d'un
 * test valide (aucune VMA inventée), types de séances manquants (seuil, tempo, fractionnés,
 * VMA, sortie longue, côtes) avec toute portion courue chiffrée, refus honnête sans test,
 * conversion tapis.
 */
class RunTrainingZonesTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val equipment = pack.equipment.map { it.copy(confirmed = true) }

    private fun runGoal() = Goal(
        "g", "Course \u00b7 10 km", "run", "run_10k_seconds", 2400.0, "s", 1.2, null, GoalStatus.ACTIVE, now, now, lowerIsBetter = true,
    )

    private fun input(goals: List<Goal> = listOf(runGoal())) =
        Input(emptyList(), goals, emptyList(), equipment, Settings(easyPace = 390))

    private fun legerResult(at: Long, stage: Int, shuttle: Int = 1): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(stage, shuttle)
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = (s.total * 20.0 / ShuttleBenchmark.speed(stage)),
            distanceM = s.total * 20.0, lowerIsBetter = false,
            shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    private fun cooperResult(at: Long, distanceM: Double): TestResult {
        val p = pack.tests.first { it.id == "cooper_720" }
        return TestResult(
            "co-$at", p.id, distanceM, at, true, true, attempt = "co-$at", context = "standardized",
            version = p.version, seconds = 720.0, distanceM = distanceM, lowerIsBetter = false,
            conditions = BenchmarkConditions("Piste mesur\u00e9e", warmupDose = 2, course = BenchmarkCourse("track", true, true, 300, 420)),
        )
    }

    // ——— Zones ———

    @Test
    fun `vma depuis luc leger - dernier palier entierement reussi, km h en m s, mesure`() {
        // Politique Android canonique (programme-sport 15a15423) : la VMA est la vitesse du
        // dernier palier ENTIÈREMENT réussi ; ShuttleBenchmark.speed rend des km/h (8 + 0,5 ×
        // palier), la VMA est stockée en m/s.
        val partial = RunTrainingZones.fromShuttle(8, 1, now - day)
        assertNotNull(partial)
        assertEquals(ShuttleBenchmark.speed(7) / 3.6, partial!!.vmaMs, 1e-9)
        assertEquals(ShuttleBenchmark.speed(7), partial.vmaKmh, 1e-9)
        assertFalse("palier réussi = mesure, pas estimation", partial.estimated)
        assertTrue(partial.basis.contains("dernier palier enti\u00e8rement r\u00e9ussi 7"))
        val full = RunTrainingZones.fromShuttle(8, ShuttleBenchmark.count(8), now - day)!!
        assertEquals(ShuttleBenchmark.speed(8), full.vmaKmh, 1e-9)
        assertNull("aucun palier entièrement réussi : aucune VMA", RunTrainingZones.fromShuttle(1, 1, now - day))
        assertNull(RunTrainingZones.fromShuttle(0, 1, now - day))
        assertNull(RunTrainingZones.fromShuttle(8, ShuttleBenchmark.count(8) + 1, now - day))
    }

    @Test
    fun `cooper - estimation separee, jamais une zone prescrite`() {
        // Politique de prescription : aucune zone dérivée d'un Cooper (décision produit).
        assertNull(RunTrainingZones.fromCooper(2800.0, now - day))
        // Estimation (séparée) : VO2max = (d − 504,9) / 44,73 (Cooper, JAMA 1968) ;
        // VMA (km/h) = VO2max / 3,5 (Léger & Mercier, Sports Med 1984) ; m/s = km/h / 3,6.
        val e = CooperEstimate.estimate(2800.0)!!
        val vo2max = (2800.0 - 504.9) / 44.73
        assertEquals(vo2max, e.vo2max, 1e-9)
        assertEquals(vo2max / 3.5 / 3.6, e.vmaMs, 1e-9)
        assertTrue("ordre de la vitesse moyenne tenue 12 min", e.vmaMs in (2800.0 / 720.0)..(2800.0 / 720.0 * 1.2))
        assertTrue(e.withinValidity)
        assertNull("distance sous l'ordonnée à l'origine de Cooper : aucune estimation", CooperEstimate.estimate(500.0))
        assertNull(CooperEstimate.estimate(Double.NaN))
    }

    @Test
    fun `sans test valide - aucune zone, raison exacte, jamais inventee`() {
        val (ref, reason) = RunTrainingZones.applicable(pack, emptyList(), now)
        assertNull(ref)
        assertNotNull(reason)
        assertTrue(reason!!.contains("aucune zone"))
        // Test périmé : refusé aussi.
        val stale = legerResult(now - 40L * day, 8)
        val (refStale, reasonStale) = RunTrainingZones.applicable(pack, listOf(stale), now)
        assertNull(refStale)
        assertNotNull(reasonStale)
    }

    @Test
    fun `fenetres d allure - ordre correct, conversions tapis coherentes`() {
        val ref = RunTrainingZones.fromShuttle(8, ShuttleBenchmark.count(8), now - day)!! // palier 8 complet : 12,0 km/h
        val endurance = RunTrainingZones.paceWindow(ref, RunTrainingZones.ZoneKind.ENDURANCE)!!
        val vma = RunTrainingZones.paceWindow(ref, RunTrainingZones.ZoneKind.VMA)!!
        // L'endurance est plus lente (s/km plus grand) que la VMA.
        assertTrue(endurance.slowestSecondsPerKm > vma.fastestSecondsPerKm)
        // Conversion : allure s/km ↔ km/h cohérente.
        assertEquals(12.0, ref.vmaKmh, 0.01)
        assertEquals(4.0, RunTrainingZones.kmh(900), 1e-9) // 900 s/km = 4 km/h
        assertEquals(900, RunTrainingZones.secondsPerKm(4.0))
        assertNull("km/h invalide : null", RunTrainingZones.secondsPerKm(0.0))
        // Labels chiffrés.
        assertTrue(endurance.labelFr().contains("/km"))
        assertTrue(endurance.labelFr().contains("km/h"))
    }

    @Test
    fun `leger complet prime sur cooper estimation`() {
        val leger = legerResult(now - 2L * day, 8)
        val cooper = cooperResult(now - day, 2800.0)
        val (ref, _) = RunTrainingZones.applicable(pack, listOf(cooper, leger), now)
        assertNotNull(ref)
        assertFalse("le Luc Léger complet prime", ref!!.estimated)
    }

    // ——— Séances ———

    @Test
    fun `sans reference - refus honnete, aucune seance d'allure inventee`() {
        val report = RunSessions.build(pack, input(), emptyList(), now, RunSessions.Kind.THRESHOLD)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("aucune allure sp\u00e9cifique") || it.contains("test") })
    }

    @Test
    fun `seuil - toute portion courue chiffree depuis le test, echauffement et cooldown compris`() {
        val leger = legerResult(now - 2L * day, 8)
        val report = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.THRESHOLD)
        val plan = requireNotNull(report.plan) { "attendu un plan, blockers=${report.blockers}" }
        // Chaque step run porte une fenêtre chiffrée.
        plan.steps.filter { it.exercise == "run" }.forEach { s ->
            assertNotNull("allure manquante sur ${s.id}", s.paceLow)
            assertNotNull(s.paceHigh)
            assertTrue(s.paceLow!! > 0 && s.paceHigh!! >= s.paceLow!!)
        }
        // Le travail est au seuil : 2 × 10 min, repos 90 s.
        val main = plan.steps.single { it.block == Block.MAIN }
        assertEquals(2, main.sets)
        assertEquals(600, main.seconds)
        assertEquals(90, main.rest)
        assertTrue(Validator(pack).errors(plan, equipment).isEmpty())
        assertTrue(plan.reasons.any { it.contains("Luc Léger") })
    }

    @Test
    fun `fractionnes courts et longs - fenetres vma et seuil sourcees, jamais sprint invente`() {
        val leger = legerResult(now - day, 8)
        val short = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.SHORT_INTERVALS)
        val shortPlan = requireNotNull(short.plan)
        val shortMain = shortPlan.steps.single { it.block == Block.MAIN }
        assertEquals(8, shortMain.sets)
        assertEquals(45, shortMain.seconds)
        assertTrue(shortMain.instruction.contains("VMA"))
        val long = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.LONG_INTERVALS)
        val longMain = requireNotNull(long.plan).steps.single { it.block == Block.MAIN }
        assertEquals(4, longMain.sets)
        assertEquals(240, longMain.seconds)
    }

    @Test
    fun `sortie longue - endurance fondamentale chiffree, aucune acceleration finale`() {
        val leger = legerResult(now - day, 8)
        val report = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.LONG_RUN)
        val main = requireNotNull(report.plan) { "LONG_RUN, blockers=${report.blockers}" }.steps.single { it.block == Block.MAIN }
        assertEquals(70 * 60, main.seconds)
        assertTrue(main.instruction.contains("aucune acc\u00e9l\u00e9ration") || main.instruction.contains("ni acc\u00e9l\u00e9ration"))
        assertTrue(Validator(pack).errors(requireNotNull(report.plan), equipment).isEmpty())
    }

    @Test
    fun `cotes - refus honnete sans donnee de terrain, aucune invention de relief`() {
        val leger = legerResult(now - day, 8)
        val report = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.HILLS)
        assertNull("aucune s\u00e9ance de c\u00f4tes sans relief connu", report.plan)
        assertTrue(report.blockers.any { it.contains("relief") })
    }

    @Test
    fun `restriction course - refus, aucune seance dangereuse`() {
        val leger = legerResult(now - day, 8)
        val pain = listOf(Pain("p", "genou", "left", null, now, "seance", setOf("no_run")))
        val report = RunSessions.build(pack, input().copy(pain = pain), listOf(leger), now, RunSessions.Kind.TEMPO)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("course") })
    }

    @Test
    fun `cooper seul - refus honnete, le test reste un resultat reel`() {
        // Politique Android : un Cooper enregistré n'ouvre aucune allure ; la raison le dit.
        val cooper = cooperResult(now - day, 2800.0)
        val (ref, reason) = RunTrainingZones.applicable(pack, listOf(cooper), now)
        assertNull(ref)
        assertTrue(reason!!.contains("La conversion Cooper en zones n\u2019est pas qualifi\u00e9e"))
        val report = RunSessions.build(pack, input(), listOf(cooper), now, RunSessions.Kind.TEMPO)
        assertNull(report.plan)
        assertTrue(report.blockers.any { it.contains("Cooper") })
        // Le Cooper reste un vrai résultat de test : un objectif Cooper le lit tel quel.
        assertEquals(2800.0, cooper.value, 0.0)
    }

    @Test
    fun `determinisme - meme entree, meme seance`() {
        val leger = legerResult(now - day, 8)
        val a = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.VMA)
        val b = RunSessions.build(pack, input(), listOf(leger), now, RunSessions.Kind.VMA)
        assertEquals(a.plan, b.plan)
    }
}
