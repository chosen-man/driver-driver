package com.ubercharged.driverdriver

import java.io.InputStream
import java.io.OutputStream
import java.io.InterruptedIOException
import java.security.MessageDigest

object DownloadTransfer {
    fun copy(
        input: InputStream,
        output: OutputStream,
        expected: Long,
        cancelled: () -> Boolean,
        progress: (Long) -> Unit,
        expectedSha256: String? = null,
        onVerified: (String) -> Unit = {},
    ): Long {
        val buffer = ByteArray(64 * 1024)
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        var reported = 0L
        while (true) {
            if (cancelled()) throw InterruptedIOException("Download cancelled")
            val read = input.read(buffer)
            if (read < 0) break
            check(expected <= 0 || read <= expected - total) { "Download exceeds the published file size" }
            output.write(buffer, 0, read)
            digest.update(buffer, 0, read)
            total += read
            if (total - reported >= 256 * 1024) { progress(total); reported = total }
        }
        if (cancelled()) throw InterruptedIOException("Download cancelled")
        check(expected <= 0 || total == expected) { "Incomplete download: expected $expected bytes, received $total" }
        val actualSha256 = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
        check(expectedSha256 == null || actualSha256.equals(expectedSha256, ignoreCase = true)) {
            "File checksum changed. Refresh and review the release."
        }
        onVerified(actualSha256)
        progress(total)
        return total
    }
}
