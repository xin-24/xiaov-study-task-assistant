package com.example.xiaovtask.util;

import android.content.Context;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

/** Reads content Uris for binary HTTP request bodies on a caller-owned background thread. */
public class ContentUriBodyWriter {
    private final Context appContext;

    public ContentUriBodyWriter(Context context) {
        appContext = context.getApplicationContext();
    }

    public String resolveContentType(Uri contentUri, String expectedPrefix, String fallbackType) {
        String contentType = appContext.getContentResolver().getType(contentUri);
        if (contentType != null && contentType.startsWith(expectedPrefix)) {
            return contentType;
        }
        String extension = MimeTypeMap.getFileExtensionFromUrl(contentUri.toString());
        if (extension != null && !extension.isEmpty()) {
            String guessedType = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extension.toLowerCase(Locale.ROOT));
            if (guessedType != null && guessedType.startsWith(expectedPrefix)) {
                return guessedType;
            }
        }
        return fallbackType;
    }

    public void writeTo(Uri contentUri, OutputStream outputStream) throws IOException {
        try (InputStream inputStream = appContext.getContentResolver().openInputStream(contentUri)) {
            if (inputStream == null) {
                throw new IOException("Unable to read selected content");
            }
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
        }
    }
}
