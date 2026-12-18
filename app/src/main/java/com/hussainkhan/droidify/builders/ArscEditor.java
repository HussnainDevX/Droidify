package com.hussainkhan.droidify.builders;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Patches compiled resources.arsc string pool (app_name) and package name
 * while preserving exact ResTable chunk headers and 4-byte alignments.
 */
public class ArscEditor {

    private static final int RES_TABLE_TYPE = 0x0002;
    private static final int RES_STRING_POOL_TYPE = 0x0001;
    private static final int RES_TABLE_PACKAGE_TYPE = 0x0200;

    public static byte[] patchResourcesArsc(byte[] rawArsc, String newAppName, String newPackageName) throws Exception {
        ByteBuffer buf = ByteBuffer.wrap(rawArsc).order(ByteOrder.LITTLE_ENDIAN);
        int type = buf.getShort(0) & 0xFFFF;
        int hdrSize = buf.getShort(2) & 0xFFFF;
        int oldTotalSize = buf.getInt(4);
        int pkgCount = buf.getInt(8);
        if (type != RES_TABLE_TYPE) {
            throw new IllegalArgumentException("Invalid resources.arsc header");
        }

        int spOffset = hdrSize;
        int spType = buf.getShort(spOffset) & 0xFFFF;
        int oldSpSize = buf.getInt(spOffset + 4);
        if (spType != RES_STRING_POOL_TYPE) {
            throw new IllegalStateException("Expected global StringPool in resources.arsc");
        }

        List<String> strings = AxmlEditor.parseStringPool(rawArsc, spOffset);
        for (int i = 0; i < strings.size(); i++) {
            if ("DroidifyApp".equals(strings.get(i))) {
                strings.set(i, newAppName);
            }
        }
        byte[] newSpBytes = encodeStringPoolUtf8(strings);

        int restOffset = spOffset + oldSpSize;
        int restLen = oldTotalSize - restOffset;
        byte[] restBytes = new byte[restLen];
        System.arraycopy(rawArsc, restOffset, restBytes, 0, restLen);

        // Update package name inside RES_TABLE_PACKAGE_TYPE (offset +12 .. +268, 128 UTF-16 chars)
        if (restLen >= 288) {
            ByteBuffer pkgBuf = ByteBuffer.wrap(restBytes).order(ByteOrder.LITTLE_ENDIAN);
            int pkgType = pkgBuf.getShort(0) & 0xFFFF;
            if (pkgType == RES_TABLE_PACKAGE_TYPE && newPackageName != null && !newPackageName.isEmpty()) {
                byte[] nameArea = new byte[256];
                byte[] encoded = newPackageName.getBytes(StandardCharsets.UTF_16LE);
                int copyLen = Math.min(encoded.length, 254);
                System.arraycopy(encoded, 0, nameArea, 0, copyLen);
                System.arraycopy(nameArea, 0, restBytes, 12, 256);
            }
        }

        int newTotalSize = hdrSize + newSpBytes.length + restBytes.length;
        ByteBuffer out = ByteBuffer.allocate(newTotalSize).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) RES_TABLE_TYPE);
        out.putShort((short) hdrSize);
        out.putInt(newTotalSize);
        out.putInt(pkgCount);
        out.put(newSpBytes);
        out.put(restBytes);
        return out.array();
    }

    private static byte[] encodeStringPoolUtf8(List<String> strings) throws Exception {
        ByteArrayOutputStream strBytes = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = strBytes.size();
            String s = strings.get(i) == null ? "" : strings.get(i);
            byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
            writeUtf8Len(strBytes, s.length());
            writeUtf8Len(strBytes, utf8.length);
            strBytes.write(utf8);
            strBytes.write(0);
        }
        while (strBytes.size() % 4 != 0) {
            strBytes.write(0);
        }

        int headerSize = 28;
        int stringsStart = headerSize + strings.size() * 4;
        int totalSize = stringsStart + strBytes.size();
        ByteBuffer bb = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) RES_STRING_POOL_TYPE);
        bb.putShort((short) headerSize);
        bb.putInt(totalSize);
        bb.putInt(strings.size());
        bb.putInt(0);
        bb.putInt(0x00000100); // UTF-8 flag
        bb.putInt(stringsStart);
        bb.putInt(0);
        for (int off : offsets) {
            bb.putInt(off);
        }
        bb.put(strBytes.toByteArray());
        return bb.array();
    }

    private static void writeUtf8Len(ByteArrayOutputStream out, int len) {
        if (len > 0x7F) {
            out.write(((len >> 8) & 0x7F) | 0x80);
            out.write(len & 0xFF);
        } else {
            out.write(len & 0x7F);
        }
    }
}
