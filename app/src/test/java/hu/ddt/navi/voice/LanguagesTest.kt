package hu.ddt.navi.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguagesTest {
    @Test fun bothSpellingsAreUnderstood() {
        assertEquals("en", Languages.normalize("eng"))
        assertEquals("en", Languages.normalize("en"))
        assertEquals("en", Languages.normalize("en-US"))
        assertEquals("zh", Languages.normalize("zho"))
        assertEquals("zh", Languages.normalize("chi"))
        assertEquals("ja", Languages.normalize("jpn"))
        assertEquals("ja", Languages.normalize("JA"))
    }

    @Test fun otherLanguagesAreNot() {
        assertNull(Languages.normalize("deu"))
        assertNull(Languages.normalize("th"))
        assertNull(Languages.normalize(null))
        assertNull(Languages.normalize(""))
    }

    @Test fun threeLetterCodesGoBack() {
        assertEquals("eng", Languages.iso3("en"))
        assertEquals("USA", Languages.country3("en"))
    }
}
