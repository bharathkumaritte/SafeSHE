package com.safeshe.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONObject
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val permissions: Array<String> = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    private lateinit var root: View
    private lateinit var tvWeather: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java)); finish(); return
        }
        setContentView(R.layout.activity_main)
        root = findViewById(R.id.root)
        tvWeather = findViewById(R.id.tvWeather)
        ContactStore.sync(this)

        if (!permissions.all { granted(it) }) ActivityCompat.requestPermissions(this, permissions, 1)
        else loadWeather()

        findViewById<Button>(R.id.btnPanic).setOnClickListener { panic() }
        findViewById<Button>(R.id.btnSafe).setOnClickListener {
            SafetyService.send(this, SafetyService.ACTION_SAFE)
            toast("Alert stopped. Contacts were told you are safe.")
        }

        val prefs = getSharedPreferences("safeshe", MODE_PRIVATE)
        val sw = findViewById<SwitchMaterial>(R.id.swShake)
        sw.isChecked = prefs.getBoolean("shake_on", false)
        sw.setOnCheckedChangeListener { _, on ->
            if (on && !granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
                sw.isChecked = false
                ActivityCompat.requestPermissions(this, permissions, 1)
            } else {
                SafetyService.send(this, if (on) SafetyService.ACTION_SHAKE_ON else SafetyService.ACTION_SHAKE_OFF)
            }
        }

        findViewById<Button>(R.id.btnContacts).setOnClickListener { go(ContactActivity::class.java) }
        findViewById<Button>(R.id.btnLaws).setOnClickListener { go(LawsActivity::class.java) }
        findViewById<Button>(R.id.btnDefence).setOnClickListener { go(SelfDefenceActivity::class.java) }
        findViewById<Button>(R.id.btnSms).setOnClickListener { go(SmsActivity::class.java) }
        findViewById<Button>(R.id.btnLogout).setOnClickListener {
            SafetyService.send(this, SafetyService.ACTION_SAFE)
            FirebaseAuth.getInstance().signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finishAffinity()
        }
    }

    private fun go(c: Class<*>) = startActivity(Intent(this, c))

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun panic() {
        val contacts = ContactStore.load(this)
        if (contacts.isEmpty()) {
            toast("Add at least one emergency contact first")
            go(ContactActivity::class.java)
            return
        }
        if (!granted(Manifest.permission.SEND_SMS) || !granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            toast("SMS and location permissions are required")
            ActivityCompat.requestPermissions(this, permissions, 1)
            return
        }
        SafetyService.send(this, SafetyService.ACTION_PANIC)
        toast("Alert sent. Sharing your location with your contacts.")
        if (granted(Manifest.permission.CALL_PHONE)) {
            startActivity(Intent(Intent.ACTION_CALL, Uri.parse("tel:${contacts[0].phone}")))
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        loadWeather()
    }

    @SuppressLint("MissingPermission")
    private fun loadWeather() {
        if (BuildConfig.OWM_API_KEY.isBlank() || !granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            tvWeather.text = "Stay safe out there"
            return
        }
        LocationServices.getFusedLocationProviderClient(this).lastLocation.addOnSuccessListener { loc ->
            if (loc == null) return@addOnSuccessListener
            thread {
                try {
                    val url = URL("https://api.openweathermap.org/data/2.5/weather?lat=${loc.latitude}" +
                            "&lon=${loc.longitude}&units=metric&appid=${BuildConfig.OWM_API_KEY}")
                    val json = JSONObject(url.readText())
                    val main = json.getJSONArray("weather").getJSONObject(0).getString("main")
                    val temp = json.getJSONObject("main").getDouble("temp")
                    val city = json.optString("name")
                    runOnUiThread { applyWeather(main, temp, city) }
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun applyWeather(main: String, temp: Double, city: String) {
        tvWeather.text = "$city  ${temp.toInt()}°C  ·  $main"
        root.setBackgroundColor(
            when (main) {
                "Clear" -> Color.parseColor("#FFF3C4")
                "Rain", "Drizzle", "Thunderstorm" -> Color.parseColor("#CFE3F5")
                "Clouds", "Mist", "Haze", "Fog" -> Color.parseColor("#E3E3E3")
                else -> Color.WHITE
            }
        )
    }
}
