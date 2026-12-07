package com.moneytracker.app.email

import android.content.Context
import android.content.Intent
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.util.SmsTransactionParser
import java.io.BufferedInputStream
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class MailProviderPreset(
    val label: String,
    val host: String,
    val port: Int,
    val helpHint: String
) {
    GMAIL(
        label = "Gmail",
        host = "imap.gmail.com",
        port = 993,
        helpHint = "Use your Gmail address + a 16-digit Google App Password (Google Account -> Security -> 2-Step Verification -> App passwords)."
    ),
    OUTLOOK(
        label = "Outlook / Hotmail",
        host = "outlook.office365.com",
        port = 993,
        helpHint = "Enable IMAP in Outlook settings and enter your email + app password."
    ),
    YAHOO(
        label = "Yahoo Mail",
        host = "imap.mail.yahoo.com",
        port = 993,
        helpHint = "Generate a Yahoo App Password under Account Security."
    ),
    ICLOUD(
        label = "iCloud Mail",
        host = "imap.mail.me.com",
        port = 993,
        helpHint = "Create an app-specific password at appleid.apple.com."
    ),
    CUSTOM(
        label = "Custom IMAP",
        host = "",
        port = 993,
        helpHint = "Enter your email server's SSL IMAP hostname (port 993)."
    )
}

data class MailAccountConfig(
    val providerLabel: String = MailProviderPreset.GMAIL.label,
    val host: String = MailProviderPreset.GMAIL.host,
    val port: Int = MailProviderPreset.GMAIL.port,
    val email: String = "",
    val appPassword: String = "",
    val isGmailOAuth: Boolean = false,
    val lastSyncMillis: Long = 0L
) {
    val isConfigured: Boolean
        get() = email.isNotBlank() && (isGmailOAuth || (host.isNotBlank() && appPassword.isNotBlank()))
}

sealed class MailScanResult {
    data class Success(val inspectedCount: Int, val parsedItems: List<ProcessedSmsEntity>) : MailScanResult()
    data class Error(val message: String, val recoverableIntent: Intent? = null) : MailScanResult()
}

object MailConnectionPrefs {
    private const val PREFS_NAME = "money_tracker_mail_prefs"
    private const val KEY_PROVIDER = "mail_provider"
    private const val KEY_HOST = "mail_host"
    private const val KEY_PORT = "mail_port"
    private const val KEY_EMAIL = "mail_email"
    private const val KEY_PASSWORD = "mail_app_password"
    private const val KEY_GMAIL_OAUTH = "mail_gmail_oauth"
    private const val KEY_LAST_SYNC = "mail_last_sync"

    fun load(context: Context): MailAccountConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return MailAccountConfig(
            providerLabel = prefs.getString(KEY_PROVIDER, MailProviderPreset.GMAIL.label) ?: MailProviderPreset.GMAIL.label,
            host = prefs.getString(KEY_HOST, MailProviderPreset.GMAIL.host) ?: MailProviderPreset.GMAIL.host,
            port = prefs.getInt(KEY_PORT, MailProviderPreset.GMAIL.port),
            email = prefs.getString(KEY_EMAIL, "") ?: "",
            appPassword = prefs.getString(KEY_PASSWORD, "") ?: "",
            isGmailOAuth = prefs.getBoolean(KEY_GMAIL_OAUTH, false),
            lastSyncMillis = prefs.getLong(KEY_LAST_SYNC, 0L)
        )
    }

    fun saveImapConfig(
        context: Context,
        providerLabel: String,
        host: String,
        port: Int,
        email: String,
        appPassword: String
    ): MailAccountConfig {
        val clean = MailAccountConfig(
            providerLabel = providerLabel,
            host = host.trim(),
            port = port,
            email = email.trim(),
            appPassword = appPassword.trim(),
            isGmailOAuth = false,
            lastSyncMillis = load(context).lastSyncMillis
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROVIDER, clean.providerLabel)
            .putString(KEY_HOST, clean.host)
            .putInt(KEY_PORT, clean.port)
            .putString(KEY_EMAIL, clean.email)
            .putString(KEY_PASSWORD, clean.appPassword)
            .putBoolean(KEY_GMAIL_OAUTH, false)
            .apply()
        return clean
    }

    fun saveGmailOAuthConfig(context: Context, email: String): MailAccountConfig {
        val clean = MailAccountConfig(
            providerLabel = "Google Account (Gmail API)",
            host = "gmail.googleapis.com",
            port = 443,
            email = email.trim(),
            appPassword = "",
            isGmailOAuth = true,
            lastSyncMillis = load(context).lastSyncMillis
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROVIDER, clean.providerLabel)
            .putString(KEY_HOST, clean.host)
            .putInt(KEY_PORT, clean.port)
            .putString(KEY_EMAIL, clean.email)
            .remove(KEY_PASSWORD)
            .putBoolean(KEY_GMAIL_OAUTH, true)
            .apply()
        return clean
    }

    fun updateLastSync(context: Context, timeMillis: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_SYNC, timeMillis)
            .apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
    }
}

object ImapMailClient {

    private val LITERAL_REGEX = Regex("\\{(\\d+)\\}$")
    private val INTERNALDATE_REGEX = Regex("INTERNALDATE\\s+\"([^\"]+)\"", RegexOption.IGNORE_CASE)

    fun scanInbox(config: MailAccountConfig, lookbackDays: Int = 30, maxEmails: Int = 35): MailScanResult {
        if (config.host.isBlank() || config.email.isBlank() || config.appPassword.isBlank()) {
            return MailScanResult.Error("Please enter your IMAP server, email address, and app password.")
        }

        var socket: SSLSocket? = null
        return try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = (factory.createSocket() as SSLSocket).apply {
                connect(InetSocketAddress(config.host.trim(), config.port), 15_000)
                soTimeout = 25_000
                startHandshake()
            }

            val input = BufferedInputStream(socket.getInputStream())
            val writer = BufferedWriter(OutputStreamWriter(socket.getOutputStream(), Charsets.UTF_8))

            // 1. Read greeting
            val greeting = readLineRaw(input)
            if (greeting == null || !greeting.startsWith("* OK", ignoreCase = true)) {
                return MailScanResult.Error("Mail server refused connection (${greeting ?: "no greeting"}). Check host and port.")
            }

            var tagCounter = 1
            fun nextTag(): String = "A%04d".format(Locale.US, tagCounter++)

            // 2. LOGIN
            val loginTag = nextTag()
            val cleanPass = if (config.host.contains("gmail", ignoreCase = true)) {
                config.appPassword.replace(" ", "")
            } else {
                config.appPassword
            }
            sendCommand(writer, "$loginTag LOGIN \"${escapeImapString(config.email)}\" \"${escapeImapString(cleanPass)}\"")
            val loginResp = readUntilTag(input, loginTag)
            if (!loginResp.isOk) {
                val hint = if (config.host.contains("gmail", ignoreCase = true) || config.host.contains("yahoo", ignoreCase = true)) {
                    "Make sure IMAP is enabled and you entered an App Password (not your normal account password)."
                } else {
                    "Check your email/password or IMAP server settings."
                }
                return MailScanResult.Error("Mail login failed. $hint")
            }

            // 3. Read-only EXAMINE INBOX
            val examineTag = nextTag()
            sendCommand(writer, "$examineTag EXAMINE INBOX")
            val examineResp = readUntilTag(input, examineTag)
            if (!examineResp.isOk) {
                return MailScanResult.Error("Could not open INBOX (${examineResp.statusLine}).")
            }

            // 4. UID SEARCH SINCE <lookbackDays ago>
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -lookbackDays) }
            val imapDate = SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(cal.time)
            val searchTag = nextTag()
            sendCommand(writer, "$searchTag UID SEARCH SINCE $imapDate")
            var searchResp = readUntilTag(input, searchTag)
            var uids = parseSearchUids(searchResp.lines)

            if (uids.isEmpty()) {
                val allTag = nextTag()
                sendCommand(writer, "$allTag UID SEARCH ALL")
                searchResp = readUntilTag(input, allTag)
                uids = parseSearchUids(searchResp.lines)
            }

            val targetUids = uids.takeLast(maxEmails).reversed()
            val parsedTransactions = mutableListOf<ProcessedSmsEntity>()

            for (uid in targetUids) {
                val fetchTag = nextTag()
                sendCommand(
                    writer,
                    "$fetchTag UID FETCH $uid (INTERNALDATE BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)] BODY.PEEK[TEXT]<0.16384>)"
                )
                val fetchResp = readUntilTag(input, fetchTag)
                if (!fetchResp.isOk) continue

                val parsed = parseFetchResponse(config.email, uid, fetchResp)
                if (parsed != null) {
                    parsedTransactions.add(parsed)
                }
            }

            runCatching {
                val logoutTag = nextTag()
                sendCommand(writer, "$logoutTag LOGOUT")
            }

            MailScanResult.Success(
                inspectedCount = targetUids.size,
                parsedItems = parsedTransactions
            )
        } catch (e: Exception) {
            MailScanResult.Error("Could not read mail: ${e.localizedMessage ?: "Connection failed"}")
        } finally {
            runCatching { socket?.close() }
        }
    }

    internal fun parseFetchResponse(
        accountEmail: String,
        uid: String,
        fetchResp: ImapResponse
    ): ProcessedSmsEntity? {
        val headerLiteral = fetchResp.literals.getOrNull(0).orEmpty()
        val bodyLiteral = fetchResp.literals.getOrNull(1).orEmpty()
        val combinedMeta = fetchResp.lines.joinToString("\n")

        val fromHeader = extractHeader(headerLiteral, "From")
        val subjectHeader = EmailBodyExtractor.decodeEncodedWords(extractHeader(headerLiteral, "Subject"))
        val dateHeader = extractHeader(headerLiteral, "Date")
        val internalDate = INTERNALDATE_REGEX.find(combinedMeta)?.groupValues?.getOrNull(1)
        val dateMillis = parseMailDateMillis(internalDate, dateHeader)

        val readableBody = EmailBodyExtractor.extractReadableText(bodyLiteral)
        return SmsTransactionParser.parseEmailMessage(
            uniqueId = "imap:$accountEmail:$uid",
            sender = fromHeader.ifBlank { accountEmail },
            subject = subjectHeader,
            bodyText = readableBody,
            dateMillis = dateMillis
        )
    }

    internal fun parseSearchUids(lines: List<String>): List<String> {
        val uids = mutableListOf<String>()
        for (line in lines) {
            if (line.startsWith("* SEARCH", ignoreCase = true)) {
                line.substring(8).trim().split(Regex("\\s+"))
                    .filter { token -> token.isNotBlank() && token.all(Char::isDigit) }
                    .forEach { uids.add(it) }
            }
        }
        return uids
    }

    private fun extractHeader(rawHeaders: String, headerName: String): String {
        val unfolded = rawHeaders.replace(Regex("\\r?\\n[ \\t]+"), " ")
        val regex = Regex("(?im)^$headerName\\s*:\\s*(.+)$")
        return regex.find(unfolded)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    }

    private fun parseMailDateMillis(internalDate: String?, headerDate: String?): Long {
        if (!internalDate.isNullOrBlank()) {
            runCatching {
                val fmt = SimpleDateFormat("dd-MMM-yyyy HH:mm:ss Z", Locale.US)
                fmt.parse(internalDate.trim())?.time?.let { return it }
            }
            runCatching {
                val fmt = SimpleDateFormat("d-MMM-yyyy HH:mm:ss Z", Locale.US)
                fmt.parse(internalDate.trim())?.time?.let { return it }
            }
        }
        if (!headerDate.isNullOrBlank()) {
            val cleaned = headerDate.replace(Regex("\\s*\\([^)]*\\)\\s*$"), "").trim()
            listOf(
                "EEE, d MMM yyyy HH:mm:ss Z",
                "d MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss Z"
            ).forEach { pattern ->
                runCatching {
                    SimpleDateFormat(pattern, Locale.US).parse(cleaned)?.time?.let { return it }
                }
            }
        }
        return System.currentTimeMillis()
    }

    private fun escapeImapString(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun sendCommand(writer: BufferedWriter, cmd: String) {
        writer.write(cmd)
        writer.write("\r\n")
        writer.flush()
    }

    internal data class ImapResponse(
        val statusLine: String,
        val isOk: Boolean,
        val lines: List<String>,
        val literals: List<String>
    )

    private fun readUntilTag(input: InputStream, tag: String): ImapResponse {
        val lines = mutableListOf<String>()
        val literals = mutableListOf<String>()
        var finalLine = ""
        while (true) {
            val line = readLineRaw(input) ?: break
            lines.add(line)

            val literalMatch = LITERAL_REGEX.find(line.trimEnd())
            if (literalMatch != null) {
                val byteCount = literalMatch.groupValues[1].toIntOrNull() ?: 0
                if (byteCount > 0) {
                    val data = readExactBytes(input, byteCount)
                    literals.add(String(data, Charsets.UTF_8))
                }
            }

            if (line.startsWith("$tag ", ignoreCase = true)) {
                finalLine = line
                break
            }
        }
        val ok = finalLine.startsWith("$tag OK", ignoreCase = true)
        return ImapResponse(finalLine, ok, lines, literals)
    }

    private fun readLineRaw(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        var b = input.read()
        if (b == -1) return null
        while (b != -1) {
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                out.write(b)
            }
            b = input.read()
        }
        return out.toByteArray().toString(Charsets.UTF_8)
    }

    private fun readExactBytes(input: InputStream, count: Int): ByteArray {
        val safeCount = count.coerceAtMost(512 * 1024)
        val buffer = ByteArray(safeCount)
        var offset = 0
        while (offset < safeCount) {
            val read = input.read(buffer, offset, safeCount - offset)
            if (read == -1) break
            offset += read
        }
        if (count > safeCount) {
            var remain = (count - safeCount).toLong()
            while (remain > 0) {
                val skipped = input.skip(remain)
                if (skipped <= 0) break
                remain -= skipped
            }
        }
        return if (offset == safeCount) buffer else buffer.copyOf(offset)
    }
}
