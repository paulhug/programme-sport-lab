package com.programmesport.probe

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.programmesport.multisport.Discipline
import com.programmesport.multisport.GeometryOrigin
import com.programmesport.multisport.GpxFormatAdapt
import com.programmesport.multisport.Itinerary
import com.programmesport.multisport.Segment
import com.programmesport.multisport.Transition
import com.programmesport.GeoPoint
import com.programmesport.place.GeoNamesIndex
import com.programmesport.place.PlaceIndexStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Packs versionnés dans le répertoire privé de l'app (Context.filesDir) et export GPX découpé, sur runtime Android. */
@RunWith(AndroidJUnit4::class)
class PlaceIndexStoreProbeTest {
    @Test fun packs_dans_filesDir_installation_corruption_retour_arriere() {
        fun lines(n: String) = Env.asset("geonames/$n").lineSequence()
        val b = ByteArrayOutputStream().also { o -> GeoNamesIndex.build(listOf("FJ" to lines("fixture-FJ.tsv").filter { it.isNotBlank() }),
            GeoNamesIndex.adminNames(lines("admin1.txt")), GeoNamesIndex.adminNames(lines("admin2.txt")), GeoNamesIndex.countryNames(lines("countryInfo.txt")), o) }.toByteArray()
        val dir = File(ApplicationProvider.getApplicationContext<Context>().filesDir, "place-index").apply { deleteRecursively() }
        val s = PlaceIndexStore(dir)
        fun m(v: Int) = PlaceIndexStore.PackMeta("FJ", v, PlaceIndexStore.sha256(b), b.size.toLong(), LocalDate.parse("2026-10-11"), "x", "CC BY 4.0", PlaceIndexStore.GEONAMES_ATTRIBUTION_FR)
        assertTrue(s.install(ByteArrayInputStream(b), m(1)) is PlaceIndexStore.Install.Installed)
        assertTrue(s.install(ByteArrayInputStream(b), m(2)) is PlaceIndexStore.Install.Installed)
        assertTrue(s.open().indexes.getValue("FJ").find("Suva", 5).isNotEmpty())
        File(dir, "packs/FJ/2.gnx").appendBytes(byteArrayOf(1))
        assertEquals(PlaceIndexStore.Health.CORRUPT, s.open().health["FJ"])
        assertTrue(s.rollback("FJ")); assertEquals(PlaceIndexStore.Health.OK, s.open().health["FJ"])
    }

    @Test fun swimrun_64_manches_export_en_parties() {
        val segs = List(64) { i -> Segment("s${i + 1}", if (i % 2 == 0) Discipline.RUN else Discipline.SWIM_OPEN_WATER,
            listOf(List(30) { k -> GeoPoint(58.0 + i * 0.01 + k * 0.00003, 11.0 + k * 0.0001) }), GeometryOrigin.IMPORTED) }
        val it0 = Itinerary("sr", "Swimrun", segs, List(63) { i -> Transition("t${i + 1}", segs[i + 1].geometry[0][0]) })
        val back = GpxFormatAdapt.readParts(GpxFormatAdapt.writeParts(it0).map { it.bytes }, 0).itinerary!!
        assertEquals(64, back.segments.size); assertEquals(63, back.transitions.count { it.location != null })
    }
}
