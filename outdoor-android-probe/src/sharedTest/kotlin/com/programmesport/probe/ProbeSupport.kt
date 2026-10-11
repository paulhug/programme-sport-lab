package com.programmesport.probe

import android.content.Context
import android.os.Build
import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.GeoPoint
import com.programmesport.RouteShape
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.TravelMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Environnement réel d'exécution : jamais de mesure JVM présentée comme mesure Android. */
object Env {
    val robolectric: Boolean get() = Build.FINGERPRINT.contains("robolectric", ignoreCase = true)
    val label: String get() = if (robolectric) "Robolectric/JVM hôte (SDK simulé ${Build.VERSION.SDK_INT})" else "Android ${Build.VERSION.RELEASE} API ${Build.VERSION.SDK_INT} ${Build.MANUFACTURER} ${Build.MODEL}"
    val testContext: Context get() = InstrumentationRegistry.getInstrumentation().context
    val targetContext: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    fun asset(path: String): String = testContext.assets.open(path).use { it.readBytes().decodeToString() }
    fun assetBytes(path: String): ByteArray = testContext.assets.open(path).use { it.readBytes() }

    /** Tas Java utilisé (après GC demandé) et pic natif ; sous Robolectric ce sont des chiffres de la JVM hôte. */
    fun heapUsedKb(): Long { Runtime.getRuntime().gc(); return (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024 }
    fun nativeKb(): Long = if (robolectric) -1 else Debug.getNativeHeapAllocatedSize() / 1024

    fun <T> measure(label: String, block: () -> T): T {
        val before = heapUsedKb()
        val t0 = System.nanoTime()
        val r = block()
        val ms = (System.nanoTime() - t0) / 1e6
        val peak = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024
        val line = "PROBE-PERF [${this.label}] $label : ${"%.1f".format(ms)} ms, tas avant ${before} Ko, tas fin ${peak} Ko"
        println(line); android.util.Log.i("OutdoorProbe", line)
        return r
    }
    fun log(s: String) { println("PROBE $s"); android.util.Log.i("OutdoorProbe", s) }

    fun coords(text: String) = Json.parseToJsonElement(text).jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        .map { GeoPoint(it.jsonArray[1].jsonPrimitive.double, it.jsonArray[0].jsonPrimitive.double) }

    fun run52(): RunningRoute {
        val z = Json.parseToJsonElement(asset("run52-legs-1-2-2026-10-11.json")).jsonObject["legs"]!!.jsonObject
        val legs = (1..2).map { i -> coords(asset("leg-$i.json")).zip(z["$i"]!!.jsonArray.map { it.jsonPrimitive.double }) { p, h -> p.copy(elevation = h) } }
        return RunningRoute("run52", "Ceillac → Lac Sainte-Anne", legs[0][0], legs.flatten(), 7956.0, null, null, mode = RunMode.TRAIL, computedAt = 0,
            segments = legs, travel = TravelMode.WALK, closed = false, source = "IGN", shape = RouteShape.ORDERED)
    }
}
