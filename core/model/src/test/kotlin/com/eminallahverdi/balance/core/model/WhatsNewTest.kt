package com.eminallahverdi.balance.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WhatsNewTest {
    private val file = """
        # Comments like this one are left out.
        ## 1.11.0
        new | Cibim tells you when a new version is out | Yeni versiya çıxanda Cibim xəbər verir
        better | Clearer bank tours | Bank turları daha aydındır

        ## 1.10.1
        fixed | A typed sub-category is kept on Save | Yazılan alt kateqoriya yadda saxlanılır
        oops | an unknown kind | naməlum
        new | only English
    """.trimIndent()

    @Test fun `sections come newest first with their lines`() {
        val sections = parseWhatsNew(file)
        assertThat(sections.map { it.version }).containsExactly("1.11.0", "1.10.1").inOrder()
        assertThat(sections[0].items.map { it.kind }).containsExactly(ChangeKind.NEW, ChangeKind.BETTER).inOrder()
        assertThat(sections[0].items[0].text(azerbaijani = true)).isEqualTo("Yeni versiya çıxanda Cibim xəbər verir")
        assertThat(sections[0].items[0].text(azerbaijani = false)).isEqualTo("Cibim tells you when a new version is out")
    }

    @Test fun `a line with an unknown kind or a missing language is left out`() {
        assertThat(parseWhatsNew(file)[1].items.map { it.kind }).containsExactly(ChangeKind.FIXED)
    }

    @Test fun `release notes give back the hidden lines`() {
        val body = """
            ### What's new
            - Cibim tells you when a new version is out

            $WHATS_NEW_START
            new | Cibim tells you when a new version is out | Yeni versiya çıxanda Cibim xəbər verir
            fixed | A fix | Düzəliş
            $WHATS_NEW_END
        """.trimIndent()
        assertThat(whatsNewInReleaseNotes(body).map { it.english }).containsExactly("Cibim tells you when a new version is out", "A fix").inOrder()
        assertThat(whatsNewInReleaseNotes("**Full Changelog**: …")).isEmpty()
    }

    @Test fun `versions compare as numbers`() {
        assertThat(isNewerRelease("v1.10.2", "1.10.1")).isTrue()
        assertThat(isNewerRelease("v1.10.0", "1.9.0")).isTrue()
        assertThat(isNewerRelease("v1.10.1", "1.10.1")).isFalse()
        assertThat(isNewerRelease("v1.9.9", "1.10.0")).isFalse()
        assertThat(isNewerRelease("v2.0", "1.10.1")).isTrue()
        assertThat(isNewerRelease("dev-95", "1.10.1")).isFalse()
    }

    @Test fun `a dev release's number is its build`() {
        assertThat(devBuildNumber("dev-95")).isEqualTo(95L)
        assertThat(devBuildNumber("v1.10.1")).isNull()
    }
}
