package com.astroveda.app.feedback

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.profile.ProfileText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {

    private val diagnostics = Feedback.Diagnostics(
        versionName = "1.1.0",
        versionCode = 5,
        manufacturer = "Google",
        model = "Pixel 8",
        androidRelease = "15",
        sdkInt = 35,
        languageCode = "ta",
        premium = true,
    )

    @Test
    fun subjectCarriesTheVersionInTheAppLanguage() {
        assertEquals("JeeveAstro feedback (v1.1.0)", Feedback.subject(ProfileText.en.feedbackSubject, "1.1.0"))
        assertEquals(
            "JeeveAstro सुझाव (v1.1.0)",
            Feedback.subject(ProfileText.forLanguage(Language.HINDI).feedbackSubject, "1.1.0"),
        )
    }

    @Test
    fun bodyLeavesRoomToWriteThenListsExactlyTheDiagnostics() {
        val footer = ProfileText.en.feedbackFooter
        val body = Feedback.body(footer, diagnostics)
        assertTrue("starts with blank lines for the message", body.startsWith("\n\n\n"))
        val lines = body.trimStart('\n').lines()
        assertEquals(
            listOf(
                "—",
                footer,
                "App: 1.1.0 (5)",
                "Device: Google Pixel 8",
                "Android: 15 (API 35)",
                "Language: ta",
                "Premium: yes",
            ),
            lines,
        )
        assertTrue(Feedback.body(footer, diagnostics.copy(premium = false)).endsWith("Premium: no"))
    }
}
