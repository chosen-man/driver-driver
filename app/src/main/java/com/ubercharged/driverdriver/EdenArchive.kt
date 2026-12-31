package com.ubercharged.driverdriver

import java.io.File
import java.util.zip.ZipFile
import org.json.JSONObject

/** Autopilot copies an intact ZIP. Neither the library nor any archive entry is installed here. */
internal object EdenArchive {
    private val library = Regex("""[A-Za-z0-9_.+-]{1,144}\.so""")

    // Qualcomm v840 and v863.1 ship a single Vulkan driver plus companion libraries.
    // Unknown companions and additional drivers still need manual review.
    private val qualcommDriver = Regex("""vulkan\.ad(?:reno|[0-9]{3,5})\.so""")
    private val qualcommHelpers = setOf(
        "adrenoutils_extra.so", "libdmabufheap.so", "notadreno_utils.so", "notgsl.so",
        "notllvm-glnext.so", "notllvm-qcom.so", "notllvm-qgl.so",
    )

    // Eden reads the first JSON entry. Reject multiple manifests and ambiguous libraries.
    fun inspect(file: File, sdk: Int, page: Int, checkActive: () -> Unit = {}): String {
        val issue = emulatorPackageIssue(file.inputStream(), sdk, checkActive = checkActive)
        if (issue != null) fail(msg(issue))
        try {
            ZipFile(file).use { zip ->
                require(zip.size() in 2..128)
                val entries = zip.entries().asSequence().toList()
                require(entries.all {
                    !it.isDirectory && '/' !in it.name && '\\' !in it.name && ".." !in it.name &&
                        it.name.none(Char::isISOControl) && it.size in 0L..(128L shl 20)
                })
                require(entries.distinctBy { it.name.lowercase() }.size == entries.size)
                require(entries.sumOf { it.size } <= 128L shl 20)
                val manifest = entries.single { it.name.contains(".json", true) }
                require(manifest.name == "meta.json" && manifest.size in 1..65536)
                val info = JSONObject(zip.getInputStream(manifest).readApiText(65536))
                require(info.getInt("schemaVersion") == 1 && info.getInt("minApi") in 1..sdk)
                val label = info.get("name") as String
                require(label.isNotBlank() && label.length <= 180 && label.none(Char::isISOControl))
                val primary = info.get("libraryName") as String
                val binaries = entries.filter { it.name.endsWith(".so", true) }
                require(library.matches(primary) && binaries.any { it.name == primary })
                if (binaries.size > 1) {
                    require(info.optString("vendor") == "Qualcomm" && qualcommDriver.matches(primary))
                    require(binaries.all { it.name == primary || it.name in qualcommHelpers })
                }
                for (binary in binaries) {
                    checkActive()
                    val header = ByteArray(minOf(binary.size, DriverElf.PREFIX.toLong()).toInt())
                    java.io.DataInputStream(zip.getInputStream(binary)).use { it.readFully(header) }
                    if (!DriverElf.validElf(header, binary.size, page)) {
                        if (page == 16384 && DriverElf.validElf(header, binary.size, 4096)) {
                            fail(msg(R.string.eden_page_size))
                        }
                        fail(msg(R.string.eden_format))
                    }
                }
                return label
            }
        } catch (failure: AppFailure) {
            throw failure
        } catch (cancelled: java.util.concurrent.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fail(msg(R.string.eden_format))
        }
    }
}
