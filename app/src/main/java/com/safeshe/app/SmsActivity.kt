package com.safeshe.app

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class SmsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sms)
        val prefs = getSharedPreferences("safeshe", MODE_PRIVATE)
        val etMsg = findViewById<EditText>(R.id.etMessage)
        val etInt = findViewById<EditText>(R.id.etInterval)
        val tvPreview = findViewById<TextView>(R.id.tvPreview)

        etMsg.setText(prefs.getString("alert_msg", SafetyService.DEFAULT_MESSAGE))
        etInt.setText(prefs.getInt("interval_sec", 30).toString())

        fun preview() {
            tvPreview.text = "Contacts will receive:\n\n${etMsg.text}\nLocation: https://maps.google.com/?q=LAT,LNG"
        }
        preview()

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val msg = etMsg.text.toString().trim().ifEmpty { SafetyService.DEFAULT_MESSAGE }
            val sec = (etInt.text.toString().toIntOrNull() ?: 30).coerceIn(10, 600)
            prefs.edit().putString("alert_msg", msg).putInt("interval_sec", sec).apply()
            etInt.setText(sec.toString())
            preview()
            toast("Saved")
        }
    }
}
