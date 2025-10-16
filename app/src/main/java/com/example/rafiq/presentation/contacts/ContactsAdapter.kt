package com.example.rafiq.presentation.contacts

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import androidx.core.content.ContextCompat.getString
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.example.rafiq.R
import com.example.rafiq.data.local.relations.ContactWithPhoneNumbers
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import javax.inject.Inject

class ContactsAdapter @Inject constructor(
    private val viewModel: ContactsVM
) : ListAdapter<ContactWithPhoneNumbers, ContactsAdapter.ContactViewHolder>(
    ContactDiffCallback()
) {

    var onItemClick: ((ContactWithPhoneNumbers) -> Unit)? = null
    var onEditClick: ((ContactWithPhoneNumbers) -> Unit)? = null

    class ContactViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val img: ImageView = view.findViewById(R.id.contact_img)
        val name: TextView = view.findViewById(R.id.contact_name)
        val relationship: TextView = view.findViewById(R.id.contact_relationship)
        val phoneNumbersContainer: LinearLayout = view.findViewById(R.id.phone_numbers_container)
        val isEmergency: ImageView = view.findViewById(R.id.contact_emergency)
        val optionsMenu: ImageButton = view.findViewById(R.id.options_menu)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val layout = LayoutInflater.from(parent.context).inflate(R.layout.contact_item, parent, false)
        return ContactViewHolder(layout)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contactWithPhones = getItem(position)
        val contact = contactWithPhones.contact

        holder.name.text = contact.name
        holder.relationship.text = contact.relationship

        holder.phoneNumbersContainer.removeAllViews()
        contactWithPhones.phoneNumbers.forEach { phone ->
            val phoneTextView = TextView(holder.itemView.context).apply {
                text = phone.phoneNumber
                textSize = 16f
                setPadding(0, 0, 0, 4)
            }
            holder.phoneNumbersContainer.addView(phoneTextView)
        }

        holder.img.setBackgroundResource(R.drawable.contact_background)
        holder.img.clipToOutline = true

        // Load image from URL if it exists and is a valid HTTP URL
        if (!contact.image.isNullOrEmpty() && contact.image.startsWith("http")) {
            Glide.with(holder.img.context)
                .load(contact.image)
                .apply(RequestOptions().fitCenter())
                .placeholder(R.drawable.transparent_person)
                .error(R.drawable.transparent_person)
                .into(holder.img)
        } else {
            Glide.with(holder.img.context)
                .load(R.drawable.transparent_person)
                .apply(RequestOptions().fitCenter())
                .into(holder.img)
        }

        holder.isEmergency.isVisible = contact.isEmergency

        holder.optionsMenu.setOnClickListener { view ->
            val popupMenu = PopupMenu(view.context, view)
            popupMenu.menuInflater.inflate(R.menu.contact_menu, popupMenu.menu)
            popupMenu.setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.contact_edit -> {
                        onEditClick?.invoke(contactWithPhones)
                        true
                    }
                    R.id.contact_delete -> {
                        MaterialAlertDialogBuilder(holder.itemView.context)
                            .setTitle(getString(holder.itemView.context, R.string.delete_contact))
                            .setMessage(getString(holder.itemView.context, R.string.delet_contact_warning))
                            .setPositiveButton(getString(holder.itemView.context, R.string.yes)) { _, _ ->
                                viewModel.deleteContact(contact.id, viewModel.getCurrentUserId())
                            }
                            .setNegativeButton(getString(holder.itemView.context, R.string.no)) { dialog, _ ->
                                dialog.dismiss()
                            }
                            .show()
                        true
                    }
                    R.id.contact_call -> {
                        val phoneNumber = contactWithPhones.phoneNumbers.firstOrNull()?.phoneNumber
                        if (phoneNumber != null) {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneNumber"))
                            view.context.startActivity(intent)
                        }
                        true
                    }
                    else -> false
                }
            }
            popupMenu.show()
        }

        holder.itemView.setOnClickListener {
            onItemClick?.invoke(contactWithPhones)
        }
    }
}

class ContactDiffCallback : DiffUtil.ItemCallback<ContactWithPhoneNumbers>() {
    override fun areItemsTheSame(oldItem: ContactWithPhoneNumbers, newItem: ContactWithPhoneNumbers): Boolean {
        return oldItem.contact.id == newItem.contact.id
    }

    override fun areContentsTheSame(oldItem: ContactWithPhoneNumbers, newItem: ContactWithPhoneNumbers): Boolean {
        // Compare contact fields
        if (oldItem.contact.name != newItem.contact.name ||
            oldItem.contact.relationship != newItem.contact.relationship ||
            oldItem.contact.isEmergency != newItem.contact.isEmergency ||
            oldItem.contact.image != newItem.contact.image
        ) {
            return false
        }

        // Compare phone numbers
        val oldPhones = oldItem.phoneNumbers
        val newPhones = newItem.phoneNumbers
        if (oldPhones.size != newPhones.size) {
            return false
        }

        // Compare each phone number's phoneNumber field
        for (i in oldPhones.indices) {
            if (oldPhones[i].phoneNumber != newPhones[i].phoneNumber) {
                return false
            }
        }

        return true
    }
}