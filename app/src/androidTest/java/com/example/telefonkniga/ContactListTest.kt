package com.example.telefonkniga

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.PatternMatcher
import android.os.SystemClock
import android.view.View
import android.widget.ImageView
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.Espresso.pressBack
import androidx.test.espresso.NoMatchingViewException
import androidx.test.espresso.ViewInteraction
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.action.ViewActions.scrollTo
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withContentDescription
import androidx.test.espresso.matcher.ViewMatchers.isEnabled
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withParent
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.hamcrest.CoreMatchers.allOf
import org.hamcrest.CoreMatchers.not
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContactListTest {
    @Test
    fun addsPhotoThenFindsEditsAndDeletesContact() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val store = ContactStore(context)
        val marker = UUID.randomUUID().toString().take(8)
        val phone = "5550123"
        val name = "Проверка $marker"
        val editedName = "Изменён $marker"
        val image = File.createTempFile("contact_test", ".png", context.cacheDir)
        val source = Bitmap.createBitmap(480, 480, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.BLUE)
        image.outputStream().use { source.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val filter = IntentFilter(Intent.ACTION_GET_CONTENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            addDataType("image/*")
        }
        val picker = instrumentation.addMonitor(
            filter,
            Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(image))),
            true,
        )

        val dialFilter = IntentFilter(Intent.ACTION_DIAL).apply {
            addDataScheme("tel")
            addDataSchemeSpecificPart(phone, PatternMatcher.PATTERN_LITERAL)
        }
        val dialer = instrumentation.addMonitor(
            dialFilter, Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null), true
        )

        try {
            ActivityScenario.launch(ContactList::class.java).use {
                onView(withId(R.id.AddContact)).perform(click())
                onView(withId(R.id.editTextName)).perform(scrollTo(), replaceText(name))
                onView(withId(R.id.editTextPhone)).perform(scrollTo(), replaceText(phone))
                onView(withId(R.id.button6)).perform(scrollTo(), click())
                awaitAvatar(onView(withId(R.id.imageView)))
                onView(withId(R.id.buttonAdd)).perform(scrollTo(), click())

                onView(withId(R.id.contactSearch)).perform(replaceText("нет $marker"))
                awaitDisplay(onView(withId(R.id.contactEmpty)))
                onView(withContentDescription(R.string.contact_search_clear)).perform(click())
                onView(withId(R.id.contactSearch)).check(matches(withText("")))
                onView(withId(R.id.contactSearch)).perform(replaceText(marker))

                val avatar = onView(allOf(withId(R.id.contactAvatar), withParent(hasDescendant(withText(name)))))
                awaitAvatar(avatar)
                onView(withText(name)).perform(click())
                awaitAvatar(onView(withId(R.id.contactProfileAvatar)))
                onView(withId(R.id.contactCall)).perform(click())
                assertEquals(1, dialer.hits)

                pressBack()
                onView(withId(R.id.contactSearch)).check(matches(withText(marker)))
                onView(withText(name)).perform(click())
                onView(withId(R.id.contactEdit)).perform(click())
                awaitAvatar(onView(withId(R.id.imageView)))

                onView(withId(R.id.editTextName)).perform(scrollTo(), replaceText(editedName))
                onView(withId(R.id.editTextPhone)).perform(scrollTo(), replaceText(""))
                onView(withId(R.id.buttonAdd)).perform(scrollTo(), click())
                onView(withId(R.id.contactProfileName)).check(matches(withText(editedName)))
                onView(withId(R.id.contactCall)).check(matches(allOf(isDisplayed(), not(isEnabled()))))
                onView(withId(R.id.contactProfilePhone)).check(matches(withText(R.string.contact_no_phone)))
                onView(withId(R.id.contactEdit)).perform(click())
                onView(withId(R.id.deleteContact)).perform(scrollTo(), click())
                onView(withId(android.R.id.button1)).perform(click())
                awaitDisplay(onView(withId(R.id.contactEmpty)))
                assertTrue(store.read().none { marker in it.displayName })
                assertEquals(1, picker.hits)
            }
        } finally {
            instrumentation.removeMonitor(picker)
            instrumentation.removeMonitor(dialer)
            store.read().filter { marker in it.displayName }.forEach { store.delete(it.id) }
            image.delete()
        }
    }

    private fun awaitDisplay(view: ViewInteraction) = awaitView {
        view.check(matches(isDisplayed()))
    }

    private fun awaitAvatar(view: ViewInteraction) = awaitView {
        view.check { candidate: View?, notFound ->
            if (notFound != null) throw notFound
            val image = candidate as ImageView
            val bitmap = (image.drawable as? BitmapDrawable)?.bitmap
            assertEquals(320, bitmap?.width)
        }
    }

    private fun awaitView(assertion: () -> Unit) {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (true) {
            try {
                assertion()
                return
            } catch (error: AssertionError) {
                if (SystemClock.uptimeMillis() >= deadline) throw error
            } catch (error: NoMatchingViewException) {
                if (SystemClock.uptimeMillis() >= deadline) throw error
            }
            SystemClock.sleep(100)
        }
    }
}
