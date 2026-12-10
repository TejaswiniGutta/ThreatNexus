package com.threatnexus.app.data.repo

import com.threatnexus.app.BuildConfig
import com.threatnexus.app.core.security.OtpChannel
import com.threatnexus.app.core.security.OtpTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CancellationException

/**
 * Client for the password-reset OTP service.
 *
 * Contract (all requests are HTTPS POST with JSON):
 *  - Request: {"destination":"user@example.com","channel":"EMAIL"}
 *    or      {"destination":"+14155550123","channel":"SMS"}
 *  - Verify:  {"destination":"...","channel":"...","otp":"123456"}
 *             -> {"verified":true,"email":"user@example.com"}
 *
 * No OTP or password is ever written to logs, disk, reports, or analytics.
 * Delivery only works when the endpoints and public client key are configured
 * in local.properties at build time. Never ship a service-role/private key in
 * an Android APK.
 *
 * Supabase Auth is supported without a custom backend. Point the URLs at:
 *  - https://<project-ref>.supabase.co/auth/v1/otp
 *  - https://<project-ref>.supabase.co/auth/v1/verify
 * and use the project's anon/publishable key. The email templates must include
 * {{ .Token }} so the user receives a numeric code instead of only a link.
 */
class OtpRepository(
    private val requestUrl: String = BuildConfig.OTP_REQUEST_URL,
    private val verifyUrl: String = BuildConfig.OTP_VERIFY_URL,
    private val apiKey: String = BuildConfig.OTP_API_KEY,
) {
    val isConfigured: Boolean
        get() = requestUrl.isNotBlank() && verifyUrl.isNotBlank() && apiKey.isNotBlank()

    private val isSupabaseAuth: Boolean
        get() = requestUrl.endpointPath().endsWith("/auth/v1/otp") &&
            verifyUrl.endpointPath().endsWith("/auth/v1/verify")

    suspend fun request(target: OtpTarget): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            checkConfiguration()
            post(requestUrl, requestPayload(target))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: OtpException) {
            Result.failure(IllegalStateException(e.message ?: "Could not request an OTP."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach the recovery service. Check your connection and try again."))
        }
    }

    /**
     * Returns the verified account email. SMS recovery requires the service to
     * return the email linked to the phone number so the local account can be
     * updated without storing phone numbers on the device.
     */
    suspend fun verify(target: OtpTarget, otp: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            checkConfiguration()
            if (otp.length !in 4..10 || otp.any { !it.isDigit() }) {
                return@withContext Result.failure(IllegalArgumentException("Enter the numeric OTP from your message."))
            }
            val response = post(verifyUrl, verifyPayload(target, otp))
            val verified = response.optBoolean("verified", false) ||
                response.has("access_token") ||
                response.optJSONObject("user")?.has("email") == true
            if (!verified) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        response.optString("message").takeIf { it.isNotBlank() }
                            ?: "The OTP is invalid or expired.",
                    ),
                )
            }
            val email = when (target.channel) {
                OtpChannel.EMAIL -> target.destination
                OtpChannel.SMS -> response.optString("email")
                    .ifBlank { response.optJSONObject("user")?.optString("email").orEmpty() }
            }
            if (email.isBlank() || !email.contains('@')) {
                return@withContext Result.failure(
                    IllegalStateException("The recovery service did not return the email linked to this phone number."),
                )
            }
            Result.success(email.lowercase())
        } catch (e: CancellationException) {
            throw e
        } catch (e: OtpException) {
            Result.failure(IllegalStateException(e.message ?: "Could not verify the OTP."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach the recovery service. Check your connection and try again."))
        }
    }

    private fun requestPayload(target: OtpTarget): JSONObject =
        if (isSupabaseAuth) {
            JSONObject().apply {
                if (target.channel == OtpChannel.EMAIL) put("email", target.destination)
                else put("phone", target.destination)
                // Local ThreatNexus accounts are not synced to Supabase. This
                // lets Supabase Auth create the verification identity on demand.
                put("create_user", true)
            }
        } else {
            JSONObject().apply {
                put("destination", target.destination)
                put("channel", target.channel.name)
            }
        }

    private fun verifyPayload(target: OtpTarget, otp: String): JSONObject =
        if (isSupabaseAuth) {
            JSONObject().apply {
                if (target.channel == OtpChannel.EMAIL) put("email", target.destination)
                else put("phone", target.destination)
                put("token", otp)
                put("type", if (target.channel == OtpChannel.EMAIL) "email" else "sms")
            }
        } else {
            JSONObject().apply {
                put("destination", target.destination)
                put("channel", target.channel.name)
                put("otp", otp)
            }
        }

    private fun String.endpointPath(): String = substringBefore('?').trimEnd('/')

    private fun checkConfiguration() {
        if (!isConfigured) {
            throw OtpException(
                "Password reset is not configured in this build. Set otp.requestUrl, otp.verifyUrl, and otp.apiKey " +
                    "in local.properties, then rebuild the app.",
            )
        }
        if (!requestUrl.startsWith("https://") || !verifyUrl.startsWith("https://")) {
            throw OtpException("OTP endpoints must use HTTPS.")
        }
    }

    private fun post(url: String, payload: JSONObject): JSONObject {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 20_000
            doOutput = true
            useCaches = false
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("apikey", apiKey)
            // New Supabase publishable keys (sb_publishable_...) are not JWTs.
            // They belong in apikey only; sending one as a Bearer token is rejected.
            if (!isSupabaseAuth || apiKey.startsWith("eyJ")) {
                setRequestProperty("Authorization", "Bearer $apiKey")
            }
        }
        return try {
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw OtpException(readError(body) ?: "Recovery service returned HTTP $code.")
            }
            if (body.isBlank()) JSONObject() else JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    /** Extracts a safe, short error message. Never echoes the request body or OTP. */
    private fun readError(body: String): String? {
        if (body.isBlank()) return null
        return runCatching {
            val json = JSONObject(body)
            sequenceOf("error_description", "message", "error", "msg")
                .map { json.optString(it) }
                .firstOrNull { it.isNotBlank() }
                ?.take(200)
        }.getOrNull()
    }

    private class OtpException(message: String) : Exception(message)
}
