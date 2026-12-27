package com.ubercharged.driverdriver

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.net.URI

internal const val STUDIO_URL = "https://chosenman.studio"

internal class SupportLink private constructor(val url: String, val provider: String) {
    // Encode the same public link the user can open or copy. No QR service or payment data.
    fun qr(): BitMatrix? = try {
        QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 0, 0,
            mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M))
    } catch (_: WriterException) {
        null // A very long custom URL can still be opened or copied.
    }

    companion object {
        val linkedIn = SupportLink("https://www.linkedin.com/in/jbb-dc/", "LinkedIn")

        fun from(url: String): SupportLink? {
            if (url.any { it !in '!'..'~' }) return null
            val uri = runCatching { URI.create(url) }.getOrNull() ?: return null
            if (uri.scheme != "https" || uri.rawUserInfo != null) return null
            if (uri.port != -1 && uri.port !in 1..65535) return null
            val host = uri.host?.lowercase() ?: return null
            val provider = when {
                uri.port != -1 && uri.port != 443 -> "$host:${uri.port}"
                host == "www.paypal.com" || host == "paypal.com" -> "PayPal"
                else -> host
            }
            return SupportLink(url, provider)
        }
    }
}
