package com.example.telefonkniga

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddContact : AppCompatActivity() {
    private val store by lazy { ContactStore(this) }
    private lateinit var contact: Contact
    private lateinit var avatarView: ImageView
    private lateinit var saveButton: Button
    private lateinit var photoButton: Button
    private lateinit var deleteButton: Button
    private lateinit var cancelButton: Button
    private var selectedAvatar: ByteArray? = null
    private var isEditing = false
    private val savingBackGuard = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = Unit
    }

    private val pickImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) return@registerForActivityResult

            lifecycleScope.launch {
                photoButton.isEnabled = false
                saveButton.isEnabled = false
                deleteButton.isEnabled = false
                try {
                    selectedAvatar = withContext(Dispatchers.IO) { readAvatar(contentResolver, uri) }
                    showAvatar()
                } catch (_: IOException) {
                    showMessage(R.string.contact_photo_error)
                } catch (_: SecurityException) {
                    showMessage(R.string.contact_photo_error)
                } catch (_: IllegalArgumentException) {
                    showMessage(R.string.contact_photo_error)
                } finally {
                    photoButton.isEnabled = true
                    saveButton.isEnabled = true
                    deleteButton.isEnabled = true
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_contact)
        val contactId = intent.getStringExtra(EXTRA_CONTACT_ID)
        isEditing = contactId != null
        val existing = contactId?.let { id -> store.read().firstOrNull { it.id == id } }
        if (isEditing && existing == null) {
            showMessage(R.string.contact_missing)
            finish()
            return
        }

        contact = existing ?: Contact()
        selectedAvatar = savedInstanceState?.getByteArray(STATE_AVATAR)
        onBackPressedDispatcher.addCallback(this, savingBackGuard)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        avatarView = findViewById(R.id.imageView)
        saveButton = findViewById(R.id.buttonAdd)
        photoButton = findViewById(R.id.button6)
        deleteButton = findViewById(R.id.deleteContact)
        cancelButton = findViewById(R.id.button)

        val name = findViewById<EditText>(R.id.editTextName)
        val surname = findViewById<EditText>(R.id.editTextSurname)
        val middleName = findViewById<EditText>(R.id.editTextMiddleName)
        val company = findViewById<EditText>(R.id.editTextViewCompamy)
        val phone = findViewById<EditText>(R.id.editTextPhone)

        name.setText(contact.name)
        surname.setText(contact.surname)
        middleName.setText(contact.middleName)
        company.setText(contact.company)
        phone.setText(contact.phone)
        showAvatar()

        if (isEditing) {
            saveButton.setText(R.string.contact_save)
            deleteButton.visibility = View.VISIBLE
        }

        cancelButton.setOnClickListener { finish() }
        photoButton.setOnClickListener { pickImageLauncher.launch("image/*") }
        saveButton.setOnClickListener {
            val updated = contact.copy(
                name = name.text.toString().trim(),
                surname = surname.text.toString().trim(),
                middleName = middleName.text.toString().trim(),
                company = company.text.toString().trim(),
                phone = phone.text.toString().trim(),
            )
            if (updated.name.isEmpty() && updated.surname.isEmpty()) {
                name.error = getString(R.string.contact_name_required)
                name.requestFocus()
                return@setOnClickListener
            }

            changeContact(R.string.contact_save_error, resultId = updated.id) {
                store.save(updated, selectedAvatar)
            }
        }

        deleteButton.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle(R.string.contact_delete_title)
                .setMessage(getString(R.string.contact_delete_message, contact.displayName))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.contact_delete) { _, _ ->
                    changeContact(R.string.contact_delete_error) { store.delete(contact.id) }
                }
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putByteArray(STATE_AVATAR, selectedAvatar)
        super.onSaveInstanceState(outState)
    }

    private fun showAvatar() {
        val bytes = selectedAvatar
        val bitmap = if (bytes != null) {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
            store.avatarFile(contact)?.let { BitmapFactory.decodeFile(it.path) }
        }
        avatarView.showContactAvatar(bitmap)
    }

    private fun changeContact(errorMessage: Int, resultId: String? = null, change: () -> Unit) {
        lifecycleScope.launch {
            setSaving(true)
            try {
                withContext(Dispatchers.IO) { change() }
                val result = Intent().putExtra(EXTRA_CONTACT_ID, resultId)
                    .putExtra(EXTRA_CREATED, !isEditing)
                setResult(RESULT_OK, result)
                finish()
            } catch (_: IOException) {
                showMessage(errorMessage)
            } finally {
                setSaving(false)
            }
        }
    }

    private fun setSaving(saving: Boolean) {
        savingBackGuard.isEnabled = saving
        saveButton.isEnabled = !saving
        deleteButton.isEnabled = !saving
        cancelButton.isEnabled = !saving
        photoButton.isEnabled = !saving
    }

    private fun showMessage(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_CONTACT_ID = "contact_id"
        const val EXTRA_CREATED = "contact_created"
        private const val STATE_AVATAR = "selected_avatar"
    }
}
