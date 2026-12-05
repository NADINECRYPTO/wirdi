package com.purenica.wirdi

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class UiSmokeTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun onboardingAndArabicRtlSettings() {
        rule.waitUntil(15000) {rule.onAllNodesWithText("Français").fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithText("Français").performClick()
        rule.onNodeWithText("Commencer et choisir mes applications").performScrollTo().performClick()
        rule.onNodeWithText("Accueil").performClick()
        rule.onNodeWithText("Votre rendez-vous du jour").assertIsDisplayed()
        rule.onNodeWithText("Coran").performClick()
        rule.waitUntil(15000) {rule.onAllNodesWithText("1  سورة الفاتحة").fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithText("1  سورة الفاتحة").performClick()
        rule.onNodeWithText("Réglages").performClick()
        rule.onNodeWithText("Langue").performClick()
        rule.onNodeWithText("العربية").performClick()
        rule.onAllNodesWithText("الإعدادات").onFirst().assertIsDisplayed()
    }
}
