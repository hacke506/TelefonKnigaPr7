package com.example.telefonkniga

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ContactAdapter(
    private val store: ContactStore,
    private val scope: CoroutineScope,
    private val open: (Contact) -> Unit,
) : ListAdapter<Contact, ContactAdapter.Row>(ContactDiff) {
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_contact, parent, false)
        return Row(view)
    }

    override fun onBindViewHolder(holder: Row, position: Int) = holder.bind(getItem(position))

    override fun onViewRecycled(holder: Row) = holder.clearAvatar()

    internal inner class Row(view: View) : RecyclerView.ViewHolder(view) {
        private val avatar = view.findViewById<ImageView>(R.id.contactAvatar).apply {
            clipToOutline = true
        }
        private val name = view.findViewById<TextView>(R.id.contactName)
        private val details = view.findViewById<TextView>(R.id.contactDetails)
        private var imageJob: Job? = null

        fun bind(contact: Contact) {
            clearAvatar()
            store.avatarFile(contact)?.let { file ->
                imageJob = scope.launch {
                    val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
                    avatar.showContactAvatar(bitmap)
                }
            }

            name.text = contact.displayName
            details.text = listOf(contact.company, contact.phone).filter(String::isNotBlank)
                .joinToString("\n")
            details.isVisible = details.text.isNotEmpty()
            itemView.setOnClickListener { open(contact) }
        }

        fun clearAvatar() {
            imageJob?.cancel()
            imageJob = null
            avatar.showContactAvatar(null)
        }
    }

    private object ContactDiff : DiffUtil.ItemCallback<Contact>() {
        override fun areItemsTheSame(oldItem: Contact, newItem: Contact): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: Contact, newItem: Contact): Boolean =
            oldItem == newItem
    }
}
