package com.hussainkhan.droidify.builders;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parses and edits Android Binary XML (AXML) compiled by aapt2.
 * Supports modifying package, versionCode, versionName, minSdkVersion,
 * targetSdkVersion, hardwareAccelerated, and injecting <uses-permission> tags.
 */
public class AxmlEditor {

    private static final int RES_XML_TYPE = 0x0003;
    private static final int RES_STRING_POOL_TYPE = 0x0001;
    private static final int RES_XML_RESOURCE_MAP_TYPE = 0x0180;
    private static final int RES_XML_START_NAMESPACE_TYPE = 0x0100;
    private static final int RES_XML_END_NAMESPACE_TYPE = 0x0101;
    private static final int RES_XML_START_ELEMENT_TYPE = 0x0102;
    private static final int RES_XML_END_ELEMENT_TYPE = 0x0103;
    private static final int RES_XML_CDATA_TYPE = 0x0104;

    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";
    private static final int ATTR_NAME_RES_ID = 0x01010003;

    private static class RawChunk {
        int type;
        int headerSize;
        byte[] data; // full chunk bytes
    }

    public static byte[] patchManifest(byte[] rawAxml,
                                       String packageName,
                                       int versionCode,
                                       String versionName,
                                       int minSdk,
                                       int targetSdk,
                                       boolean hardwareAccelerated,
                                       List<String> permissions) throws Exception {
        ByteBuffer buf = ByteBuffer.wrap(rawAxml).order(ByteOrder.LITTLE_ENDIAN);
        int fileType = buf.getShort() & 0xFFFF;
        int fileHeaderSize = buf.getShort() & 0xFFFF;
        int fileSize = buf.getInt();
        if (fileType != RES_XML_TYPE) {
            throw new IllegalArgumentException("Not a valid Binary AXML file: 0x" + Integer.toHexString(fileType));
        }

        // 1. Parse StringPool
        int spStart = fileHeaderSize;
        int spType = buf.getShort(spStart) & 0xFFFF;
        int spSize = buf.getInt(spStart + 4);
        if (spType != RES_STRING_POOL_TYPE) {
            throw new IllegalStateException("Expected StringPool chunk first");
        }
        List<String> strings = parseStringPool(rawAxml, spStart);

        // 2. Parse ResourceMap
        int rmStart = spStart + spSize;
        int rmType = buf.getShort(rmStart) & 0xFFFF;
        int rmSize = buf.getInt(rmStart + 4);
        List<Integer> resMap = new ArrayList<>();
        int pos = rmStart;
        if (rmType == RES_XML_RESOURCE_MAP_TYPE) {
            int count = (rmSize - 8) / 4;
            for (int i = 0; i < count; i++) {
                resMap.add(buf.getInt(rmStart + 8 + i * 4));
            }
            pos = rmStart + rmSize;
        }

        // 3. Parse remaining XML event chunks
        List<RawChunk> chunks = new ArrayList<>();
        while (pos < fileSize && pos + 8 <= rawAxml.length) {
            int type = buf.getShort(pos) & 0xFFFF;
            int hdr = buf.getShort(pos + 2) & 0xFFFF;
            int sz = buf.getInt(pos + 4);
            if (sz <= 0 || pos + sz > rawAxml.length) break;
            RawChunk ch = new RawChunk();
            ch.type = type;
            ch.headerSize = hdr;
            ch.data = new byte[sz];
            System.arraycopy(rawAxml, pos, ch.data, 0, sz);
            chunks.add(ch);
            pos += sz;
        }

        // Helper map for adding strings after the resource-map prefix
        int androidNsIdx = strings.indexOf(ANDROID_NS);
        int nameAttrIdx = -1;
        for (int i = 0; i < resMap.size(); i++) {
            if (resMap.get(i) == ATTR_NAME_RES_ID) {
                nameAttrIdx = i;
                break;
            }
        }

        // Modify existing chunks & insert uses-permission before <application>
        List<RawChunk> updatedChunks = new ArrayList<>();
        boolean insertedPermissions = false;

        for (RawChunk ch : chunks) {
            if (ch.type == RES_XML_START_ELEMENT_TYPE) {
                ByteBuffer cb = ByteBuffer.wrap(ch.data).order(ByteOrder.LITTLE_ENDIAN);
                int elemNsIdx = cb.getInt(16);
                int elemNameIdx = cb.getInt(20);
                String elemName = getString(strings, elemNameIdx);
                int attrStart = cb.getShort(24) & 0xFFFF; // offset from header start (16) -> 16 + attrStart
                int attrSize = cb.getShort(26) & 0xFFFF;
                int attrCount = cb.getShort(28) & 0xFFFF;

                if ("application".equals(elemName) && !insertedPermissions) {
                    insertedPermissions = true;
                    if (permissions != null) {
                        int usesPermIdx = ensureString(strings, "uses-permission");
                        for (String perm : permissions) {
                            if (perm == null || perm.trim().isEmpty()) continue;
                            int permValIdx = ensureString(strings, perm.trim());
                            updatedChunks.add(buildStartElementUsesPermission(
                                    androidNsIdx, nameAttrIdx, usesPermIdx, permValIdx));
                            updatedChunks.add(buildEndElement(usesPermIdx));
                        }
                    }
                }

                int attrsOffset = 16 + attrStart;
                for (int i = 0; i < attrCount; i++) {
                    int aOff = attrsOffset + i * attrSize;
                    int aNameIdx = cb.getInt(aOff + 4);
                    String aName = getString(strings, aNameIdx);
                    int valType = (cb.get(aOff + 15) & 0xFF);

                    if ("manifest".equals(elemName)) {
                        if ("package".equals(aName)) {
                            int idx = ensureString(strings, packageName);
                            cb.putInt(aOff + 8, idx);
                            cb.putInt(aOff + 16, idx);
                        } else if ("versionCode".equals(aName)) {
                            cb.putInt(aOff + 8, -1);
                            cb.put(aOff + 15, (byte) TYPE_INT_DEC);
                            cb.putInt(aOff + 16, versionCode);
                        } else if ("versionName".equals(aName)) {
                            int idx = ensureString(strings, versionName);
                            cb.putInt(aOff + 8, idx);
                            cb.put(aOff + 15, (byte) TYPE_STRING);
                            cb.putInt(aOff + 16, idx);
                        }
                    } else if ("uses-sdk".equals(elemName)) {
                        if ("minSdkVersion".equals(aName)) {
                            cb.putInt(aOff + 8, -1);
                            cb.put(aOff + 15, (byte) TYPE_INT_DEC);
                            cb.putInt(aOff + 16, minSdk);
                        } else if ("targetSdkVersion".equals(aName)) {
                            cb.putInt(aOff + 8, -1);
                            cb.put(aOff + 15, (byte) TYPE_INT_DEC);
                            cb.putInt(aOff + 16, targetSdk);
                        }
                    } else if ("application".equals(elemName)) {
                        if ("hardwareAccelerated".equals(aName) && valType == TYPE_INT_BOOLEAN) {
                            cb.putInt(aOff + 16, hardwareAccelerated ? -1 : 0);
                        }
                    }
                }
            }
            updatedChunks.add(ch);
        }

        byte[] newStringPool = encodeStringPoolUtf16(strings);
        byte[] newResMap = encodeResMap(resMap);

        int totalSize = 8 + newStringPool.length + newResMap.length;
        for (RawChunk ch : updatedChunks) {
            totalSize += ch.data.length;
        }

        ByteBuffer out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        out.putShort((short) RES_XML_TYPE);
        out.putShort((short) 8);
        out.putInt(totalSize);
        out.put(newStringPool);
        out.put(newResMap);
        for (RawChunk ch : updatedChunks) {
            out.put(ch.data);
        }
        return out.array();
    }

    private static RawChunk buildStartElementUsesPermission(int androidNsIdx,
                                                            int nameAttrIdx,
                                                            int usesPermIdx,
                                                            int permValIdx) {
        // Header (16) + StartElemBody (20) + 1 Attribute (20) = 56 bytes
        ByteBuffer bb = ByteBuffer.allocate(56).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) RES_XML_START_ELEMENT_TYPE);
        bb.putShort((short) 16);
        bb.putInt(56);
        bb.putInt(1); // lineNumber
        bb.putInt(-1); // comment
        bb.putInt(-1); // ns
        bb.putInt(usesPermIdx); // name
        bb.putShort((short) 20); // attributeStart
        bb.putShort((short) 20); // attributeSize
        bb.putShort((short) 1); // attributeCount
        bb.putShort((short) 0); // idIndex
        bb.putShort((short) 0); // classIndex
        bb.putShort((short) 0); // styleIndex

        // Attribute: android:name="android.permission.XYZ"
        bb.putInt(androidNsIdx);
        bb.putInt(nameAttrIdx);
        bb.putInt(permValIdx);
        bb.putShort((short) 8); // value size
        bb.put((byte) 0); // res0
        bb.put((byte) TYPE_STRING);
        bb.putInt(permValIdx);

        RawChunk ch = new RawChunk();
        ch.type = RES_XML_START_ELEMENT_TYPE;
        ch.headerSize = 16;
        ch.data = bb.array();
        return ch;
    }

    private static RawChunk buildEndElement(int nameIdx) {
        ByteBuffer bb = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) RES_XML_END_ELEMENT_TYPE);
        bb.putShort((short) 16);
        bb.putInt(24);
        bb.putInt(1);
        bb.putInt(-1);
        bb.putInt(-1);
        bb.putInt(nameIdx);
        RawChunk ch = new RawChunk();
        ch.type = RES_XML_END_ELEMENT_TYPE;
        ch.headerSize = 16;
        ch.data = bb.array();
        return ch;
    }

    private static int ensureString(List<String> strings, String value) {
        int idx = strings.indexOf(value);
        if (idx >= 0) return idx;
        strings.add(value);
        return strings.size() - 1;
    }

    private static String getString(List<String> strings, int idx) {
        if (idx < 0 || idx >= strings.size()) return "";
        return strings.get(idx);
    }

    public static List<String> parseStringPool(byte[] data, int offset) {
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        int stringCount = buf.getInt(offset + 8);
        int flags = buf.getInt(offset + 16);
        int stringsStart = buf.getInt(offset + 20);
        boolean isUtf8 = (flags & 0x100) != 0;

        int offsetsBase = offset + 28;
        int stringsBase = offset + stringsStart;
        List<String> out = new ArrayList<>(stringCount);

        for (int i = 0; i < stringCount; i++) {
            int strOff = stringsBase + buf.getInt(offsetsBase + i * 4);
            if (isUtf8) {
                int p = strOff;
                int charLen = data[p++] & 0xFF;
                if ((charLen & 0x80) != 0) {
                    charLen = ((charLen & 0x7F) << 8) | (data[p++] & 0xFF);
                }
                int byteLen = data[p++] & 0xFF;
                if ((byteLen & 0x80) != 0) {
                    byteLen = ((byteLen & 0x7F) << 8) | (data[p++] & 0xFF);
                }
                out.add(new String(data, p, byteLen, StandardCharsets.UTF_8));
            } else {
                int p = strOff;
                int charLen = ((data[p + 1] & 0xFF) << 8) | (data[p] & 0xFF);
                p += 2;
                if ((charLen & 0x8000) != 0) {
                    int low = ((data[p + 1] & 0xFF) << 8) | (data[p] & 0xFF);
                    charLen = ((charLen & 0x7FFF) << 16) | low;
                    p += 2;
                }
                out.add(new String(data, p, charLen * 2, StandardCharsets.UTF_16LE));
            }
        }
        return out;
    }

    public static byte[] encodeStringPoolUtf16(List<String> strings) throws Exception {
        ByteArrayOutputStream strBytes = new ByteArrayOutputStream();
        int[] offsets = new int[strings.size()];
        for (int i = 0; i < strings.size(); i++) {
            offsets[i] = strBytes.size();
            String s = strings.get(i) == null ? "" : strings.get(i);
            byte[] utf16 = s.getBytes(StandardCharsets.UTF_16LE);
            int charLen = s.length();
            if (charLen > 0x7FFF) {
                int high = ((charLen >> 16) & 0x7FFF) | 0x8000;
                int low = charLen & 0xFFFF;
                strBytes.write(high & 0xFF);
                strBytes.write((high >> 8) & 0xFF);
                strBytes.write(low & 0xFF);
                strBytes.write((low >> 8) & 0xFF);
            } else {
                strBytes.write(charLen & 0xFF);
                strBytes.write((charLen >> 8) & 0xFF);
            }
            strBytes.write(utf16);
            strBytes.write(0);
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
        bb.putInt(0); // styleCount
        bb.putInt(0); // flags = UTF-16LE
        bb.putInt(stringsStart);
        bb.putInt(0); // stylesStart
        for (int off : offsets) {
            bb.putInt(off);
        }
        bb.put(strBytes.toByteArray());
        return bb.array();
    }

    private static byte[] encodeResMap(List<Integer> resIds) {
        int size = 8 + resIds.size() * 4;
        ByteBuffer bb = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) RES_XML_RESOURCE_MAP_TYPE);
        bb.putShort((short) 8);
        bb.putInt(size);
        for (int id : resIds) {
            bb.putInt(id);
        }
        return bb.array();
    }
}
