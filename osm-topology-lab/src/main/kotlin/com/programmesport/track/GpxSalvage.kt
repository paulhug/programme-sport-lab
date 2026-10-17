package com.programmesport.track

import com.programmesport.GpxImport
import com.programmesport.RunningRoute
import java.io.ByteArrayInputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException
import org.xml.sax.helpers.DefaultHandler

/**
 * Récupération PROPOSÉE d'un GPX refusé par `GpxImport` (fichier tronqué, points à coordonnées invalides, XML abîmé en fin).
 * Politique : ne garder que des points lus intégralement avec coordonnées valides ; un point écarté COUPE le tronçon (aucune
 * ligne inventée par-dessus le trou) ; rien après la première erreur XML ; DTD/entités et UTF-8 invalide restent refusés.
 * Le résultat est ré-écrit en GPX minimal puis relu par le VRAI `GpxImport` (mêmes limites, même modèle). Rapport de pertes
 * explicite ; l'application doit le montrer et laisser la personne accepter ou refuser (jamais automatique en silence).
 */
object GpxSalvage {
    data class Loss(
        val pointsKept: Int, val pointsDroppedInvalid: Int, val truncatedAtLine: Int?, val segmentsSplit: Int,
        val waypointsKept: Int, val reasonFr: List<String>,
    )
    sealed interface Outcome {
        /** Le fichier passait déjà : rien à récupérer. */
        data class Intact(val routes: List<RunningRoute>) : Outcome
        data class Salvaged(val routes: List<RunningRoute>, val loss: Loss, val rebuiltGpx: ByteArray) : Outcome
        data class Unrecoverable(val reasonFr: String) : Outcome
    }

    private class Pt(val lat: String, val lon: String, var ele: String? = null, var time: String? = null)

    fun salvage(bytes: ByteArray, importedAt: Long): Outcome {
        try { return Outcome.Intact(GpxImport.parse(bytes, importedAt)) } catch (_: Exception) {}
        val xml = try { bytes.decodeToString(throwOnInvalidSequence = true).removePrefix("\uFEFF") } catch (e: CharacterCodingException) {
            return Outcome.Unrecoverable("Encodage invalide : aucune récupération (le texte serait deviné).") }
        if (Regex("<!\\s*(DOCTYPE|ENTITY)", RegexOption.IGNORE_CASE).containsMatchIn(xml)) return Outcome.Unrecoverable("DTD ou entité : refus de sécurité.")
        val tracks = mutableListOf<Pair<String?, MutableList<MutableList<Pt>>>>(); val wpts = mutableListOf<Pt>(); val wptNames = mutableListOf<String?>()
        var dropped = 0; var split = 0; var cur: Pt? = null; var curValid = false; val text = StringBuilder(); val path = ArrayDeque<String>()
        var trkName: String? = null; var wptName: String? = null
        fun valid(lat: String?, lon: String?) = lat?.trim()?.toDoubleOrNull()?.let { it.isFinite() && it in -90.0..90.0 } == true &&
            lon?.trim()?.toDoubleOrNull()?.let { it.isFinite() && it in -180.0..180.0 } == true
        val h = object : DefaultHandler() {
            override fun resolveEntity(publicId: String?, systemId: String?): InputSource = throw SAXException("Entité externe interdite")
            override fun startElement(uri: String, ln: String, q: String, a: Attributes) {
                path.addLast(ln); text.setLength(0)
                when (ln) {
                    "trk", "rte" -> { tracks += null to mutableListOf(mutableListOf()); trkName = null }
                    "trkseg" -> if (tracks.isNotEmpty() && tracks.last().second.last().isNotEmpty()) tracks.last().second += mutableListOf<Pt>()
                    "trkpt", "rtept", "wpt" -> { curValid = valid(a.getValue("lat"), a.getValue("lon")); cur = Pt(a.getValue("lat").orEmpty().trim(), a.getValue("lon").orEmpty().trim()); wptName = null }
                }
            }
            override fun characters(ch: CharArray, s: Int, l: Int) { if (text.length < 512) text.append(ch, s, minOf(l, 512 - text.length)) }
            override fun endElement(uri: String, ln: String, q: String) {
                val parent = path.elementAtOrNull(path.size - 2)
                when {
                    ln == "ele" && cur != null -> cur!!.ele = text.toString().trim().takeIf { it.toDoubleOrNull()?.isFinite() == true }
                    ln == "time" && cur != null -> cur!!.time = text.toString().trim().takeIf { it.isNotEmpty() && it.length <= 64 && !it.contains('<') }
                    ln == "name" && parent == "wpt" -> wptName = text.toString().trim()
                    ln == "name" && (parent == "trk" || parent == "rte") && tracks.isNotEmpty() -> tracks[tracks.lastIndex] = text.toString().trim() to tracks.last().second
                    ln == "trkpt" || ln == "rtept" -> { val segs = tracks.lastOrNull()?.second
                        if (segs != null) { if (curValid) segs.last() += cur!! else { dropped++; if (segs.last().isNotEmpty()) { segs += mutableListOf<Pt>(); split++ } } }
                        cur = null }
                    ln == "wpt" -> { if (curValid) { wpts += cur!!; wptNames += wptName } else dropped++; cur = null }
                }
                path.removeLast()
            }
        }
        var truncatedAt: Int? = null
        try { SAXParserFactory.newInstance().apply { isNamespaceAware = true }.newSAXParser().parse(InputSource(ByteArrayInputStream(xml.toByteArray())), h) }
        catch (e: SAXParseException) { truncatedAt = e.lineNumber; if (cur != null) cur = null }
        catch (e: SAXException) { return Outcome.Unrecoverable("GPX illisible : ${e.message}") }
        val kept = tracks.map { (n, segs) -> n to segs.filter { it.size >= 2 } }.filter { it.second.isNotEmpty() }
        val nKept = kept.sumOf { t -> t.second.sumOf { it.size } }
        if (nKept == 0) return Outcome.Unrecoverable("Aucun tronçon d'au moins deux points valides : rien à récupérer.")
        fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx xmlns=\"http://www.topografix.com/GPX/1/1\" version=\"1.1\" creator=\"GpxSalvage\">\n")
        wpts.forEachIndexed { i, w -> sb.append("<wpt lat=\"${w.lat}\" lon=\"${w.lon}\">"); w.ele?.let { sb.append("<ele>$it</ele>") }
            wptNames[i]?.let { sb.append("<name>${esc(it)}</name>") }; sb.append("</wpt>\n") }
        kept.forEach { (n, segs) -> sb.append("<trk>"); n?.let { sb.append("<name>${esc(it)}</name>") }
            segs.forEach { s -> sb.append("<trkseg>"); s.forEach { p -> sb.append("<trkpt lat=\"${p.lat}\" lon=\"${p.lon}\">")
                p.ele?.let { sb.append("<ele>$it</ele>") }; p.time?.let { sb.append("<time>${esc(it)}</time>") }; sb.append("</trkpt>") }; sb.append("</trkseg>") }
            sb.append("</trk>\n") }
        sb.append("</gpx>\n")
        val rebuilt = sb.toString().toByteArray()
        val routes = try { GpxImport.parse(rebuilt, importedAt) } catch (e: IllegalArgumentException) { return Outcome.Unrecoverable("Récupération refusée par l'import : ${e.message}") }
        val reasons = buildList {
            if (truncatedAt != null) add("Fichier interrompu ou abîmé à la ligne $truncatedAt : rien n'est lu au-delà.")
            if (dropped > 0) add("$dropped point(s) à coordonnées invalides écarté(s) ; le tracé est coupé à leur place (aucune ligne ajoutée).")
            val tiny = tracks.sumOf { t -> t.second.count { it.size == 1 } }
            if (tiny > 0) add("$tiny tronçon(s) d'un seul point écarté(s).")
            add("Récupération partielle : $nKept point(s) conservé(s). À accepter ou refuser par la personne.")
        }
        return Outcome.Salvaged(routes, Loss(nKept, dropped, truncatedAt, split, wpts.size, reasons), rebuilt)
    }
}
