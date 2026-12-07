package com.moneytracker.app.email

import android.content.Context
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.moneytracker.app.model.ProcessedSmsEntity
import com.moneytracker.app.util.SmsTransactionParser
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Base64

object GmailApiHelper {
    const val SCOPE_GMAIL_READONLY = "https://www.googleapis.com/auth/gmail.readonly"
    const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

    fun getGmailSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestScopes(Scope(SCOPE_GMAIL_READONLY), Scope(SCOPE_DRIVE_FILE))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    fun hasGmailPermission(context: Context): Boolean {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return false
        return GoogleSignIn.hasPermissions(account, Scope(SCOPE_GMAIL_READONLY))
    }

    fun scanGmailInbox(context: Context, maxResults: Int = 35): MailScanResult {
        val account: GoogleSignInAccount = GoogleSignIn.getLastSignedInAccount(context)
            ?: return MailScanResult.Error("Sign in with Google first, or use Email + App Password (IMAP) below.")

        val androidAccount = account.account
            ?: return MailScanResult.Error("Google account details unavailable. Try signing in again or use IMAP.")

        return try {
            val token = GoogleAuthUtil.getToken(
                context,
                androidAccount,
                "oauth2:$SCOPE_GMAIL_READONLY"
            )
            fetchAndParseMessages(token, account.email ?: "gmail", maxResults)
        } catch (recoverable: UserRecoverableAuthException) {
            MailScanResult.Error(
                message = "Gmail access needs your approval.",
                recoverableIntent = recoverable.intent
            )
        } catch (e: Exception) {
            MailScanResult.Error(
                "Google OAuth/Gmail API is not enabled for this build (${e.localizedMessage ?: "error"}). Use 'Gmail / Outlook App Password (IMAP)' right below—it works immediately without Google Cloud setup."
            )
        }
    }

    private fun fetchAndParseMessages(token: String, accountEmail: String, maxResults: Int): MailScanResult {
        val query = URLEncoder.encode(
            "(debited OR credited OR spent OR payment OR transaction OR bank OR UPI OR card) newer_than:45d",
            "UTF-8"
        )
        val listUrl = "https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=$maxResults&q=$query"
        val listJson = httpGetWithBearer(listUrl, token)
            ?: return MailScanResult.Error("Could not read Gmail messages list. Ensure Gmail API access is permitted.")

        val messagesArr = JSONObject(listJson).optJSONArray("messages")
            ?: return MailScanResult.Success(0, emptyList())

        val parsedItems = mutableListOf<ProcessedSmsEntity>()
        val count = messagesArr.length().coerceAtMost(maxResults)

        for (i in 0 until count) {
            val id = messagesArr.optJSONObject(i)?.optString("id").orEmpty()
            if (id.isBlank()) continue

            val msgJsonText = httpGetWithBearer(
                "https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=full",
                token
            ) ?: continue

            val msgObj = JSONObject(msgJsonText)
            val internalDate = msgObj.optString("internalDate", "0").toLongOrNull() ?: System.currentTimeMillis()
            val snippet = msgObj.optString("snippet", "")
            val payload = msgObj.optJSONObject("payload")

            var from = ""
            var subject = ""
            val headers = payload?.optJSONArray("headers")
            if (headers != null) {
                for (h in 0 until headers.length()) {
                    val hObj = headers.optJSONObject(h) ?: continue
                    when (hObj.optString("name", "").lowercase()) {
                        "from" -> from = hObj.optString("value", "")
                        "subject" -> subject = hObj.optString("value", "")
                    }
                }
            }

            val bodyText = payload?.let { extractPayloadText(it) }?.ifBlank { snippet } ?: snippet
            val parsed = SmsTransactionParser.parseEmailMessage(
                uniqueId = "gmail:$accountEmail:$id",
                sender = from.ifBlank { accountEmail },
                subject = subject,
                bodyText = bodyText,
                dateMillis = internalDate
            )
            if (parsed != null) {
                parsedItems.add(parsed)
            }
        }

        return MailScanResult.Success(inspectedCount = count, parsedItems = parsedItems)
    }

    private fun extractPayloadText(payload: JSONObject): String {
        val plain = findMimePart(payload, "text/plain")
        if (!plain.isNullOrBlank()) return plain
        val html = findMimePart(payload, "text/html")
        if (!html.isNullOrBlank()) return EmailBodyExtractor.stripHtml(html)
        return ""
    }

    private fun findMimePart(part: JSONObject, targetMime: String): String? {
        val mimeType = part.optString("mimeType", "").lowercase()
        val data = part.optJSONObject("body")?.optString("data").orEmpty()
        if (mimeType == targetMime && data.isNotBlank()) {
            return decodeBase64Url(data)
        }
        val children = part.optJSONArray("parts") ?: return null
        for (i in 0 until children.length()) {
            val child = children.optJSONObject(i) ?: continue
            val hit = findMimePart(child, targetMime)
            if (!hit.isNullOrBlank()) return hit
        }
        return null
    }

    private fun decodeBase64Url(encoded: String): String {
        return runCatching {
            val bytes = Base64.getUrlDecoder().decode(encoded)
            String(bytes, Charsets.UTF_8)
        }.getOrElse {
            runCatching {
                val bytes = Base64.getMimeDecoder().decode(encoded.replace('-', '+').replace('_', '/'))
                String(bytes, Charsets.UTF_8)
            }.getOrDefault("")
        }
    }

    private fun httpGetWithBearer(urlStr: String, token: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
