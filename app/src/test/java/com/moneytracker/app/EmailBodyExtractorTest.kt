package com.moneytracker.app

import com.moneytracker.app.email.EmailBodyExtractor
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class EmailBodyExtractorTest {

    @Test
    fun `decodes RFC 2047 UTF-8 Base64 and Quoted-Printable subjects`() {
        val rawText = "HDFC Bank Alert: ₹1,450 Debited"
        val encodedB64 = Base64.getEncoder().encodeToString(rawText.toByteArray(Charsets.UTF_8))
        val header = "=?UTF-8?B?$encodedB64?="

        val decoded = EmailBodyExtractor.decodeEncodedWords(header)
        assertTrue(decoded.contains("HDFC Bank Alert"))
        assertTrue(decoded.contains("₹1,450 Debited"))

        val qpHeader = "=?UTF-8?Q?Payment_Alert=3A_Rs._500?="
        val decodedQp = EmailBodyExtractor.decodeEncodedWords(qpHeader)
        assertTrue(decodedQp.contains("Payment Alert: Rs. 500"))
    }

    @Test
    fun `extracts plain text from multipart MIME email cleanly`() {
        val mime = """
            Content-Type: multipart/alternative; boundary="bndry123"

            --bndry123
            Content-Type: text/plain; charset="UTF-8"
            Content-Transfer-Encoding: quoted-printable

            Dear Customer,=0D=0ARs. 2,199.00 debited from HDFC Bank A/c XX4892 =
            at Amazon India on 07-12-26.
            --bndry123
            Content-Type: text/html; charset="UTF-8"

            <html><body><style>.x{color:red}</style><p>HTML copy</p></body></html>
            --bndry123--
        """.trimIndent()

        val extracted = EmailBodyExtractor.extractReadableText(mime)
        assertTrue(extracted.contains("Rs. 2,199.00 debited from HDFC Bank A/c XX4892 at Amazon India"))
        assertFalse(extracted.contains(".x{color:red}"))
    }

    @Test
    fun `strips styles and HTML tags cleanly from HTML-only emails`() {
        val html = """
            <html><head><style>body{font-size:12px}</style></head>
            <body><div>Alert: &#8377;890 spent on ICICI Bank Card XX7154 at Zomato&nbsp;India.</div></body>
            </html>
        """.trimIndent()

        val clean = EmailBodyExtractor.extractReadableText(html)
        assertTrue(clean.contains("₹890 spent on ICICI Bank Card XX7154 at Zomato India"))
        assertFalse(clean.contains("font-size"))
    }
}
