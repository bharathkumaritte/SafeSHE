package com.safeshe.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class ContactActivity : AppCompatActivity() {
    private val items = mutableListOf<Contact>()
    private lateinit var adapter: ContactAdapter
    private var ref: DatabaseReference? = null
    private var listener: ValueEventListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contact)
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) { finish(); return }
        val r = FirebaseDatabase.getInstance().getReference("users").child(uid).child("contacts")
        ref = r

        val etName = findViewById<EditText>(R.id.etName)
        val etPhone = findViewById<EditText>(R.id.etPhone)
        val rv = findViewById<RecyclerView>(R.id.rvContacts)
        rv.layoutManager = LinearLayoutManager(this)
        adapter = ContactAdapter(items) { c -> r.child(c.id).removeValue() }
        rv.adapter = adapter

        findViewById<Button>(R.id.btnAdd).setOnClickListener {
            val n = etName.text.toString().trim()
            val p = etPhone.text.toString().trim()
            if (n.isEmpty() || p.length < 7) { toast("Enter a name and a valid phone number"); return@setOnClickListener }
            val key = r.push().key ?: return@setOnClickListener
            r.child(key).setValue(mapOf("name" to n, "phone" to p))
            etName.text.clear(); etPhone.text.clear()
        }

        listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                items.clear()
                items.addAll(ContactStore.parse(s))
                adapter.notifyDataSetChanged()
                ContactStore.save(applicationContext, items.toList())
            }
            override fun onCancelled(e: DatabaseError) { toast(e.message) }
        }
        r.addValueEventListener(listener!!)
    }

    override fun onDestroy() {
        super.onDestroy()
        listener?.let { ref?.removeEventListener(it) }
    }
}

class ContactAdapter(
    private val data: List<Contact>,
    private val onDelete: (Contact) -> Unit
) : RecyclerView.Adapter<ContactAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val name: TextView = v.findViewById(R.id.tvName)
        val phone: TextView = v.findViewById(R.id.tvPhone)
        val del: Button = v.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        val c = data[position]
        h.name.text = c.name
        h.phone.text = c.phone
        h.del.setOnClickListener { onDelete(c) }
    }

    override fun getItemCount() = data.size
}
