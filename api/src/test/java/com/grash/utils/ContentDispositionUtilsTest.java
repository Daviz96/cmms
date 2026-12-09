package com.grash.utils;

import com.grash.model.File;
import com.grash.model.enums.FileType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Document center D10: downloads keep the file name (Polish letters included), never the storage key. */
class ContentDispositionUtilsTest {
    private static final String KEY = "company_2/123e4567-e89b-12d3-a456-426614174000_";

    private File file(String name, String storedName) {
        return new File(name, KEY + storedName, FileType.OTHER, null, false);
    }

    @Test
    void attachment_containsUtf8NameAndAsciiFallback() {
        String value = ContentDispositionUtils.attachment(file("Instrukcja obsługi żurawia.pdf", "Instrukcja_obs_ugi__urawia.pdf"));
        assertEquals("attachment; filename=\"Instrukcja obslugi zurawia.pdf\"; "
                + "filename*=UTF-8''Instrukcja%20obs%C5%82ugi%20%C5%BCurawia.pdf", value);
    }

    @Test
    void renameWithoutExtension_getsTheStorageExtensionBack() {
        assertEquals("DTR pressa.pdf", ContentDispositionUtils.downloadFileName(file("DTR pressa", "dtr.pdf")));
        assertEquals("foto.JPG", ContentDispositionUtils.downloadFileName(file("foto.JPG", "foto.jpg")));
        assertEquals("foto.png.jpg", ContentDispositionUtils.downloadFileName(file("foto.png", "foto.jpg")));
        assertEquals("raport.xlsx", ContentDispositionUtils.downloadFileName(file("raport.xlsx", "raport.xlsx")));
    }

    @Test
    void blankName_fallsBackToStorageNameWithoutUuid() {
        assertEquals("schemat.pdf", ContentDispositionUtils.downloadFileName(file("  ", "schemat.pdf")));
    }

    @Test
    void headerInjectionCharactersAreNeutralised() {
        String value = ContentDispositionUtils.attachment(file("a\"b\r\nX-Evil: 1;\\c.pdf", "abc.pdf"));
        assertFalse(value.contains("\r") || value.contains("\n"), value);
        String fallback = value.substring(value.indexOf('"') + 1, value.indexOf("\";"));
        assertFalse(fallback.contains("\"") || fallback.contains("\\"), fallback);
        assertTrue(value.contains("filename*=UTF-8''a%22bX-Evil%3A%201%3B_c.pdf"), value);
    }

    @Test
    void inline_isUsedForImages() {
        assertTrue(ContentDispositionUtils.inline(file("zdjęcie.jpg", "zdj_cie.jpg")).startsWith("inline; "));
    }
}
