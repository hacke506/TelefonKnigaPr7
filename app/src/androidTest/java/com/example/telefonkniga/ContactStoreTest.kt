package com.example.telefonkniga

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContactStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val testName = "contacts_test_${UUID.randomUUID()}"
    private val directory = File(app.cacheDir, testName).apply { mkdir() }
    private val preferences = app.getSharedPreferences(testName, Context.MODE_PRIVATE)
    private val context = object : ContextWrapper(app) {
        override fun getFilesDir(): File = directory
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences = preferences
    }

    @After
    fun cleanUp() {
        app.deleteSharedPreferences(testName)
        directory.deleteRecursively()
    }

    @Test
    fun loadsBothEarlierContactFormatsAndUpdatesOnlyTheSelectedContact() {
        preferences.edit().putString(
            "contacts",
            """["Мария",{"text":"Анна\nКомпания: Пример","phone":"+7 (999) 555-01-23"}]"""
        ).commit()
        val store = ContactStore(context)
        val (maria, anna) = store.read()
        assertEquals("Мария", maria.displayName)
        assertEquals("Пример", anna.company)
        assertTrue(anna.matchesName("АН"))
        assertFalse(anna.matchesName("Пример"))
        assertFalse(anna.matchesName("9995550123"))

        store.save(anna.copy(name = "Анна Сергеевна"), null)
        store.delete(maria.id)

        val updated = ContactStore(context).read().single()
        assertEquals(anna.id, updated.id)
        assertEquals(anna.phone, updated.phone)
        assertEquals("Анна Сергеевна", updated.displayName)
    }

    @Test
    fun searchesFullNameByPartialWordsInAnyOrder() {
        val contact = Contact(name = "Анна", surname = "Иванова", middleName = "Петровна")

        assertTrue(contact.matchesName("  АНН   иван "))
        assertTrue(contact.matchesName("петров"))
        assertTrue(contact.matchesName("   "))
        assertFalse(contact.matchesName("анна сидорова"))
    }

    @Test
    fun resizesSelectedImageAndKeepsAvatarAcrossEditsAndReloads() {
        val source = File(directory, "source.png")
        val original = Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888)
        original.eraseColor(Color.BLUE)
        source.outputStream().use { original.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val bytes = readAvatar(app.contentResolver, Uri.fromFile(source))
        val store = ContactStore(context)
        val contact = Contact(name = "Проверка")
        store.save(contact, bytes)
        assertTrue(source.delete())

        val reopenedStore = ContactStore(context)
        val saved = reopenedStore.read().single()
        val avatar = checkNotNull(reopenedStore.avatarFile(saved))
        val bitmap = BitmapFactory.decodeFile(avatar.path)
        assertEquals(320, bitmap.width)
        assertEquals(160, bitmap.height)
        assertArrayEquals(bytes, avatar.readBytes())

        reopenedStore.save(saved.copy(phone = "5550123"), null)
        val edited = ContactStore(context).read().single()
        assertEquals(saved.avatar, edited.avatar)

        reopenedStore.save(edited, bytes)
        val replaced = reopenedStore.read().single()
        assertFalse(avatar.exists())
        val replacement = checkNotNull(reopenedStore.avatarFile(replaced))
        assertTrue(replacement.isFile)

        reopenedStore.delete(replaced.id)
        assertFalse(replacement.exists())
        assertTrue(reopenedStore.read().isEmpty())
    }
}
