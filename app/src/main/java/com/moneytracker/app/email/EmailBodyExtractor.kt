package com.moneytracker.app.email

import java.nio.charset.Charset
import java.util.Base64
import java.util.Locale

object EmailBodyExtractor {

    private val ENCODED_WORD_REGEX = Regex("=\\?([^?]+)\\?([bBqQ])\\?([^?]*)\\?=")
    private val TAG_STYLE_SCRIPT = Regex("(?is)<(style|script|head)[^>]*>.*?</\\1>")
    private val LINE_BREAK_TAGS = Regex("(?i)<\\s*(?:br|/p|/div|/tr|/li|h[1-6])[^>]*>")
    private val ANY_HTML_TAG = Regex("<[^>]+>")
    private val MULTI_WHITESPACE = Regex("[ \\t\\x0B\\f\\r]+")
    private val MULTI_NEWLINES = Regex("\\n{3,}")

    fun decodeEncodedWords(input: String): String {
        if (!input.contains("=?")) return input.trim()
        val unfolded = input.replace(Regex("\\r?\\n[ \\t]+"), " ")
        val replaced = ENCODED_WORD_REGEX.replace(unfolded) { match ->
            val charsetName = match.groupValues[1]
            val encoding = match.groupValues[2].uppercase(Locale.ENGLISH)
            val payload = match.groupValues[3]
            val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
            when (encoding) {
                "B" -> runCatching {
                    val bytes = Base64.getMimeDecoder().decode(payload)
                    String(bytes, charset)
                }.getOrDefault(match.value)
                "Q" -> decodeQuotedPrintable(payload.replace('_', ' '), charsetName)
                else -> match.value
            }
        }
        return replaced.trim()
    }

    fun decodeQuotedPrintable(input: String, charsetName: String = "UTF-8"): String {
        val cleaned = input.replace("=\r\n", "").replace("=\n", "")
        val charset = runCatching { Charset.forName(charsetName) }.getOrDefault(Charsets.UTF_8)
        val out = java.io.ByteArrayOutputStream(cleaned.length)
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            if (ch == '=' && i + 2 < cleaned.length) {
                val hex = cleaned.substring(i + 1, i + 3)
                val byteVal = hex.toIntOrNull(16)
                if (byteVal != null) {
                    out.write(byteVal)
                    i += 3
                    continue
                }
            }
            val bytes = ch.toString().toByteArray(charset)
            out.write(bytes)
            i++
        }
        return out.toByteArray().toString(charset)
    }

    fun stripHtml(html: String): String {
        val noScripts = TAG_STYLE_SCRIPT.replace(html, " ")
        val withBreaks = LINE_BREAK_TAGS.replace(noScripts, "\n")
        val noTags = ANY_HTML_TAG.replace(withBreaks, " ")
        val unescaped = noTags
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'", ignoreCase = true)
            .replace("&rsquo;", "'", ignoreCase = true)
            .replace("&#8377;", "₹", ignoreCase = true)
            .replace("&#x20b9;", "₹", ignoreCase = true)
            .replace("&inr;", "INR ", ignoreCase = true)

        return unescaped.lines()
            .joinToString("\n") { MULTI_WHITESPACE.replace(it, " ").trim() }
            .let { MULTI_NEWLINES.replace(it, "\n\n").trim() }
    }

    fun extractReadableText(rawMimeOrBody: String): String {
        if (rawMimeOrBody.isBlank()) return ""
        val trimmed = rawMimeOrBody.trim()

        val boundaryMatch = Regex("(?i)boundary=\"?([^\"\\r\\n;]+)\"?").find(trimmed)
        if (boundaryMatch != null) {
            val boundary = boundaryMatch.groupValues[1]
            val parts = trimmed.split("--$boundary")
            var plainTextCandidate: String? = null
            var htmlCandidate: String? = null

            for (part in parts) {
                if (part.isBlank() || part.startsWith("--")) continue
                val splitIdx = part.indexOf("\r\n\r\n").takeIf { it >= 0 }
                    ?: part.indexOf("\n\n").takeIf { it >= 0 }
                    ?: continue
                val headers = part.substring(0, splitIdx)
                val content = part.substring(splitIdx).trimStart('\r', '\n')
                val lowerHeaders = headers.lowercase(Locale.ENGLISH)

                val decoded = decodeTransferEncoding(headers, content)
                if (lowerHeaders.contains("content-type: text/plain") && plainTextCandidate.isNullOrBlank()) {
                    plainTextCandidate = decoded.trim()
                } else if (lowerHeaders.contains("content-type: text/html") && htmlCandidate.isNullOrBlank()) {
                    htmlCandidate = stripHtml(decoded)
                }
            }

            if (!plainTextCandidate.isNullOrBlank()) {
                return cleanPlainText(plainTextCandidate)
            }
            if (!htmlCandidate.isNullOrBlank()) {
                return htmlCandidate
            }
        }

        // Single-part body: check for transfer-encoding or HTML markup
        val headerSplitIdx = trimmed.indexOf("\r\n\r\n").takeIf { it in 1..1500 }
            ?: trimmed.indexOf("\n\n").takeIf { it in 1..1500 }
        val maybeHeaders = headerSplitIdx?.let { trimmed.substring(0, it) }.orEmpty()
        val decodedBody = if (maybeHeaders.contains("Content-Transfer-Encoding:", ignoreCase = true) ||
            maybeHeaders.contains("Content-Type:", ignoreCase = true)
        ) {
            decodeTransferEncoding(maybeHeaders, trimmed.substring(headerSplitIdx!!).trimStart('\r', '\n'))
        } else {
            trimmed
        }

        val lower = decodedBody.lowercase(Locale.ENGLISH)
        return if (lower.contains("<html") || lower.contains("<body") || lower.contains("<table") || lower.contains("<div") || lower.contains("<p>")) {
            stripHtml(decodedBody)
        } else if (decodedBody.contains("=0A", ignoreCase = true) || decodedBody.contains("=3D", ignoreCase = true)) {
            cleanPlainText(decodeQuotedPrintable(decodedBody))
        } else {
            cleanPlainText(decodedBody)
        }
    }

    private fun decodeTransferEncoding(headers: String, content: String): String {
        val lowerHeaders = headers.lowercase(Locale.ENGLISH)
        val charset = Regex("(?i)charset=\"?([^\"\\r\\n;]+)\"?").find(headers)?.groupValues?.getOrNull(1) ?: "UTF-8"
        val cs = runCatching { Charset.forName(charset) }.getOrDefault(Charsets.UTF_8)

        return when {
            lowerHeaders.contains("quoted-printable") -> decodeQuotedPrintable(content, charset)
            lowerHeaders.contains("base64") -> runCatching {
                val b64 = content.filterNot { it.isWhitespace() }
                String(Base64.getMimeDecoder().decode(b64), cs)
            }.getOrDefault(content)
            else -> content
        }
    }

    private fun cleanPlainText(text: String): String {
        return text.lines()
            .joinToString("\n") { MULTI_WHITESPACE.replace(it, " ").trim() }
            .let { MULTI_NEWLINES.replace(it, "\n\n").trim() }
    }
}
