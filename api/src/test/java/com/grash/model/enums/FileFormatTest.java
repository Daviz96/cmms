package com.grash.model.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class FileFormatTest {
    @Test
    void extensionOf_usesLastSegmentAndLowerCase() {
        assertEquals("pdf", FileFormat.extensionOf("company_2/uuid_Manual.PDF"));
        assertEquals("", FileFormat.extensionOf("company_2.d/uuid_noext"));
        assertEquals("", FileFormat.extensionOf("name."));
        assertEquals("", FileFormat.extensionOf(null));
    }

    @Test
    void fromExtension_mapsKnownGroups() {
        assertEquals(FileFormat.PDF, FileFormat.fromExtension("pdf"));
        assertEquals(FileFormat.IMAGE, FileFormat.fromExtension("JPEG"));
        assertEquals(FileFormat.CNC, FileFormat.fromExtension("mpr"));
        assertEquals(FileFormat.EXCEL, FileFormat.fromExtension("csv"));
        assertEquals(FileFormat.OTHER, FileFormat.fromExtension("exe"));
        assertEquals(FileFormat.OTHER, FileFormat.fromExtension(""));
    }
}
