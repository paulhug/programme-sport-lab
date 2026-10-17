package com.programmesport.topology

import com.programmesport.GeoPoint
import com.programmesport.RouteMath
import java.util.ArrayDeque
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.double

/**
 * Témoin topologique, pas un itinéraire. À partir d'un extrait OSM déjà en mémoire, dit si un autre
 * passage relie deux nœuds sans emprunter les voies exclues (celles déjà choisies).
 *
 * La proximité ne compte pas : seuls des nœuds OSM partagés relient deux voies.
 * Un `highway=path` sans `foot=yes|designated|permissive` n'est pas un passage prouvé.
 * Une interdiction explicite (`foot`/`access` = no ou private) n'est pas contournée.
 * Le résultat ne contient pas de géométrie à suivre et ne dit pas qu'un passage est sûr.
 */
object FootCorridor {
    enum class Link { PROVEN_FOOT_LINK, UNPROVEN_FOOT_LINK, RESTRICTED_FOOT_LINK, NO_OTHER_LINK }

    data class Probe(
        val link: Link,
        val witnessWayIds: List<Long>,
        val witnessLengthM: Double?,
        val noteFr: String,
    )

    private data class Seg(val wayId: Long, val to: Long, val lengthM: Double, val kind: Kind)
    private enum class Kind { PROVEN, UNPROVEN, RESTRICTED }

    fun probe(json: String, fromNode: Long, toNode: Long, excludedWayIds: Set<Long> = emptySet()): Probe {
        require(json.length <= 8 * 1024 * 1024)
        if (fromNode == toNode) return Probe(Link.NO_OTHER_LINK, emptyList(), null, "Départ et arrivée sont le même nœud : pas d'alternative à chercher.")
        val elements = Json.parseToJsonElement(json).jsonObject["elements"]!!.jsonArray
        require(elements.size <= 30_000)
        val adj = HashMap<Long, MutableList<Seg>>()
        var known = false
        for (element in elements) {
            val e = element.jsonObject
            if (e["type"]?.jsonPrimitive?.content != "way") continue
            val id = e["id"]!!.jsonPrimitive.long
            if (id in excludedWayIds) continue
            val nodes = e["nodes"]?.jsonArray ?: continue
            val geometry = e["geometry"]?.jsonArray ?: continue
            if (nodes.size != geometry.size || nodes.size < 2) continue
            val tags = e["tags"]?.jsonObject?.mapValues { (_, v) -> v.jsonPrimitive.content }.orEmpty()
            val kind = kind(tags) ?: continue
            val ids = nodes.map { it.jsonPrimitive.long }
            val pts = geometry.map { g ->
                val o = g.jsonObject
                GeoPoint(o["lat"]!!.jsonPrimitive.double, o["lon"]!!.jsonPrimitive.double)
            }
            if (pts.any { !it.valid() }) continue
            if (fromNode in ids || toNode in ids) known = true
            for (i in 0 until ids.lastIndex) {
                val len = RouteMath.distance(pts[i], pts[i + 1])
                adj.getOrPut(ids[i]) { mutableListOf() }.add(Seg(id, ids[i + 1], len, kind))
                adj.getOrPut(ids[i + 1]) { mutableListOf() }.add(Seg(id, ids[i], len, kind))
            }
        }
        if (fromNode !in adj && !known) return Probe(Link.NO_OTHER_LINK, emptyList(), null, "Nœud de départ absent des voies non exclues de l'extrait.")
        val proven = search(adj, fromNode, toNode, setOf(Kind.PROVEN))
        if (proven != null) return done(Link.PROVEN_FOOT_LINK, proven, "Un passage à pied explicitement ouvert relie ces nœuds sans les voies exclues. Ce n'est pas une proposition d'itinéraire ni une garantie.")
        val unproven = search(adj, fromNode, toNode, setOf(Kind.PROVEN, Kind.UNPROVEN))
        if (unproven != null) return done(Link.UNPROVEN_FOOT_LINK, unproven, "Une géométrie de chemin relie ces nœuds, mais l'accès à pied n'est pas indiqué. Elle ne prouve pas un passage utilisable.")
        val restricted = search(adj, fromNode, toNode, setOf(Kind.PROVEN, Kind.UNPROVEN, Kind.RESTRICTED))
        if (restricted != null) return done(Link.RESTRICTED_FOOT_LINK, restricted, "Le seul autre raccord trouvé porte une interdiction ou un accès privé explicite. Il n'est pas utilisable comme alternative.")
        return Probe(Link.NO_OTHER_LINK, emptyList(), null, "Aucune autre voie à pied de l'extrait ne relie ces nœuds. Rester sur la voie déjà choisie peut être la seule continuité prouvée ici, pas un choix de sécurité.")
    }

    private fun kind(tags: Map<String, String>): Kind? {
        val highway = tags["highway"] ?: return null
        val foot = tags["foot"]
        val access = tags["access"]
        val banned = foot in setOf("no", "private") || (foot == null && access in setOf("no", "private"))
        val opened = foot in setOf("yes", "designated", "permissive")
        return when (highway) {
            "footway", "pedestrian", "steps" -> if (banned) Kind.RESTRICTED else Kind.PROVEN
            "path" -> when {
                banned -> Kind.RESTRICTED
                opened -> Kind.PROVEN
                else -> Kind.UNPROVEN
            }
            "track", "bridleway" -> when {
                banned -> Kind.RESTRICTED
                opened -> Kind.PROVEN
                else -> Kind.UNPROVEN
            }
            else -> null
        }
    }

    private data class Found(val wayIds: List<Long>, val lengthM: Double)

    private fun search(adj: Map<Long, List<Seg>>, from: Long, to: Long, allowed: Set<Kind>): Found? {
        if (from !in adj || to !in adj && from != to) {
            // `to` may only appear as a target; it is in adj if any edge arrives. If no edge touches it, fail.
        }
        data class Step(val node: Long, val ways: List<Long>, val length: Double)
        val q = ArrayDeque<Step>()
        q.add(Step(from, emptyList(), 0.0))
        val seen = HashSet<Long>()
        seen.add(from)
        var guard = 0
        while (q.isNotEmpty()) {
            val cur = q.removeFirst()
            if (++guard > 100_000) return null
            for (seg in adj[cur.node].orEmpty()) {
                if (seg.kind !in allowed || seg.to in seen) continue
                val ways = if (cur.ways.lastOrNull() == seg.wayId) cur.ways else cur.ways + seg.wayId
                val length = cur.length + seg.lengthM
                if (seg.to == to) return Found(ways, length)
                seen.add(seg.to)
                q.add(Step(seg.to, ways, length))
            }
        }
        return null
    }

    private fun done(link: Link, found: Found, note: String) =
        Probe(link, found.wayIds, found.lengthM, note)
}
