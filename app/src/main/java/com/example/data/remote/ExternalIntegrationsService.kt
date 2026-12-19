package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ExternalDeliveryResult(
    val configured: Boolean,
    val sent: Boolean,
    val statusLabel: String
)

object ExternalIntegrationsService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun isRealConfigValue(value: String): Boolean =
        value.isNotBlank() &&
            !value.startsWith("YOUR_", ignoreCase = true) &&
            !value.contains("PLACEHOLDER", ignoreCase = true) &&
            !value.startsWith("MY_", ignoreCase = true)

    fun isRazorpayConfigured(): Boolean = isRealConfigValue(BuildConfig.RAZORPAY_KEY_ID)

    fun isEmailJsConfigured(): Boolean =
        isRealConfigValue(BuildConfig.EMAILJS_SERVICE_ID) &&
            isRealConfigValue(BuildConfig.EMAILJS_TEMPLATE_ID) &&
            isRealConfigValue(BuildConfig.EMAILJS_PUBLIC_KEY)

    fun isTextBeeConfigured(): Boolean =
        isRealConfigValue(BuildConfig.TEXTBEE_API_KEY) &&
            isRealConfigValue(BuildConfig.TEXTBEE_DEVICE_ID)

    suspend fun sendEmailNotification(
        toEmail: String,
        toName: String,
        subject: String,
        message: String,
        referenceId: String
    ): ExternalDeliveryResult = withContext(Dispatchers.IO) {
        if (!isEmailJsConfigured()) {
            return@withContext ExternalDeliveryResult(
                configured = false,
                sent = false,
                statusLabel = "EmailJS not configured (add keys in Secrets)"
            )
        }
        try {
            val payload = JSONObject().apply {
                put("service_id", BuildConfig.EMAILJS_SERVICE_ID)
                put("template_id", BuildConfig.EMAILJS_TEMPLATE_ID)
                put("user_id", BuildConfig.EMAILJS_PUBLIC_KEY)
                put("template_params", JSONObject().apply {
                    put("to_email", toEmail)
                    put("to_name", toName)
                    put("subject", subject)
                    put("message", message)
                    put("reference_id", referenceId)
                })
            }
            val request = Request.Builder()
                .url("https://api.emailjs.com/api/v1.0/email/send")
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ExternalDeliveryResult(true, true, "Sent via EmailJS")
                } else {
                    ExternalDeliveryResult(true, false, "EmailJS HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            ExternalDeliveryResult(true, false, "EmailJS failed: ${e.message ?: "Network error"}")
        }
    }

    suspend fun sendSmsNotification(
        phoneNumber: String,
        message: String
    ): ExternalDeliveryResult = withContext(Dispatchers.IO) {
        if (!isTextBeeConfigured()) {
            return@withContext ExternalDeliveryResult(
                configured = false,
                sent = false,
                statusLabel = "TextBee SMS not configured"
            )
        }
        if (phoneNumber.isBlank()) {
            return@withContext ExternalDeliveryResult(
                configured = true,
                sent = false,
                statusLabel = "SMS skipped (no phone number)"
            )
        }
        try {
            val payload = JSONObject().apply {
                put("recipients", JSONArray().put(phoneNumber))
                put("message", message)
            }
            val request = Request.Builder()
                .url("https://api.textbee.dev/api/v1/gateway/devices/${BuildConfig.TEXTBEE_DEVICE_ID}/send-sms")
                .addHeader("x-api-key", BuildConfig.TEXTBEE_API_KEY)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ExternalDeliveryResult(true, true, "Sent via TextBee")
                } else {
                    ExternalDeliveryResult(true, false, "TextBee HTTP ${response.code}")
                }
            }
        } catch (e: Exception) {
            ExternalDeliveryResult(true, false, "TextBee failed: ${e.message ?: "Network error"}")
        }
    }

    suspend fun verifyRazorpaySignatureIfConfigured(
        orderId: String,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String
    ): String = withContext(Dispatchers.IO) {
        val verifyUrl = BuildConfig.RAZORPAY_VERIFY_URL
        if (!isRealConfigValue(verifyUrl)) {
            return@withContext "Test payment captured ($razorpayPaymentId); configure RAZORPAY_VERIFY_URL for backend HMAC check"
        }
        try {
            val payload = JSONObject().apply {
                put("orderId", orderId)
                put("razorpay_order_id", razorpayOrderId)
                put("razorpay_payment_id", razorpayPaymentId)
                put("razorpay_signature", razorpaySignature)
            }
            val request = Request.Builder()
                .url(verifyUrl)
                .post(payload.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) "Verified via backend"
                else "Backend verify HTTP ${response.code}"
            }
        } catch (e: Exception) {
            "Verify error: ${e.message ?: "Network error"}"
        }
    }

    suspend fun reverseGeocodeOsm(latitude: Double, longitude: Double): Pair<String, String> =
        withContext(Dispatchers.IO) {
            try {
                val url =
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=$latitude&lon=$longitude"
                val request = Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "AquaPureAndroid/1.0 (support@aquapure.local)")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Pair(
                            "Lat %.4f, Lng %.4f".format(latitude, longitude),
                            ""
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val displayName = json.optString("display_name", "")
                    val addr = json.optJSONObject("address")
                    val city = addr?.optString("city")
                        ?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("state_district")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("state").orEmpty()
                    val postcode = addr?.optString("postcode").orEmpty()
                    val cleanAddress = displayName.ifBlank {
                        "Lat %.4f, Lng %.4f".format(latitude, longitude)
                    }
                    val cityZip = listOf(city, postcode).filter { it.isNotBlank() }.joinToString(" - ")
                    Pair(cleanAddress, cityZip)
                }
            } catch (_: Exception) {
                Pair("Lat %.4f, Lng %.4f".format(latitude, longitude), "")
            }
        }
}
