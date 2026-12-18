package com.hussainkhan.droidify.builders;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Packages APK entries with 4-byte alignment on STORED entries (such as resources.arsc),
 * ensuring Android 11+ PackageInstaller compatibility.
 */
public class ZipAligner {

    public static void writeAlignedApk(File outputApk,
                                       Map<String, byte[]> entries,
                                       String... storedUncompressedNames) throws IOException {
        Map<String, Boolean> storedSet = new LinkedHashMap<>();
        for (String s : storedUncompressedNames) {
            storedSet.put(s, Boolean.TRUE);
        }

        CountingOutputStream cos = new CountingOutputStream(new FileOutputStream(outputApk));
        try (ZipOutputStream zos = new ZipOutputStream(cos)) {
            for (Map.Entry<String, byte[]> e : entries.entrySet()) {
                String name = e.getKey();
                byte[] data = e.getValue();
                boolean isStored = storedSet.containsKey(name);

                ZipEntry ze = new ZipEntry(name);
                if (isStored) {
                    ze.setMethod(ZipEntry.STORED);
                    ze.setSize(data.length);
                    ze.setCompressedSize(data.length);
                    CRC32 crc = new CRC32();
                    crc.update(data);
                    ze.setCrc(crc.getValue());

                    // Local file header = 30 + nameBytes.length + extraBytes.length
                    int nameLen = name.getBytes(StandardCharsets.UTF_8).length;
                    long dataStartWithoutExtra = cos.bytesWritten + 30 + nameLen;
                    int pad = (int) ((4 - (dataStartWithoutExtra % 4)) % 4);
                    if (pad > 0) {
                        ze.setExtra(new byte[pad]);
                    }
                } else {
                    ze.setMethod(ZipEntry.DEFLATED);
                }
                zos.putNextEntry(ze);
                zos.write(data);
                zos.closeEntry();
            }
        }
    }

    private static class CountingOutputStream extends OutputStream {
        private final OutputStream delegate;
        long bytesWritten = 0;

        CountingOutputStream(OutputStream delegate) {
            this.delegate = delegate;
        }

        @Override
        public void write(int b) throws IOException {
            delegate.write(b);
            bytesWritten++;
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            delegate.write(b, off, len);
            bytesWritten += len;
        }

        @Override
        public void flush() throws IOException {
            delegate.flush();
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
