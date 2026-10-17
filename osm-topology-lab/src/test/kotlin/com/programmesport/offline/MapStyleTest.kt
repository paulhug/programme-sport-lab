package com.programmesport.offline

import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Style MapLibre candidat (docs/grok/maplibre) vérifié contre NOS archives : couches, champs et valeurs de filtres réellement présents. */
class MapStyleTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "docs/grok").isDirectory }
    private val style = Json.parseToJsonElement(File(root, "docs/grok/maplibre/outdoor-style.json").readText()).jsonObject
    private val monaco = PmTiles.open(File(javaClass.getResource("/tiles/monaco-z14.pmtiles")!!.toURI()))
    private fun fieldsOf(t: PmTiles) = Json.parseToJsonElement(t.metadataJson()).jsonObject["vector_layers"]!!.jsonArray.associate { l ->
        l.jsonObject["id"]!!.jsonPrimitive.content to (l.jsonObject["fields"] as JsonObject).keys }
    private fun gets(e: JsonElement): List<String> = when (e) {
        is JsonArray -> (if (e.size == 2 && (e[0] as? JsonPrimitive)?.content == "get" && e[1] is JsonPrimitive) listOf(e[1].jsonPrimitive.content) else emptyList()) + e.flatMap(::gets)
        is JsonObject -> e.values.flatMap(::gets); else -> emptyList() }
    /** Valeurs comparées à `class`/`subclass` dans un filtre (==, in literal). */
    private fun classValues(e: JsonElement, key: String): List<String> = when (e) {
        is JsonArray -> {
            val op = (e.getOrNull(0) as? JsonPrimitive)?.content; val isKey = (e.getOrNull(1) as? JsonArray)?.let { it.size == 2 && it[1].jsonPrimitive.content == key } == true
            val here = if (isKey && op == "==") listOf(e[2].jsonPrimitive.content) else if (isKey && op == "in") (e[2] as JsonArray)[1].jsonArray.map { it.jsonPrimitive.content } else emptyList()
            here + e.flatMap { classValues(it, key) } }
        else -> emptyList() }

    @Test fun `style - structure, sources, polices, attribution, couches existantes et champs connus`() {
        assertEquals(8, style["version"]!!.jsonPrimitive.content.toInt())
        val layers = style["layers"]!!.jsonArray.map { it.jsonObject }
        assertEquals("identifiants uniques", layers.size, layers.map { it["id"]!!.jsonPrimitive.content }.toSet().size)
        assertTrue(style["sources"]!!.jsonObject["outdoor"]!!.jsonObject["attribution"]!!.jsonPrimitive.content.let { "OpenStreetMap" in it && "OpenMapTiles" in it })
        assertTrue(style["glyphs"]!!.jsonPrimitive.content.contains("{fontstack}"))
        val fields = fieldsOf(monaco)
        layers.filter { it["source"]?.jsonPrimitive?.content == "outdoor" }.forEach { l ->
            val sl = l["source-layer"]!!.jsonPrimitive.content; val id = l["id"]!!.jsonPrimitive.content
            assertTrue("$id : couche $sl absente de l'archive", sl in fields)
            gets(l).forEach { f -> assertTrue("$id : champ $f absent de $sl ${fields[sl]}", f in fields[sl]!! || f == "name") }
            (l["layout"] as? JsonObject)?.get("text-font")?.jsonArray?.forEach { assertTrue(it.jsonPrimitive.content in setOf("Noto Sans Regular", "Noto Sans Bold")) }
        }
        val c = layers.single { it["id"]!!.jsonPrimitive.content == "contours" }
        assertEquals("courbes : réservées, désactivées", "none", c["layout"]!!.jsonObject["visibility"]!!.jsonPrimitive.content)
    }

    @Test fun `style - valeurs de filtres presentes dans les tuiles reelles (Andorre si disponible, sinon Monaco)`() {
        val f = File(System.getProperty("user.home"), "data/osm/andorra-z14.pmtiles")
        val t = if (f.isFile) PmTiles.open(f) else monaco
        val seen = HashMap<String, MutableMap<String, MutableSet<String>>>()
        t.entries().forEach { e -> val (z, x, y) = PmTiles.idToZxy(e.tileId)
            val raw = t.tile(z, x, y)!!; val mvt = if (t.header.tileCompression == 2) java.util.zip.GZIPInputStream(raw.inputStream()).readBytes() else raw
            MvtInspect.layers(mvt).forEach { l -> l.values.forEach { (k, v) -> seen.getOrPut(l.name) { HashMap() }.getOrPut(k) { HashSet() } += v } } }
        val trans = seen["transportation"]!!
        println("STYLE transportation class=${trans["class"]?.sorted()} subclass=${trans["subclass"]?.sorted()}")
        val outdoor = listOf("track", "path"); outdoor.forEach { assertTrue("$it absent des tuiles", it in trans["class"]!!) }
        // Toute valeur de filtre class du style doit être une valeur que tilemaker PEUT écrire (vue ici ou listée dans le schéma).
        val schema = setOf("motorway", "trunk", "primary", "secondary", "tertiary", "minor", "service", "track", "path", "rail", "wood", "grass", "farmland", "rock", "ice", "sand")
        style["layers"]!!.jsonArray.forEach { l -> classValues(l, "class").forEach { v -> assertTrue("valeur $v inconnue", v in schema) } }
    }

    @Test fun `surcouche GeoJSON - troncons non relies, depart, arrivee, manoeuvres, coupure a 180 degres`() {
        val a = (0..40).map { GeoPoint(43.73 + it * 2e-4, 7.42) }; val b = (0..40).map { GeoPoint(43.74, 7.43 + it * 2e-4) }
        val r = RunningRoute("r", "r", a.first(), a + b, 0.0, null, null, mode = RunMode.ROAD, computedAt = 0, segments = listOf(a, b),
            travel = TravelMode.RUN, closed = false, source = "test", shape = RouteShape.ORDERED)
        val gj = RouteOverlay.geoJson(r); val feats = gj["features"]!!.jsonArray.map { it.jsonObject }
        fun kind(f: JsonObject) = f["properties"]!!.jsonObject["kind"]!!.jsonPrimitive.content
        assertEquals(2, feats.count { kind(it) == "leg" }); assertEquals(1, feats.count { kind(it) == "start" }); assertEquals(1, feats.count { kind(it) == "finish" })
        assertTrue(feats.any { kind(it) == "maneuver" && it["properties"]!!.jsonObject["maneuver"]!!.jsonPrimitive.content == "LEG_GAP" })
        val am = (0..40).map { GeoPoint(-17.0, 179.8 + it * 0.01).let { p -> if (p.lon > 180) GeoPoint(p.lat, p.lon - 360) else p } }
        val ra = r.copy(points = am, segments = listOf(am), origin = am.first())
        val leg = RouteOverlay.geoJson(ra)["features"]!!.jsonArray.first().jsonObject
        assertEquals("MultiLineString", leg["geometry"]!!.jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test fun `exemple publie - run52 (IGN, legs 1-2) regenere a l'identique`() {
        fun coords(f: File) = Json.parseToJsonElement(f.readText()).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
            .map { GeoPoint(it.jsonArray[1].jsonPrimitive.content.toDouble(), it.jsonArray[0].jsonPrimitive.content.toDouble()) }
        val legs = (1..2).map { coords(File(root, "connectors/src/test/resources/run52-public-trek/leg-$it.json")) }
        val route = RunningRoute("run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 0.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, travel = TravelMode.WALK, closed = false, source = "IGN", shape = RouteShape.ORDERED)
        val out = File(root, "docs/grok/maplibre/sample-route-overlay.geojson"); val txt = RouteOverlay.geoJson(route).toString() + "\n"
        if (!out.isFile || System.getProperty("regen") == "1") out.writeText(txt)
        assertEquals("exemple à jour", txt, out.readText())
    }
}
