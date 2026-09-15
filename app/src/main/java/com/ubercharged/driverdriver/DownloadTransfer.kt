package com.ubercharged.driverdriver

import java.io.InputStream
import java.io.OutputStream
import java.io.InterruptedIOException

object DownloadTransfer {
    fun copy(input: InputStream, output: OutputStream, expected: Long, cancelled: () -> Boolean, progress: (Long) -> Unit): Long {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        var reported = 0L
        while (true) {
            if (cancelled()) throw InterruptedIOException("Download cancelled")
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
            if (total - reported >= 256 * 1024) { progress(total); reported = total }
        }
        if (cancelled()) throw InterruptedIOException("Download cancelled")
        check(expected <= 0 || total == expected) { "Incomplete download: expected $expected bytes, received $total" }
        progress(total)
        return total
    }
}
