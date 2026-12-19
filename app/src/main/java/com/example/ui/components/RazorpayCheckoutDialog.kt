package com.example.ui.components

import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.remote.ExternalIntegrationsService
import org.json.JSONObject

class RazorpayBridge(
    private val onSuccess: (paymentId: String, signature: String) -> Unit,
    private val onError: (reason: String) -> Unit
) {
    @JavascriptInterface
    fun handleSuccess(paymentId: String, signature: String) {
        onSuccess(paymentId, signature)
    }

    @JavascriptInterface
    fun handleError(reason: String) {
        onError(reason)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RazorpayCheckoutDialog(
    orderNumber: String,
    amountInr: Double,
    customerName: String,
    customerEmail: String,
    customerPhone: String,
    onPaymentSuccess: (paymentId: String, signature: String) -> Unit,
    onPaymentFailure: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    val isConfigured = ExternalIntegrationsService.isRazorpayConfigured()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.padding(4.dp))
                        Column {
                            Text("Razorpay Test Checkout", style = MaterialTheme.typography.titleMedium)
                            Text("Order #$orderNumber • ₹${amountInr.toInt()}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close Razorpay")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!isConfigured) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Razorpay Test Key Not Configured",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "To launch live Razorpay Test Mode checkout, add your public test key (RAZORPAY_KEY_ID=rzp_test_...) in AI Studio Secrets. AquaPure never fakes payment approvals when keys are absent.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    onPaymentFailure("RAZORPAY_KEY_ID is not configured in Secrets")
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Return & Use Cash on Delivery")
                            }
                        }
                    }
                } else {
                    val amountPaise = (amountInr * 100).toLong().coerceAtLeast(100L)
                    val safeName = JSONObject.quote(customerName)
                    val safeEmail = JSONObject.quote(customerEmail)
                    val safePhone = JSONObject.quote(customerPhone)
                    val safeKey = JSONObject.quote(BuildConfig.RAZORPAY_KEY_ID)
                    val safeOrder = JSONObject.quote(orderNumber)

                    val html = """
                        <!DOCTYPE html>
                        <html>
                        <head>
                          <meta name="viewport" content="width=device-width, initial-scale=1.0">
                          <script src="https://checkout.razorpay.com/v1/checkout.js"></script>
                          <style>
                            body { font-family: sans-serif; display: flex; align-items: center; justify-content: center; height: 90vh; background: #f6faff; margin: 0; }
                            .box { text-align: center; padding: 24px; background: white; border-radius: 16px; box-shadow: 0 4px 18px rgba(0,0,0,0.08); }
                            button { background: #0060B4; color: white; border: none; padding: 12px 24px; border-radius: 10px; font-size: 16px; font-weight: 600; cursor: pointer; }
                          </style>
                        </head>
                        <body>
                          <div class="box">
                            <h3>AquaPure Secure Checkout</h3>
                            <p>Amount: INR ${amountInr.toInt()}</p>
                            <button onclick="openCheckout()">Pay with Razorpay Test Mode</button>
                          </div>
                          <script>
                            function openCheckout() {
                              var options = {
                                "key": $safeKey,
                                "amount": $amountPaise,
                                "currency": "INR",
                                "name": "AquaPure Smart Water",
                                "description": "Order " + $safeOrder,
                                "prefill": {
                                  "name": $safeName,
                                  "email": $safeEmail,
                                  "contact": $safePhone
                                },
                                "theme": { "color": "#0060B4" },
                                "handler": function (response) {
                                  RazorpayBridge.handleSuccess(
                                    response.razorpay_payment_id || "",
                                    response.razorpay_signature || "test_sig"
                                  );
                                },
                                "modal": {
                                  "ondismiss": function() {
                                    RazorpayBridge.handleError("Payment cancelled by user");
                                  }
                                }
                              };
                              var rzp = new Razorpay(options);
                              rzp.on('payment.failed', function (response) {
                                RazorpayBridge.handleError(
                                  (response.error && response.error.description) ? response.error.description : "Payment failed"
                                );
                              });
                              rzp.open();
                            }
                            window.onload = function() { setTimeout(openCheckout, 350); };
                          </script>
                        </body>
                        </html>
                    """.trimIndent()

                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                webViewClient = WebViewClient()
                                addJavascriptInterface(
                                    RazorpayBridge(
                                        onSuccess = { pid, sig ->
                                            post { onPaymentSuccess(pid, sig) }
                                        },
                                        onError = { err ->
                                            post { onPaymentFailure(err) }
                                        }
                                    ),
                                    "RazorpayBridge"
                                )
                                loadDataWithBaseURL("https://aquapure.local/", html, "text/html", "UTF-8", null)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}
