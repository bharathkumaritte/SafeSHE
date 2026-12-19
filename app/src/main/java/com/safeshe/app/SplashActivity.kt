package com.safeshe.app

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        findViewById<Button>(R.id.btnGetStarted).setOnClickListener {
            val next = if (FirebaseAuth.getInstance().currentUser != null) MainActivity::class.java
            else LoginActivity::class.java
            startActivity(Intent(this, next))
            finish()
        }
    }
}
