package com.programmesport
import org.junit.Test
class ZzProbeTest {
    @Test fun probe() {
        val S = CwEngines002Scenarios
        val m = mutableMapOf<String, MutableList<String>>()
        for (c in S.contexts) for (k in RunSessionsOnDemand.Kind.entries) for (b in listOf(30, 60)) {
            val x = RunSessionsOnDemand.explain(S.pack, c.input, c.tests, S.NOW, k, b)
            x.refusals.filter { it.code == SportReasons.Code.PLAN_INVALID }.forEach { m.getOrPut(it.legacyText) { mutableListOf() } += "${c.id}/$k/$b" }
        }
        java.io.File("build/probe.txt").writeText(m.entries.joinToString("\n\n") { it.key + "\n  " + it.value.joinToString(" ") })
    }
}
