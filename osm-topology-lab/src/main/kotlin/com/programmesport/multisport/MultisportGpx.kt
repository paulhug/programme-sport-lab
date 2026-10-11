package com.programmesport.multisport

import com.programmesport.GeoPoint
import com.programmesport.GpxImport
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.math.RoundingMode
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler

/**
 * Conservation des disciplines et transitions dans un GPX 1.1 SANS format inventé :
 * - un `<trk>` par segment, `<trk><type>` = discipline (élément standard GPX 1.1, texte libre, pas de vocabulaire normalisé) ;
 * - une transition = `<wpt>` avec `<name>T1</name><type>transition</type>` (seulement si son emplacement est connu) ;
 * - un segment sans géométrie ne peut PAS être écrit (GPX n'a pas de trace vide) : signalé, jamais remplacé par une ligne droite.
 * Les autres applications ignoreront probablement `<type>` : à l'import d'un GPX quelconque, la discipline reste à choisir.
 */
object MultisportGpx {
    data class Written(val bytes: ByteArray, val omittedSegments: List<String>, val omittedTransitions: List<String>, val noticesFr: List<String>) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(noticesFr)
    }

    private fun d(v: Double, s: Int) = BigDecimal(v).setScale(s, RoundingMode.HALF_EVEN).stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }.toPlainString()
    private fun esc(s: String) = buildString { s.forEach { c -> when (c) { '<' -> append("&lt;"); '>' -> append("&gt;"); '&' -> append("&amp;"); '"' -> append("&quot;"); '\'' -> append("&apos;")
        else -> if (c.code < 0x20 && c != '\t' && c != '\n' && c != '\r') Unit else append(c) } } }

    /** Partie d'un export découpé : k/n, décalage de numérotation des transitions (T globales). */
    data class Part(val k: Int, val n: Int, val offset: Int, val lot: String? = null)

    fun write(it: Itinerary, part: Part? = null, trailing: Transition? = null): Written {
        val r = Multisport.analyse(it)
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"Programme Sport (labo)\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        sb.append("<metadata><name>").append(esc(it.name)).append("</name>")
        part?.let { p -> sb.append("<keywords>programme-sport-partie=${p.k}/${p.n};decalage=${p.offset}${p.lot?.let { l -> ";lot=$l" } ?: ""}</keywords>") }
        sb.append("</metadata>\n")
        val off = part?.offset ?: 0
        val omittedT = mutableListOf<String>()
        (it.transitions + listOfNotNull(trailing)).forEachIndexed { i, t ->
            val p = t.location ?: run { omittedT += t.id; return@forEachIndexed }
            sb.append("<wpt lat=\"${d(p.lat, 7)}\" lon=\"${d(p.lon, 7)}\">")
            p.elevation?.let { e -> sb.append("<ele>${d(e, 1)}</ele>") }
            sb.append("<name>T${off + i + 1}</name>")
            t.note?.let { n -> sb.append("<desc>").append(esc(n)).append("</desc>") }
            sb.append("<type>transition</type></wpt>\n")
        }
        val omittedS = mutableListOf<String>()
        it.segments.forEach { s ->
            val segs = s.geometry.filter { g -> g.size >= 1 }
            if (segs.sumOf { g -> g.size } < 2) { omittedS += s.id; return@forEach }
            sb.append("<trk><name>").append(esc(s.label)).append("</name><type>")
                .append(esc(if (s.discipline == Discipline.CUSTOM) s.customLabel ?: "other" else s.discipline.gpxType)).append("</type>")
            segs.forEach { g -> sb.append("<trkseg>"); g.forEach { p ->
                sb.append("<trkpt lat=\"${d(p.lat, 7)}\" lon=\"${d(p.lon, 7)}\">"); p.elevation?.let { e -> sb.append("<ele>${d(e, 1)}</ele>") }; sb.append("</trkpt>") }
                sb.append("</trkseg>") }
            sb.append("</trk>\n")
        }
        sb.append("</gpx>\n")
        val notes = mutableListOf<String>()
        if (omittedS.isNotEmpty()) notes += "Segments sans tracé non écrits (${omittedS.size}) : le fichier ne contient pas tout l'enchaînement."
        if (omittedT.isNotEmpty()) notes += "Transitions sans emplacement non écrites (${omittedT.size})."
        if (r.findings.any { f -> f.kind == Multisport.Kind.GAP_INCOMPLETE || f.kind == Multisport.Kind.INTERNAL_GAP }) notes += "Lacunes conservées telles quelles : aucun raccord ajouté."
        if (it.segments.count { s -> s.geometry.sumOf { g -> g.size } >= 2 } > 50) notes += "Plus de 50 segments : la relecture par l'application refusera ce fichier (limite GpxImport : 50 traces)."
        if (it.segments.sumOf { s -> s.geometry.sumOf { g -> g.size } } > 20_000) notes += "Plus de 20 000 points : la relecture par l'application refusera ce fichier (limite GpxImport)."
        if (it.transitions.any { t -> t.userDurationS != null }) notes += "Durées de transition non exportées : GPX n'a pas d'élément pour elles."
        if (it.segments.any { s -> s.elevationProfile.isNotEmpty() && s.geometry.flatten().any { p -> p.elevation == null } })
            notes += "Relief échantillonné à part (IGN) non exporté : après réimport, le dénivelé de ces segments redevient inconnu."
        notes += "La discipline est écrite dans <type> (GPX 1.1) ; d'autres applications peuvent l'ignorer."
        return Written(sb.toString().toByteArray(), omittedS, omittedT, notes)
    }

    data class Read(val itinerary: Itinerary, val disciplineFromFile: List<Boolean>, val noticesFr: List<String>,
                    val part: Part? = null, val trailing: Transition? = null) {
        /** Codes stables (contrat Claude) des messages ci-dessus. */
        val codes: List<com.programmesport.messages.OutdoorMessage> get() = com.programmesport.messages.OutdoorMessage.codes(noticesFr)
    }

    /**
     * Relecture : géométrie par [GpxImport] (garde-fous inchangés), puis `<trk>/<type>` et `<wpt type=transition>` par une
     * seconde lecture SAX sans DTD. Si le nombre de traces diffère, rien n'est deviné.
     */
    fun read(bytes: ByteArray, at: Long, id: String = "importé"): Read {
        val routes = GpxImport.parse(bytes, at)   // rte et trk ; refus identiques
        val xml = bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF")
        val types = mutableListOf<String?>(); val names = mutableListOf<String?>()
        data class W(val p: GeoPoint, var name: String?, var type: String?)
        val wpts = mutableListOf<W>()
        var meta: String? = null; var keywords: String? = null
        val path = mutableListOf<String>(); var text = StringBuilder()
        val h = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Entité externe interdite")
            override fun startElement(uri: String, localName: String, qName: String, a: Attributes) {
                path += localName
                when (path.joinToString("/")) {
                    "gpx/trk", "gpx/rte" -> { types += null; names += null }
                    "gpx/wpt" -> { val la = a.getValue("lat")?.toDoubleOrNull(); val lo = a.getValue("lon")?.toDoubleOrNull()
                        if (la != null && lo != null && GeoPoint(la, lo).valid()) wpts += W(GeoPoint(la, lo), null, null) else wpts += W(GeoPoint(0.0, 0.0), null, "invalide") }
                }
                text = StringBuilder()
            }
            override fun characters(ch: CharArray, start: Int, length: Int) { if (text.length < 240) text.append(ch, start, minOf(length, 240 - text.length)) }
            override fun endElement(uri: String, localName: String, qName: String) {
                val v = text.toString().trim().takeIf { it.isNotEmpty() }
                when (path.joinToString("/")) {
                    "gpx/trk/type", "gpx/rte/type" -> types[types.lastIndex] = v
                    "gpx/trk/name", "gpx/rte/name" -> names[names.lastIndex] = v
                    "gpx/wpt/name" -> wpts.last().name = v
                    "gpx/wpt/type" -> if (wpts.last().type != "invalide") wpts.last().type = v
                    "gpx/metadata/name" -> meta = v
                    "gpx/metadata/keywords" -> keywords = v
                }
                path.removeAt(path.lastIndex); text = StringBuilder()
            }
        }
        SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().parse(ByteArrayInputStream(xml.toByteArray()), h)
        // GpxImport ignore les traces inexploitables (refus global en fait) : l'alignement doit être exact.
        val notes = mutableListOf<String>()
        val aligned = types.size == routes.size
        if (!aligned) notes += "Traces du fichier non alignées : disciplines non reprises, à choisir."
        val fromFile = mutableListOf<Boolean>()
        val segments = routes.mapIndexed { i, r ->
            val t = if (aligned) types[i] else null
            // Valeurs écrites par route-export-v2 (`RouteExport.activity`) et par ce module ; rien d'autre n'est interprété.
            val known = Discipline.entries.firstOrNull { d -> d != Discipline.CUSTOM && d.gpxType.equals(t, ignoreCase = true) }
                ?: when (t?.lowercase()) { "trail_running" -> Discipline.RUN; "walking" -> Discipline.WALK; else -> null }
            fromFile += known != null || (t != null && aligned)
            Segment("s${i + 1}", known ?: Discipline.CUSTOM, r.segments.ifEmpty { listOf(r.points) }, GeometryOrigin.IMPORTED,
                source = "Fichier GPX importé", customLabel = if (known == null) (t ?: names.getOrNull(i) ?: "discipline à choisir") else null)
        }
        if (fromFile.any { !it }) notes += "Discipline absente du fichier pour ${fromFile.count { !it }} trace(s) : à choisir, rien n'est deviné."
        val part = keywords?.let { k -> Regex("programme-sport-partie=(\\d{1,2})/(\\d{1,2});decalage=(\\d{1,3})(?:;lot=([0-9a-f]{16}))?").find(k) }
            ?.groupValues?.let { g -> Part(g[1].toInt(), g[2].toInt(), g[3].toInt(), g[4].ifEmpty { null }) }?.takeIf { p -> p.k in 1..p.n }
        val off = part?.offset ?: 0
        val tw = wpts.filter { w -> w.type.equals("transition", ignoreCase = true) }
        val numbered = tw.mapNotNull { w -> Regex("^T(\\d{1,2})$").find(w.name ?: "")?.groupValues?.get(1)?.toInt()?.let { n -> (n - off) to w } }
        // Défaut corrigé (cycle D) : une transition en double prenait silencieusement la dernière position.
        val dup = numbered.groupBy { it.first }.filterValues { it.size > 1 }.keys
        val byIndex = numbered.filter { it.first !in dup }.toMap()
        val transitions = List(segments.size - 1) { i -> Transition("t${i + 1}", byIndex[i + 1]?.p) }
        if (dup.isNotEmpty()) notes += "Transition(s) ${dup.sorted().joinToString { "T$it" }} en double dans le fichier : position non retenue, à placer."
        val trailing = if (part != null && part.k < part.n) Transition("t${segments.size}", byIndex[segments.size]?.p) else null
        if (tw.size != numbered.size || byIndex.keys.any { k -> k !in 1 until segments.size && !(trailing != null && k == segments.size) }) notes += "Transitions du fichier non reconnues ou hors séquence : ignorées."
        if (wpts.any { w -> w.type == "invalide" }) notes += "Point de passage aux coordonnées invalides ignoré."
        return Read(Itinerary(id, meta ?: routes.first().name, segments, transitions), fromFile, notes, part, trailing)
    }
}
