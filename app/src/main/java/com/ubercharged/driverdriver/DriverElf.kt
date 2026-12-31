package com.ubercharged.driverdriver

import android.system.Os
import android.system.OsConstants
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal object DriverElf {
    const val PREFIX = 65536

    fun pageSize() = runCatching { Os.sysconf(OsConstants._SC_PAGESIZE).toInt() }.getOrDefault(0)

    fun needsLargerPages(bytes: ByteArray, size: Long) =
        validElf(bytes, size, 4096) && !validElf(bytes, size, 16384)

    // ELF64 little-endian shared object for AArch64. The program headers must fit the bounded
    // prefix and all loadable segments must fit the real file and this Android page size.
    internal fun validElf(bytes: ByteArray, size: Long, page: Int): Boolean {
        if (page !in setOf(4096, 16384) || bytes.size < 64 || bytes.size > size) return false
        val header = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun u16(index: Int) = header.getShort(index).toInt() and 65535
        if (header.getInt(0) != 0x464C457F || bytes[4].toInt() != 2 || bytes[5].toInt() != 1 ||
            bytes[6].toInt() != 1 || u16(16) != 3 || u16(18) != 183 || header.getInt(20) != 1 ||
            u16(52) != 64 || u16(54) != 56) return false
        val count = u16(56)
        val table = header.getLong(32)
        if (count !in 1..512 || table !in 64L..(bytes.size - count * 56).toLong()) return false
        var executable = false
        repeat(count) {
            val base = table.toInt() + it * 56
            if (header.getInt(base) != 1) return@repeat
            val start = header.getLong(base + 8)
            val address = header.getLong(base + 16)
            val length = header.getLong(base + 32)
            val memory = header.getLong(base + 40)
            val align = header.getLong(base + 48)
            if (start !in 0..size || address < 0 || length !in 0..(size - start) || memory < length ||
                align < page || (align and (align - 1)) != 0L || start % align != address % align) return false
            if (length > 0 && header.getInt(base + 4) and 1 == 1) executable = true
        }
        return executable
    }
}
