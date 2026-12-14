package com.example.telefonkniga

import android.content.Context
import androidx.core.content.edit
import java.io.File
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

internal data class Contact(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val surname: String = "",
    val middleName: String = "",
    val company: String = "",
    val phone: String = "",
    val avatar: String? = null,
) {
    val displayName: String
        get() = listOf(surname, name, middleName).filter(String::isNotBlank).joinToString(" ")

    fun matchesName(query: String): Boolean {
        val fullName = displayName
        return query.trim().split(Regex("\\s+")).all { term ->
            fullName.contains(term, ignoreCase = true)
        }
    }
}

internal class ContactStore(context: Context) {
    private val preferences = context.getSharedPreferences("contact_list", Context.MODE_PRIVATE)
    private val avatarDirectory = File(context.filesDir, "contact_avatars")

    fun read(): List<Contact> {
        val entries = JSONArray(preferences.getString("contacts", "[]") ?: "[]")
        return List(entries.length()) { index ->
            val entry = entries.optJSONObject(index)
            if (entry?.has("id") == true) {
                Contact(
                    id = entry.getString("id"),
                    name = entry.optString("name"),
                    surname = entry.optString("surname"),
                    middleName = entry.optString("middleName"),
                    company = entry.optString("company"),
                    phone = entry.optString("phone"),
                    avatar = entry.optString("avatar").ifBlank { null },
                )
            } else {
                val text = entry?.optString("text") ?: entries.getString(index)
                val fields = text.split("\nКомпания: ", limit = 2)
                Contact(
                    id = "legacy-$index",
                    name = fields.first(),
                    company = fields.getOrElse(1) { "" },
                    phone = entry?.optString("phone").orEmpty(),
                )
            }
        }
    }

    fun avatarFile(contact: Contact): File? =
        contact.avatar?.let { File(avatarDirectory, it) }

    @Throws(IOException::class)
    fun save(contact: Contact, avatarBytes: ByteArray?): Unit = synchronized(writeLock) {
        val contacts = read().toMutableList()
        val index = contacts.indexOfFirst { it.id == contact.id }
        val previous = contacts.getOrNull(index)
        val newAvatar = avatarBytes?.let { File(avatarDirectory, "${UUID.randomUUID()}.jpg") }

        try {
            if (newAvatar != null && avatarBytes != null) {
                if (!avatarDirectory.isDirectory && !avatarDirectory.mkdirs()) {
                    throw IOException("Could not create contact avatar directory")
                }
                newAvatar.writeBytes(avatarBytes)
            }

            val updated = contact.copy(avatar = newAvatar?.name ?: previous?.avatar)
            if (index >= 0) contacts[index] = updated else contacts.add(updated)
            write(contacts)
        } catch (error: IOException) {
            newAvatar?.delete()
            throw error
        }

        if (newAvatar != null && previous != null) avatarFile(previous)?.delete()
    }

    @Throws(IOException::class)
    fun delete(id: String): Unit = synchronized(writeLock) {
        val contacts = read()
        val contact = contacts.firstOrNull { it.id == id } ?: return@synchronized
        write(contacts.filterNot { it.id == id })
        avatarFile(contact)?.delete()
    }

    private fun write(contacts: List<Contact>) {
        val entries = JSONArray()
        for (contact in contacts) {
            entries.put(JSONObject().apply {
                put("id", contact.id)
                put("name", contact.name)
                put("surname", contact.surname)
                put("middleName", contact.middleName)
                put("company", contact.company)
                put("phone", contact.phone)
                put("avatar", contact.avatar)
            })
        }
        val oldContents = preferences.getString("contacts", null)
        if (!preferences.edit().putString("contacts", entries.toString()).commit()) {
            preferences.edit { putString("contacts", oldContents) }
            throw IOException("Could not save contacts")
        }
    }

    private companion object {
        val writeLock = Any()
    }
}
