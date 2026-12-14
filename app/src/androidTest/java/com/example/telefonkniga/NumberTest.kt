package com.example.telefonkniga

import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.action.ViewActions.replaceText
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NumberTest {
    @Test
    fun contactsButtonReturnsToExistingList() {
        ActivityScenario.launch(ContactList::class.java).use {
            val search = onView(withId(R.id.contactSearch))
            search.perform(replaceText("Проверка"))
            onView(withId(R.id.Numbers)).perform(click())
            onView(withId(R.id.button19)).perform(click())
            search.check(matches(withText("Проверка")))
        }
    }

    @Test
    fun deleteRemovesOneDigitAtATime() {
        ActivityScenario.launch(Number::class.java).use {
            onView(withId(R.id.button7)).perform(click())
            onView(withId(R.id.button8)).perform(click())
            onView(withId(R.id.button9)).perform(click())

            val number = onView(withId(R.id.editTextNameNumber))
            val delete = onView(withId(R.id.deleteDialedDigit))
            number.check(matches(withText("123")))
            delete.perform(click())
            number.check(matches(withText("12")))
            delete.perform(click())
            number.check(matches(withText("1")))
            delete.perform(click(), click())
            number.check(matches(withText("")))
        }
    }
}
