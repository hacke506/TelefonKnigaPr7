package com.example.telefonkniga

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.google.android.material.appbar.MaterialToolbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ContactProfile : AppCompatActivity() {
    private val store by lazy { ContactStore(this) }
    private var displayedContact: Contact? = null
    private var avatarJob: Job? = null
    private lateinit var avatar: ImageView

    private val contactEditor =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) refreshProfile()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contact_profile)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.contactProfileRoot)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val toolbar = findViewById<MaterialToolbar>(R.id.contactProfileToolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        avatar = findViewById<ImageView>(R.id.contactProfileAvatar).apply {
            clipToOutline = true
        }
        avatar.showContactAvatar(null)
        findViewById<Button>(R.id.contactEdit).setOnClickListener {
            val id = displayedContact?.id ?: return@setOnClickListener
            val editor = Intent(this, AddContact::class.java).putExtra(AddContact.EXTRA_CONTACT_ID, id)
            contactEditor.launch(editor)
        }
        findViewById<Button>(R.id.contactCall).setOnClickListener {
            val phone = displayedContact?.phone?.takeIf(String::isNotBlank)
                ?: return@setOnClickListener
            openDialer(phone)
        }
    }

    override fun onStart() {
        super.onStart()
        refreshProfile()
    }

    private fun refreshProfile() {
        val id = intent.getStringExtra(AddContact.EXTRA_CONTACT_ID)
        val contact = store.read().firstOrNull { it.id == id }
        if (contact == null) {
            finish()
            return
        }

        val previous = displayedContact
        if (previous == contact) return
        displayedContact = contact

        findViewById<TextView>(R.id.contactProfileName).text = contact.displayName
        findViewById<TextView>(R.id.contactProfileCompany).apply {
            text = contact.company
            isVisible = contact.company.isNotBlank()
        }
        val hasPhone = contact.phone.isNotBlank()
        findViewById<TextView>(R.id.contactProfilePhone).text =
            if (hasPhone) contact.phone else getString(R.string.contact_no_phone)
        findViewById<Button>(R.id.contactCall).isEnabled = hasPhone

        if (previous?.avatar != contact.avatar) {
            avatarJob?.cancel()
            avatar.showContactAvatar(null)
            avatarJob = store.avatarFile(contact)?.let { file ->
                lifecycleScope.launch {
                    val bitmap = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file.path) }
                    avatar.showContactAvatar(bitmap)
                }
            }
        }
    }

    private fun openDialer(phone: String) {
        val dial = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
        try {
            startActivity(dial)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.dialer_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}
