package com.programmesport

import org.junit.Assert.*
import org.junit.Test

/**
 * Contre-tests famille 1 P2 : profil sportif déclaratif.
 * Inconnu ≠ supposition ; niveau = formulation, jamais intensité ; voulu ≠ dette.
 */
class AthleteProfileTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    @Test
    fun `profil - declarations valides acceptees, inconnues restent inconnues`() {
        val (p, errors) = AthleteProfile.of(
            pack, age = 42,
            disciplines = listOf(
                AthleteProfile.DisciplineProfile("run", AthleteProfile.DeclaredLevel.REGULAR, 3),
                AthleteProfile.DisciplineProfile("swim", null, null),
            ),
        )
        assertNull(errors.toString(), errors.takeIf { it.isNotEmpty() })
        val profile = p!!
        assertEquals(42, profile.age)
        assertEquals(AthleteProfile.DeclaredLevel.REGULAR, profile.levelOf("run"))
        assertNull("natation non déclarée = inconnue", profile.levelOf("swim"))
        assertNull("vélo jamais déclaré = inconnu, jamais une supposition", profile.levelOf("bike"))
        assertTrue(profile.describeFr("run").contains("Régulier"))
        assertTrue(profile.describeFr("run").contains("jamais l'intensité"))
        assertTrue(profile.describeFr("bike").contains("aucune supposition"))
    }

    @Test
    fun `profil - valeurs invalides refusees avec la raison, jamais corrigees`() {
        val (p1, e1) = AthleteProfile.of(pack, age = -5, disciplines = emptyList())
        assertNull(p1)
        assertTrue(e1.any { it.contains("Âge déclaré invalide") })
        val (p2, e2) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(AthleteProfile.DisciplineProfile("run", null, 0)),
        )
        assertNull(p2)
        assertTrue(e2.any { it.contains("Séances/semaine déclarées invalides") })
        val (p3, e3) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(
                AthleteProfile.DisciplineProfile("foot", null, 2),
            ),
        )
        assertNull(p3)
        assertTrue(e3.any { it.contains("inconnue du pack") })
        val (p4, e4) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(
                AthleteProfile.DisciplineProfile("run", null, 2),
                AthleteProfile.DisciplineProfile("run", null, 3),
            ),
        )
        assertNull(p4)
        assertTrue(e4.any { it.contains("en double") })
    }

    @Test
    fun `declare vs observe - constat seul, jamais une dette ni un rattrapage`() {
        val (p, _) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(AthleteProfile.DisciplineProfile("run", null, 3)),
        )
        val oneRun = listOf(
            Activity("r1", "run", now - 3L * day, "UTC", duration = 2400, sources = emptyList()),
        )
        val notices = AthleteProfile.declaredVsObserved(p!!, Input(oneRun, emptyList(), emptyList(), emptyList(), Settings()), now)
        assertEquals(1, notices.size)
        assertTrue(notices[0].contains("1 séance(s) observée(s)"))
        assertTrue("le constat exclut explicitement la dette", notices[0].contains("aucune séance de rattrapage"))
    }

    @Test
    fun `declare vs observe - activites annulees et futures ne comptent pas`() {
        val (p, _) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(AthleteProfile.DisciplineProfile("bike", null, 2)),
        )
        val acts = listOf(
            Activity("ok", "bike", now - 2L * day, "UTC", duration = 3600, sources = emptyList()),
            Activity("cancelled", "bike", now - 1L * day, "UTC", duration = 3600, sources = emptyList())
                .copy(state = ActivityState.CANCELLED),
            Activity("future", "bike", now + 2L * day, "UTC", duration = 3600, sources = emptyList())
                .copy(state = ActivityState.PLANNED),
            Activity("old", "bike", now - 20L * day, "UTC", duration = 3600, sources = emptyList()),
        )
        val notices = AthleteProfile.declaredVsObserved(p!!, Input(acts, emptyList(), emptyList(), emptyList(), Settings()), now)
        assertTrue("seule la séance récente et réalisée compte", notices[0].startsWith("bike : 1 séance(s)"))
    }

    @Test
    fun `declare vs observe - sans rythme declare, constat neutre`() {
        val (p, _) = AthleteProfile.of(
            pack, age = null,
            disciplines = listOf(AthleteProfile.DisciplineProfile("swim", AthleteProfile.DeclaredLevel.DISCOVERY, null)),
        )
        val notices = AthleteProfile.declaredVsObserved(p!!, Input(emptyList(), emptyList(), emptyList(), emptyList(), Settings()), now)
        assertTrue(notices[0].contains("rythme visé non déclaré"))
        assertTrue(notices[0].contains("aucune action dérivée"))
    }
}
