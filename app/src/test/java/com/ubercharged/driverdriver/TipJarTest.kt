package com.ubercharged.driverdriver

import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.*
import org.junit.Test

class TipJarTest {
    @Test fun studioCheckoutKeepsTheHostedButtonAndNamesPayPal() {
        val url = "https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ"
        val checkout = requireNotNull(SupportLink.from(url))
        assertEquals("PayPal", checkout.provider)
        assertEquals(url, checkout.url)
    }

    @Test fun missingOrUnsafeCheckoutCannotBeOpenedCopiedOrScanned() {
        for (url in listOf("", "not a url", "http://example.com", "javascript:alert(1)",
            "https:///donate", "https://paypal.com@other.example/", "https://example.org:99999/donate",
            "https://example.com/\n", "https://example.com/\u202Eevil")) {
            assertNull(url, SupportLink.from(url))
        }
    }

    @Test fun scanDistinguishesCheckoutLinksFromTheLinkedInCard() {
        val studio = "https://www.paypal.com/donate?hosted_button_id=4FWKFJTKDMCJJ"
        val custom = "https://tips.example/checkout?ref=a%2Bb&n=1#coffee"
        for ((link, url) in listOf(
            requireNotNull(SupportLink.from(studio)) to studio,
            requireNotNull(SupportLink.from(custom)) to custom,
            SupportLink.linkedIn to "https://www.linkedin.com/in/jbb-dc/",
        )) {
            val code = requireNotNull(link.qr())
            val pixels = IntArray(code.width * code.height) { index ->
                if (code[index % code.width, index / code.width]) 0xff000000.toInt() else -1
            }
            val source = RGBLuminanceSource(code.width, code.height, pixels)
            val scan = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.PURE_BARCODE to true))
            assertEquals(url, scan.text)
            assertEquals(url, link.url)
        }
    }

    @Test fun alternativeCheckoutShowsItsOwnHostAndDoesNotImplyItIsPayPal() {
        val alternate = requireNotNull(SupportLink.from("https://www.paypal.com.other.example/tip"))
        assertEquals("www.paypal.com.other.example", alternate.provider)
        val alternatePort = requireNotNull(SupportLink.from("https://example.org:8443/donate"))
        assertEquals("example.org:8443", alternatePort.provider)
    }
}
