package com.programmesport.outing

import com.programmesport.GeoPoint
import java.security.MessageDigest
import java.time.Instant
import java.util.Locale

data class GpxTrack(val points: List<GeoPoint>, val times: List<Instant?>, val fingerprint: String)

sealed interface GpxRead {
    data class Ok(val track: GpxTrack) : GpxRead
    data class Invalid(val reasonFr: String) : GpxRead
}

sealed interface GpxIntake {
    /** Fichier relu. Ce n'est pas une activité réalisée : pas de phase, pas de distance comptée. */
    data class FileOnly(val track: GpxTrack) : GpxIntake {
        val realizedActivity: Boolean get() = false
    }

    data class Rejected(val reasonFr: String) : GpxIntake
}

/** Import et export GPX. Aucune heure ni altitude absente n'est fabriquée. */
object GpxExchange {
    fun write(samples: List<GpsSample>): String {
        val kept = samples.filter { it.use == SampleUse.ACCEPTED || it.use == SampleUse.STILL || it.use == SampleUse.GAP }
        val body = kept.joinToString("\n") { sample ->
            val ele = sample.elevationM?.let { "<ele>${format(it)}</ele>" }.orEmpty()
            val writtenTime = "<time>${Instant.ofEpochMilli(sample.timeMs)}</time>"
            """<trkpt lat="${format(sample.lat)}" lon="${format(sample.lon)}">$ele$writtenTime</trkpt>"""
        }
        return """<?xml version="1.0" encoding="UTF-8"?><gpx version="1.1"><trk><trkseg>$body</trkseg></trk></gpx>"""
    }

    fun read(xml: String): GpxRead {
        if (xml.contains("<!DOCTYPE", ignoreCase = true) || xml.contains("<!ENTITY", ignoreCase = true)) {
            return GpxRead.Invalid("DTD ou entité externe refusée.")
        }
        if (!xml.contains("<trkpt")) return GpxRead.Invalid("Aucune trace.")
        val points = ArrayList<GeoPoint>()
        val times = ArrayList<Instant?>()
        val pattern = Regex("""<trkpt\b([^>]*)>(.*?)</trkpt>""", RegexOption.DOT_MATCHES_ALL)
        for (match in pattern.findAll(xml)) {
            val attrs = match.groupValues[1]
            val lat = attr(attrs, "lat") ?: return GpxRead.Invalid("Latitude absente.")
            val lon = attr(attrs, "lon") ?: return GpxRead.Invalid("Longitude absente.")
            val inner = match.groupValues[2]
            val ele = Regex("<ele>([^<]*)</ele>").find(inner)?.groupValues?.get(1)?.toDoubleOrNull()
            val time = Regex("<time>([^<]*)</time>").find(inner)?.groupValues?.get(1)?.let { raw ->
                runCatching { Instant.parse(raw.trim()) }.getOrNull()
            }
            val point = GeoPoint(lat, lon, ele)
            if (!point.valid()) return GpxRead.Invalid("Point illisible.")
            points += point
            times += time
        }
        if (points.isEmpty()) return GpxRead.Invalid("Aucune trace.")
        return GpxRead.Ok(GpxTrack(points, times, fingerprint(points, times)))
    }

    /** Même lecture que [read]. Le résultat ne peut pas être une [RecordingSummary]. */
    fun intake(xml: String): GpxIntake = when (val read = read(xml)) {
        is GpxRead.Ok -> GpxIntake.FileOnly(read.track)
        is GpxRead.Invalid -> GpxIntake.Rejected(read.reasonFr)
    }

    fun fingerprint(points: List<GeoPoint>, times: List<Instant?>): String {
        val raw = points.indices.joinToString("|") { i ->
            val p = points[i]
            "${format(p.lat)},${format(p.lon)},${times.getOrNull(i)?.toEpochMilli() ?: ""},${p.elevation ?: ""}"
        }
        return MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    private fun attr(attrs: String, name: String) =
        Regex("""\b$name="([^"]+)"""").find(attrs)?.groupValues?.get(1)?.toDoubleOrNull()

    private fun format(value: Double) = String.format(Locale.ROOT, "%.6f", value)
}
