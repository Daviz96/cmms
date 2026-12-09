package com.grash.utils;

import com.grash.model.File;
import com.grash.model.enums.FileFormat;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;

/**
 * Builds the {@code Content-Disposition} values passed to the storage as response-header overrides of
 * a signed URL, so downloads keep the file name instead of the storage key
 * ({@code <UUID>_<sanitized name>}, where Polish letters are replaced by {@code _}).
 *
 * <p>Format (RFC 6266 / RFC 5987): {@code attachment; filename="<ASCII fallback>"; filename*=UTF-8''<pct-encoded>}.
 * The UTF-8 form keeps Polish characters; the ASCII fallback is for old clients. Both are sanitized:
 * no quotes, backslashes or control characters can reach the header.
 */
public final class ContentDispositionUtils {
    private static final int MAX_NAME_LENGTH = 200;

    private ContentDispositionUtils() {
    }

    public static String attachment(File file) {
        return build("attachment", downloadFileName(file));
    }

    public static String inline(File file) {
        return build("inline", downloadFileName(file));
    }

    static String build(String type, String fileName) {
        return type + "; filename=\"" + asciiFallback(fileName) + "\"; filename*=UTF-8''" + encodeRfc5987(fileName);
    }

    /**
     * The name used for the download: {@code File.name}; when a rename removed or changed the extension
     * (possible from the mobile app) the extension of the storage path is appended, so the downloaded
     * file still opens with the right program.
     */
    public static String downloadFileName(File file) {
        String storageExtension = FileFormat.extensionOf(file.getPath());
        String name = file.getName() == null ? "" : file.getName().replaceAll("[\\p{Cntrl}]", "").trim();
        name = name.replace('/', '_').replace('\\', '_');
        if (name.isEmpty()) name = storageName(file.getPath());
        if (!storageExtension.isEmpty() && !FileFormat.extensionOf(name).equals(storageExtension)) {
            name = name + "." + storageExtension;
        }
        if (name.length() > MAX_NAME_LENGTH) {
            String suffix = storageExtension.isEmpty() ? "" : "." + storageExtension;
            name = name.substring(0, MAX_NAME_LENGTH - suffix.length()) + suffix;
        }
        return name;
    }

    /** Storage key without folder and UUID prefix. */
    static String storageName(String path) {
        if (path == null) return "file";
        String last = path.substring(path.lastIndexOf('/') + 1);
        int underscore = last.indexOf('_');
        String name = underscore == 36 ? last.substring(37) : last;
        return name.isEmpty() ? "file" : name;
    }

    static String asciiFallback(String name) {
        String normalized = Normalizer.normalize(name.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String ascii = normalized.replaceAll("[^A-Za-z0-9._ ()-]", "_");
        return ascii.isBlank() ? "file" : ascii;
    }

    static String encodeRfc5987(String value) {
        StringBuilder sb = new StringBuilder();
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9')
                    || "!#$&+-.^_`|~".indexOf(c) >= 0) {
                sb.append((char) c);
            } else {
                sb.append('%').append(String.format("%02X", c));
            }
        }
        return sb.toString();
    }
}
