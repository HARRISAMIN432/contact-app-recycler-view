package com.example.cs160

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ContactAdapter(
    private val contactList: MutableList<contact>,
    private val listener: OnContactActionListener
) : RecyclerView.Adapter<ContactAdapter.ContactViewHolder>() {

    private var filteredList: MutableList<contact> = contactList.toMutableList()

    interface OnContactActionListener {
        fun onItemClick(contact: contact)
        fun onEditClick(contact: contact)
        fun onDeleteClick(contact: contact)
    }

    class ContactViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivProfileImage: ImageView = itemView.findViewById(R.id.ivProfileImage)
        val tvInitial: TextView      = itemView.findViewById(R.id.tvInitial)
        val tvContactName: TextView  = itemView.findViewById(R.id.tvContactName)
        val tvContactPhone: TextView = itemView.findViewById(R.id.tvContactPhone)
        val btnEdit: Button          = itemView.findViewById(R.id.btnEdit)
        val btnDelete: Button        = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_contact, parent, false)
        return ContactViewHolder(view)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val c = filteredList[position]

        holder.tvContactName.text  = c.name
        holder.tvContactPhone.text = c.phone

        // Show profile image OR coloured initial circle
        if (c.profileImageUri != null) {
            holder.ivProfileImage.setImageURI(c.profileImageUri)
            holder.ivProfileImage.visibility = View.VISIBLE
            holder.tvInitial.visibility      = View.GONE
        } else {
            holder.ivProfileImage.visibility = View.GONE
            holder.tvInitial.visibility      = View.VISIBLE
            holder.tvInitial.text = c.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        }

        holder.itemView.setOnClickListener { listener.onItemClick(c) }
        holder.btnEdit.setOnClickListener  { listener.onEditClick(c) }
        holder.btnDelete.setOnClickListener{ listener.onDeleteClick(c) }
    }

    override fun getItemCount(): Int = filteredList.size

    fun refreshList(query: String = "") = applyFilter(query)

    fun applyFilter(query: String) {
        filteredList = if (query.isBlank()) {
            contactList.toMutableList()
        } else {
            val q = query.trim().lowercase()
            contactList.filter {
                it.name.lowercase().contains(q) || it.phone.contains(q)
            }.toMutableList()
        }
        notifyDataSetChanged()
    }

    fun sortList(ascending: Boolean, currentQuery: String = "") {
        if (ascending) contactList.sortBy   { it.name.lowercase() }
        else           contactList.sortByDescending { it.name.lowercase() }
        applyFilter(currentQuery)
    }
}