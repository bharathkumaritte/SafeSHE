package com.safeshe.app

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class RegisterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        val name = findViewById<EditText>(R.id.etName)
        val email = findViewById<EditText>(R.id.etEmail)
        val pass = findViewById<EditText>(R.id.etPassword)
        findViewById<Button>(R.id.btnRegister).setOnClickListener {
            val n = name.text.toString().trim()
            val e = email.text.toString().trim()
            val p = pass.text.toString()
            if (n.isEmpty() || e.isEmpty()) { toast("Enter your name and email"); return@setOnClickListener }
            if (p.length < 6) { toast("Password must be at least 6 characters"); return@setOnClickListener }
            FirebaseAuth.getInstance().createUserWithEmailAndPassword(e, p)
                .addOnSuccessListener { result ->
                    val uid = result.user?.uid
                    if (uid != null) {
                        FirebaseDatabase.getInstance().getReference("users").child(uid)
                            .child("profile").setValue(mapOf("name" to n, "email" to e))
                    }
                    startActivity(Intent(this, MainActivity::class.java))
                    finishAffinity()
                }
                .addOnFailureListener { toast(it.message ?: "Sign up failed") }
        }
        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
    }
}
