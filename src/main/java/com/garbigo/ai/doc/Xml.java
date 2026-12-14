package com.garbigo.ai.doc;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Small helpers for writing XML text and zip packages by hand. */
final class Xml {

    private Xml() {
    }

    /** Escapes text for XML and drops characters XML cannot hold. */
    static String esc(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                default -> {
                    boolean ok = c == '\t' || c == '\n' || c == '\r' || (c >= 0x20 && c <= 0xD7FF)
                            || (c >= 0xE000 && c <= 0xFFFD) || Character.isSurrogate(c);
                    if (ok) {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    /** A zip package. Entries are added in order. */
    static final class Zip implements AutoCloseable {

        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final ZipOutputStream zip = new ZipOutputStream(bytes, StandardCharsets.UTF_8);

        void add(String name, String text) {
            add(name, text.getBytes(StandardCharsets.UTF_8));
        }

        void add(String name, byte[] data) {
            try {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(data);
                zip.closeEntry();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        byte[] finish() {
            try {
                zip.close();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            return bytes.toByteArray();
        }

        @Override
        public void close() {
            // finish() closes the stream
        }
    }
}
