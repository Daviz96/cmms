package com.grash.model.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Format groups used by the document center. The format is always derived from the extension of the
 * storage path ({@code File.path}), which is immutable: {@code File.name} can be renamed from the
 * mobile app (and lose its extension), and {@code File.type} is not reliable (images uploaded as
 * {@code OTHER} exist in production).
 */
public enum FileFormat {
    PDF(Set.of("pdf")),
    WORD(Set.of("doc", "docx", "odt", "rtf")),
    EXCEL(Set.of("xls", "xlsx", "xlsm", "ods", "csv")),
    IMAGE(Set.of("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "tif", "tiff", "svg")),
    CAD(Set.of("dwg", "dxf", "step", "stp", "iges", "igs", "stl")),
    CNC(Set.of("mpr", "mprx", "nc", "cnc", "iso", "tap", "pgm", "xcs", "bpp")),
    ARCHIVE(Set.of("zip", "rar", "7z", "tar", "gz")),
    TEXT(Set.of("txt", "log", "xml", "json", "ini", "cfg", "conf")),
    OTHER(Set.of());

    private final Set<String> extensions;

    FileFormat(Set<String> extensions) {
        this.extensions = extensions;
    }

    public Set<String> getExtensions() {
        return extensions;
    }

    /** Lower-case extension of a path or file name without the dot, or "" when there is none. */
    public static String extensionOf(String pathOrName) {
        if (pathOrName == null) return "";
        String last = pathOrName.substring(pathOrName.lastIndexOf('/') + 1);
        int dot = last.lastIndexOf('.');
        if (dot < 0 || dot == last.length() - 1) return "";
        return last.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static FileFormat fromExtension(String extension) {
        if (extension == null || extension.isEmpty()) return OTHER;
        String ext = extension.toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(format -> format.extensions.contains(ext))
                .findFirst()
                .orElse(OTHER);
    }

    /** Every extension that belongs to a known (non-OTHER) group. */
    public static List<String> allKnownExtensions() {
        return Arrays.stream(values()).flatMap(format -> format.extensions.stream()).sorted().toList();
    }
}
