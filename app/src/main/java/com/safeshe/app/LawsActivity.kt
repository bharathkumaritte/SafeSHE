package com.safeshe.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

data class Law(val title: String, val summary: String, val details: String)

class LawsActivity : AppCompatActivity() {
    // General awareness only, not legal advice. Section numbers changed when the BNS replaced the IPC (July 2024).
    private val laws = listOf(
        Law("Emergency & helpline numbers", "Who to call right now",
            "Police / emergency: 112\nWomen helpline: 181\nNational Commission for Women WhatsApp/helpline: 7827170170\nChild helpline: 1098"),
        Law("Protection of Women from Domestic Violence Act, 2005", "Civil protection from abuse at home",
            "Protects women from physical, emotional, sexual and economic abuse by a partner or family members in a shared household. A woman can seek protection orders, residence orders and monetary relief through a Magistrate or a Protection Officer."),
        Law("Sexual Harassment of Women at Workplace (POSH) Act, 2013", "Safe workplace rights",
            "Every employer with 10 or more employees must set up an Internal Committee to receive and inquire into complaints of sexual harassment. Complaints are generally to be made within 3 months of the incident."),
        Law("Dowry Prohibition Act, 1961", "Giving or taking dowry is illegal",
            "Giving, taking or demanding dowry is punishable. Cruelty by a husband or his relatives in connection with dowry demands is a separate criminal offence (earlier IPC 498A, now BNS 85)."),
        Law("Stalking, voyeurism & harassment", "Offences covered by criminal law",
            "Outraging a woman's modesty (IPC 354 / BNS 74), sexual harassment (IPC 354A / BNS 75), voyeurism (IPC 354C / BNS 77) and stalking, including online (IPC 354D / BNS 78) are criminal offences."),
        Law("Zero FIR & your rights at a police station", "You can file anywhere",
            "A Zero FIR can be registered at any police station regardless of where the crime happened. A woman's statement should be recorded by a woman officer where possible, and you are entitled to a free copy of the FIR."),
        Law("Free legal aid", "Help if you cannot afford a lawyer",
            "Under the Legal Services Authorities Act, 1987, women are entitled to free legal services. Contact your District Legal Services Authority or call NALSA at 15100.")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_laws)
        val rv = findViewById<RecyclerView>(R.id.rvLaws)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = LawAdapter(laws)
    }
}

class LawAdapter(private val data: List<Law>) : RecyclerView.Adapter<LawAdapter.VH>() {
    private val expanded = mutableSetOf<Int>()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.tvTitle)
        val summary: TextView = v.findViewById(R.id.tvSummary)
        val details: TextView = v.findViewById(R.id.tvDetails)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_law, parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        val l = data[position]
        h.title.text = l.title
        h.summary.text = l.summary
        h.details.text = l.details
        h.details.visibility = if (position in expanded) View.VISIBLE else View.GONE
        h.itemView.setOnClickListener {
            if (!expanded.add(position)) expanded.remove(position)
            notifyItemChanged(position)
        }
    }

    override fun getItemCount() = data.size
}
