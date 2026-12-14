package com.example.telefonkniga

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.TextInputLayout

class ContactList : AppCompatActivity() {
    private val store by lazy { ContactStore(this) }
    private lateinit var search: EditText
    private lateinit var contactList: RecyclerView
    private lateinit var emptyMessage: TextView
    private lateinit var adapter: ContactAdapter
    private var contacts = emptyList<Contact>()

    private val contactEditor =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != RESULT_OK) return@registerForActivityResult
            val data = result.data
            if (data?.getBooleanExtra(AddContact.EXTRA_CREATED, false) == true) {
                search.text.clear()
            }

            reloadContacts(data?.getStringExtra(AddContact.EXTRA_CONTACT_ID))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_contact_list)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        search = findViewById(R.id.contactSearch)
        contactList = findViewById(R.id.contactScroll)
        emptyMessage = findViewById(R.id.contactEmpty)
        adapter = ContactAdapter(store, lifecycleScope, ::openContact).apply {
            stateRestorationPolicy = RecyclerView.Adapter.StateRestorationPolicy.PREVENT_WHEN_EMPTY
        }
        contactList.layoutManager = LinearLayoutManager(this)
        contactList.adapter = adapter

        val searchContainer = findViewById<TextInputLayout>(R.id.contactSearchContainer)
        searchContainer.setEndIconCheckable(false)
        searchContainer.setEndIconOnClickListener { search.text.clear() }
        searchContainer.isEndIconVisible = search.text.isNotEmpty()
        search.doAfterTextChanged {
            searchContainer.isEndIconVisible = !it.isNullOrEmpty()
            showContacts()
        }
        findViewById<Button>(R.id.AddContact).setOnClickListener {
            contactEditor.launch(Intent(this, AddContact::class.java))
        }
        findViewById<Button>(R.id.Contact).setOnClickListener { contactList.smoothScrollToPosition(0) }
        findViewById<Button>(R.id.Numbers).setOnClickListener {
            startActivity(Intent(this, Number::class.java))
        }
    }

    override fun onStart() {
        super.onStart()
        reloadContacts()
    }

    private fun openContact(contact: Contact) {
        WindowCompat.getInsetsController(window, search).hide(WindowInsetsCompat.Type.ime())
        search.clearFocus()
        val profile = Intent(this, ContactProfile::class.java)
            .putExtra(AddContact.EXTRA_CONTACT_ID, contact.id)
        startActivity(profile)
    }

    private fun reloadContacts(revealId: String? = null) {
        contacts = store.read()
        showContacts(revealId)
    }

    private fun showContacts(revealId: String? = null) {
        val query = search.text.toString()
        val visibleContacts = if (query.isBlank()) contacts else contacts.filter { it.matchesName(query) }
        emptyMessage.isVisible = visibleContacts.isEmpty()
        emptyMessage.setText(if (query.isBlank()) R.string.contacts_empty else R.string.contacts_no_results)
        adapter.submitList(visibleContacts) {
            if (revealId != null) {
                val position = visibleContacts.indexOfFirst { it.id == revealId }
                if (position >= 0) contactList.scrollToPosition(position)
            }
        }
    }

}
