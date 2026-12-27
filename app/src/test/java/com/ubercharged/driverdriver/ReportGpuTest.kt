package com.ubercharged.driverdriver

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReportGpuTest {
    private fun report(id: String, gpu: String? = null): JSONObject {
        val chip = JSONObject().put("id", id).put("name", "Snapdragon 8 Gen 2").put("gpuModel", gpu)
        return JSONObject().put("id", "report-$id").put("device", JSONObject().put("soc", chip))
    }

    @Test fun publicCatalogRestoresOnlyExactChipIdsAndKeepsInlineValues() {
        val reports = listOf(report("a"), report("b", "Adreno 722"), report("c"), report(""))
        val catalog = JSONObject("""{"socs":[{"id":"a","gpuModel":"Adreno 740"},{"id":"b","gpuModel":"other"},{"id":"c","gpuModel":null},{"id":"","gpuModel":"invalid"}]}""")
        var requests = 0
        val rows = EmuReadyClient.readReports(reports) { requests++; catalog }
        assertEquals(listOf("Adreno 740", "Adreno 722", "", ""), rows.map { it.gpu })
        assertEquals(1, requests)
    }

    @Test fun missingCatalogLeavesReportsAvailableAndUnknownGpuBlank() {
        val reports = listOf(report("a"), report("b", "Adreno 722"))
        val rows = EmuReadyClient.readReports(reports) { throw java.io.IOException("Offline") }
        assertEquals(listOf("", "Adreno 722"), rows.map { it.gpu })
    }

    @Test fun noExtraRequestForCompleteOrUnidentifiableReports() {
        val rows = EmuReadyClient.readReports(listOf(report("a", "Adreno 740"), report(""))) {
            throw AssertionError("Unexpected catalog request")
        }
        assertEquals(listOf("Adreno 740", ""), rows.map { it.gpu })
    }
}
