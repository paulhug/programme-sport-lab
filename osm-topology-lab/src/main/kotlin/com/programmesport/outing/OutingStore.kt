package com.programmesport.outing

import com.programmesport.GeoPoint
import java.io.File
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Événement d'enregistrement. Le fichier des échantillons n'est pas mélangé avec ces lignes. */
enum class OutingMarkKind { START, PAUSE, RESUME, STOP }

data class OutingMark(val kind: OutingMarkKind, val timeMs: Long)

/**
 * Traces et parcours locaux. Aucune purge automatique : seul [deleteRecording] ou [deletePlan] retire un fichier.
 * Le journal brut survit à un arrêt de processus.
 */
class OutingStore(private val root: File) {
    fun savePlan(plan: CoursePlan) {
        write(File(dir("plans"), name(plan.id)), planJson(plan))
    }

    fun loadPlan(id: String): CoursePlan? = read(File(dir("plans"), name(id)))?.let { parsePlan(it) }

    fun saveRecording(summary: RecordingSummary) {
        write(File(dir("recordings"), name(summary.id)), recordingJson(summary))
    }

    fun loadRecording(id: String): RecordingSummary? = read(File(dir("recordings"), name(id)))?.let { parseRecording(it) }

    fun appendJournal(id: String, sample: GpsSample) {
        val file = File(dir("journals"), name(id))
        file.parentFile.mkdirs()
        check(!Files.isSymbolicLink(file.parentFile.toPath()))
        check(!Files.isSymbolicLink(file.toPath())) { "Journal non sûr" }
        val line = (sampleJson(sample) + "\n").toByteArray(StandardCharsets.UTF_8)
        FileChannel.open(
            file.toPath(),
            setOf(
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND,
                LinkOption.NOFOLLOW_LINKS,
            ),
        ).use { channel -> channel.write(java.nio.ByteBuffer.wrap(line)) }
    }

    fun readJournal(id: String): List<GpsSample> {
        val file = File(dir("journals"), name(id))
        if (!file.isFile || Files.isSymbolicLink(file.toPath())) return emptyList()
        val kept = ArrayList<GpsSample>()
        for (line in file.readLines()) {
            if (line.isBlank()) continue
            val sample = runCatching { parseSample(line) }.getOrNull() ?: break
            kept += sample
        }
        return kept
    }

    fun appendMark(id: String, mark: OutingMark) {
        val file = File(dir("marks"), name(id))
        file.parentFile.mkdirs()
        check(!Files.isSymbolicLink(file.parentFile.toPath()))
        check(!Files.isSymbolicLink(file.toPath())) { "Journal non sûr" }
        val line = (markJson(mark) + "\n").toByteArray(StandardCharsets.UTF_8)
        FileChannel.open(
            file.toPath(),
            setOf(
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.APPEND,
                LinkOption.NOFOLLOW_LINKS,
            ),
        ).use { channel -> channel.write(java.nio.ByteBuffer.wrap(line)) }
    }

    fun readMarks(id: String): List<OutingMark> {
        val file = File(dir("marks"), name(id))
        if (!file.isFile || Files.isSymbolicLink(file.toPath())) return emptyList()
        val kept = ArrayList<OutingMark>()
        for (line in file.readLines()) {
            if (line.isBlank()) continue
            val mark = runCatching { parseMark(line) }.getOrNull() ?: break
            kept += mark
        }
        return kept
    }

    /**
     * Reprise des mesures que le fichier permet vraiment.
     * [loadRecording] reste le fichier : son elapsed nul n'est pas une durée mesurée.
     */
    fun recover(id: String): RecordingRecovery.Report? {
        val saved = loadRecording(id) ?: return null
        return RecordingRecovery.from(saved, readMarks(id))
    }

    fun deleteRecording(id: String): Boolean {
        val recording = Files.deleteIfExists(File(dir("recordings"), name(id)).toPath())
        val journal = Files.deleteIfExists(File(dir("journals"), name(id)).toPath())
        val marks = Files.deleteIfExists(File(dir("marks"), name(id)).toPath())
        return recording || journal || marks
    }

    fun deletePlan(id: String): Boolean = Files.deleteIfExists(File(dir("plans"), name(id)).toPath())

    private fun dir(kind: String) = File(root, kind)

    private fun name(id: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
        return hash.joinToString("") { "%02x".format(Locale.ROOT, it) } + ".json"
    }

    private fun write(file: File, text: String) {
        file.parentFile.mkdirs()
        check(!Files.isSymbolicLink(file.parentFile.toPath()))
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    }

    private fun read(file: File): String? {
        if (!file.isFile || Files.isSymbolicLink(file.toPath())) return null
        return file.readText()
    }
}

private fun planJson(plan: CoursePlan): String = buildJsonObject {
    put("id", plan.id)
    put("name", plan.name)
    put("kind", plan.kind.name)
    put("stages", buildJsonArray {
        plan.stages.forEach { stage ->
            add(buildJsonObject {
                put("id", stage.id)
                put("role", stage.role.name)
                put("repeats", stage.repeats)
                put("geometry", pointsJson(stage.geometry))
            })
        }
    })
}.toString()

private fun pointsJson(points: List<GeoPoint>) = buildJsonArray {
    points.forEach { point ->
        add(buildJsonArray {
            add(JsonPrimitive(point.lat))
            add(JsonPrimitive(point.lon))
            add(if (point.elevation == null) JsonNull else JsonPrimitive(point.elevation))
        })
    }
}

private fun parsePlan(text: String): CoursePlan {
    val o = Json.parseToJsonElement(text).jsonObject
    val stages = o["stages"]!!.jsonArray.map { element ->
        val s = element.jsonObject
        Stage(
            s["id"]!!.jsonPrimitive.content,
            StageRole.valueOf(s["role"]!!.jsonPrimitive.content),
            parsePoints(s["geometry"]!!.jsonArray),
            s["repeats"]!!.jsonPrimitive.content.toInt(),
        )
    }
    return CoursePlan(o["id"]!!.jsonPrimitive.content, o["name"]!!.jsonPrimitive.content, OutdoorKind.valueOf(o["kind"]!!.jsonPrimitive.content), stages)
}

private fun parsePoints(array: kotlinx.serialization.json.JsonArray) = array.map { element ->
    val a = element.jsonArray
    GeoPoint(a[0].jsonPrimitive.content.toDouble(), a[1].jsonPrimitive.content.toDouble(), a[2].jsonPrimitive.content.takeIf { it != "null" }?.toDouble())
}

private fun recordingJson(summary: RecordingSummary) = buildJsonObject {
    put("id", summary.id)
    put("kind", summary.kind.name)
    put("phase", summary.phase.name)
    put("distanceM", summary.distanceM)
    put("movingMs", summary.movingMs)
    put("samples", buildJsonArray { summary.samples.forEach { add(Json.parseToJsonElement(sampleJson(it))) } })
}.toString()

private fun sampleJson(sample: GpsSample) = buildJsonObject {
    put("lat", sample.lat)
    put("lon", sample.lon)
    put("timeMs", sample.timeMs)
    put("accuracyM", sample.accuracyM)
    put("elevationM", sample.elevationM)
    put("use", sample.use.name)
}.toString()

private fun markJson(mark: OutingMark) = buildJsonObject {
    put("kind", mark.kind.name)
    put("timeMs", mark.timeMs)
}.toString()

private fun parseMark(text: String): OutingMark {
    val o = Json.parseToJsonElement(text).jsonObject
    return OutingMark(OutingMarkKind.valueOf(o["kind"]!!.jsonPrimitive.content), o["timeMs"]!!.jsonPrimitive.content.toLong())
}

private fun parseSample(text: String): GpsSample {
    val o = Json.parseToJsonElement(text).jsonObject
    fun num(key: String) = o[key]?.jsonPrimitive?.content?.takeIf { it != "null" }?.toDouble()
    return GpsSample(
        o["lat"]!!.jsonPrimitive.content.toDouble(),
        o["lon"]!!.jsonPrimitive.content.toDouble(),
        o["timeMs"]!!.jsonPrimitive.content.toLong(),
        num("accuracyM"),
        num("elevationM"),
        SampleUse.valueOf(o["use"]!!.jsonPrimitive.content),
    )
}

private fun parseRecording(text: String): RecordingSummary {
    val o = Json.parseToJsonElement(text).jsonObject
    val samples = o["samples"]!!.jsonArray.map { parseSample(it.toString()) }
    return RecordingSummary(
        o["id"]!!.jsonPrimitive.content,
        OutdoorKind.valueOf(o["kind"]!!.jsonPrimitive.content),
        RecorderPhase.valueOf(o["phase"]!!.jsonPrimitive.content),
        o["distanceM"]!!.jsonPrimitive.content.toDouble(),
        o["movingMs"]!!.jsonPrimitive.content.toLong(),
        0L, null, null, null, null, null, false, samples,
    )
}
