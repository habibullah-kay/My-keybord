package com.example.mykeyboard

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

// স্ক্যান করা লেখার ডাকবাক্স: স্ক্যানার এখানে রাখে, কিবোর্ড এখান থেকে নেয়
object ScanBridge {

    private var pending: String? = null

    fun put(text: String) {
        pending = text
    }

    // থাকলে একবারই দেয়, তারপর খালি করে
    fun take(): String? {
        val t = pending
        pending = null
        return t
    }
}

// দেখা যায় না এমন পর্দা: শুধু স্ক্যানার খুলে, ফল রেখে নিজে বন্ধ হয়
class ScanActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // সব ধরনের QR ও বারকোড পড়বে
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()

        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val text = barcode.rawValue ?: barcode.displayValue
                if (!text.isNullOrEmpty()) {
                    ScanBridge.put(text)
                }
                finish()
            }
            .addOnCanceledListener {
                finish()
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "স্ক্যানার চালু করা যায়নি। ইন্টারনেট চালু করে আবার চেষ্টা করুন",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
    }
}
