package com.safeshe.app

import android.content.Context
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import org.json.JSONArray
import org.json.JSONObject

data class Contact(val id: String, val name: String, val phone: String)

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

/** Local cache of emergency contacts so the alert service can send SMS without the UI. */
object ContactStore {
    private const val PREFS = "safeshe"

    fun save(ctx: Context, list: List<Contact>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("phone", it.phone)) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("contacts", arr.toString()).apply()
    }

    fun load(ctx: Context): List<Contact> {
        val s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("contacts", "[]") ?: "[]"
        val arr = JSONArray(s)
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Contact(o.getString("id"), o.getString("name"), o.getString("phone"))
        }
    }

    fun parse(s: DataSnapshot): List<Contact> = s.children.mapNotNull { c ->
        val n = c.child("name").getValue(String::class.java)
        val p = c.child("phone").getValue(String::class.java)
        val k = c.key
        if (n != null && p != null && k != null) Contact(k, n, p) else null
    }

    /** Pull contacts from Firebase once and refresh the local cache. */
    fun sync(ctx: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseDatabase.getInstance().getReference("users").child(uid).child("contacts")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(s: DataSnapshot) = save(ctx.applicationContext, parse(s))
                override fun onCancelled(e: DatabaseError) {}
            })
    }
}
