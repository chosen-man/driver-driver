package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class StorageFailuresTest {
    @Test fun fullVolumeOrQuotaNeedsUserActionEvenIfWrappedOrReportedWhileOpening() {
        for (error in listOf(
            FileNotFoundException("content://hidden: open failed: ENOSPC (No space left on device)"),
            IOException("write failed: EDQUOT (Disk quota exceeded)"),
            IllegalStateException("provider", IOException("fsync failed: ENOSPC")),
        )) {
            assertEquals(Problem(msg(R.string.storage_full)), downloadFailure(error))
            assertEquals(msg(R.string.storage_full), error.userMessage())
            assertFalse(error.catalogProblem().retryable)
        }
    }

    @Test fun privatePathsAndNetworkResponsesCannotMasqueradeAsStorageErrors() {
        listOf("/data/ENOSPC/private", "bad /foo/EROFS.txt", "NOT_ENOSPC", "HTTP 503: EIO", "EIO.zip", "https://host/ENODEV").forEach {
            assertEquals(Problem(msg(R.string.transfer_failed), true), downloadFailure(IOException(it)))
        }
        assertEquals(Problem(msg(R.string.transfer_timeout), true), downloadFailure(SocketTimeoutException("EIO")))
        assertEquals(Problem(msg(R.string.network_unavailable), true), downloadFailure(UnknownHostException("EROFS")))
        assertEquals(Problem(msg(R.string.download_stopped)), downloadFailure(InterruptedIOException("ENOSPC")))
        assertEquals(Problem(msg(R.string.cannot_open_download)), downloadFailure(SecurityException("/private")))
        assertEquals(Problem(msg(R.string.cannot_open_download)), downloadFailure(FileNotFoundException("content://file")))
        val known = Problem(msg(R.string.checksum_changed))
        assertEquals(known, downloadFailure(AppFailure(known)))
    }

    @Test fun readOnlyAndUnavailableStorageSurviveBackgroundSummaryWithoutPaths() {
        val failures = mapOf(
            "write failed: EROFS (Read-only file system)" to BackgroundIssue.READ_ONLY,
            "open failed: ENODEV (No such device)" to BackgroundIssue.UNAVAILABLE,
            "read failed: EIO (I/O error)" to BackgroundIssue.UNAVAILABLE,
            "open failed: ENOMEDIUM" to BackgroundIssue.UNAVAILABLE,
            "fsync failed: ENOSPC" to BackgroundIssue.FULL,
        )
        for ((detail, issue) in failures) {
            val error = IOException("content://private/foo.zip: $detail")
            assertEquals(issue, error.destinationIssue())
            assertEquals(Problem(msg(issue.label)), downloadFailure(error))
            assertEquals(msg(issue.label), error.userMessage())
            val check = BackgroundCheck(java.time.Instant.EPOCH, count = 2, failure = issue)
            assertEquals(check, BackgroundCheck.read(check.encode()))
            assertFalse(check.encode().contains("private"))
        }
        assertEquals(BackgroundIssue.FOLDER, FileNotFoundException("file").destinationIssue())
        assertEquals(BackgroundIssue.FOLDER, AppFailure(Problem(msg(R.string.lost_folder))).destinationIssue())
        assertNull(GitHubFailure(404, asset = true).destinationIssue())
        assertNull(IOException("remote end closed").destinationIssue())
    }

    @Test fun readOnlyIsDifferentFromDisconnectedAndHealthyVolumes() {
        assertNull(mountedStorageIssue("mounted"))
        assertEquals(BackgroundIssue.READ_ONLY, mountedStorageIssue("mounted_ro"))
        for (state in listOf("removed", "bad_removal", "ejecting", "unmounted", "checking", "unmountable"))
            assertEquals(BackgroundIssue.UNAVAILABLE, mountedStorageIssue(state))
    }

    @Test fun shortReadOfAFileReportingFullSizeIsNotAConfirmedContentChange() {
        val bytes = "example".toByteArray()
        val checksum = "50d858e0985ecc7f60418aaf0cc5ab587f42c2570a884095a9e8ccacd0f6545c"
        assertTrue(verifyArchiveBytes(bytes.inputStream(), 7, checksum, 7) { false })
        assertFalse(verifyArchiveBytes("changed".byteInputStream(), 7, checksum, 7) { false })
        assertFalse(verifyArchiveBytes("example2".byteInputStream(), 7, checksum, null) { false })
        assertFalse(verifyArchiveBytes("exam".byteInputStream(), 7, checksum, null) { false })
        for (input in listOf(null, "exam".byteInputStream(), object : InputStream() {
            override fun read(): Int = -1
            override fun read(b: ByteArray, off: Int, len: Int): Int = 0
        })) {
            val error = runCatching { verifyArchiveBytes(input, 7, checksum, 7) { false } }.exceptionOrNull()
            assertEquals(msg(R.string.unreadable_file), (error as AppFailure).problem.message)
        }
        val stopped = runCatching { verifyArchiveBytes(bytes.inputStream(), 7, checksum, 7) { true } }
        assertTrue(stopped.exceptionOrNull() is InterruptedIOException)
    }

    @Test fun providerReturningZeroWithoutEofDoesNotHangOrPublish() {
        val invalid = object : InputStream() {
            var reads = 0
            override fun read(): Int = throw AssertionError("expected a buffer")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                check(++reads == 1) { "provider stalled" }
                return 0
            }
        }
        var verified = false
        val result = runCatching {
            DownloadTransfer.copy(invalid, ByteArrayOutputStream(), 4, { false }, {}, onVerified = { verified = true })
        }
        assertTrue(result.exceptionOrNull() is IOException)
        assertFalse(verified)
    }

    @Test fun failedProviderWritesPauseTheQueueWithoutBlamingTheCreator() {
        for (id in listOf(R.string.create_directory_failed, R.string.create_failed, R.string.downloads_create_failed,
            R.string.downloads_publish_failed, R.string.finalize_failed)) {
            assertEquals(BackgroundIssue.FOLDER, AppFailure(Problem(msg(id))).destinationIssue())
        }
        for (id in listOf(R.string.persisted_mismatch, R.string.completed_missing, R.string.unreadable_file)) {
            assertEquals(BackgroundIssue.UNAVAILABLE, AppFailure(Problem(msg(id))).destinationIssue())
        }
        for (id in listOf(R.string.checksum_changed, R.string.file_appeared, R.string.missing_size)) {
            assertNull(AppFailure(Problem(msg(id))).destinationIssue())
        }
    }
}
