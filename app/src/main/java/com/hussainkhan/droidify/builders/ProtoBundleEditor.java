package com.hussainkhan.droidify.builders;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java Protobuf wire parser/writer for Android App Bundle (.aab):
 * - Generates valid BundleConfig.pb
 * - Patches aapt.pb.XmlNode (base/manifest/AndroidManifest.xml)
 * - Patches aapt.pb.ResourceTable (base/resources.pb)
 */
public class ProtoBundleEditor {

    private static class WireField {
        int fieldNum;
        int wireType;
        long varintVal;
        byte[] bytesVal;
        int fixed32;
        long fixed64;
    }

    public static byte[] buildBundleConfigPb() throws Exception {
        // bundletool { version: "1.17.2" } (field 1)
        ByteArrayOutputStream bundletool = new ByteArrayOutputStream();
        writeString(bundletool, 2, "1.17.2");

        // SplitDimension { value: ABI(1), negate: false } etc.
        ByteArrayOutputStream splitsConfig = new ByteArrayOutputStream();
        writeBytes(splitsConfig, 1, buildSplitDimension(1)); // ABI
        writeBytes(splitsConfig, 1, buildSplitDimension(2)); // SCREEN_DENSITY
        writeBytes(splitsConfig, 1, buildSplitDimension(3)); // LANGUAGE

        ByteArrayOutputStream optimizations = new ByteArrayOutputStream();
        writeBytes(optimizations, 1, splitsConfig.toByteArray());

        ByteArrayOutputStream root = new ByteArrayOutputStream();
        writeBytes(root, 1, bundletool.toByteArray());
        writeBytes(root, 2, optimizations.toByteArray());
        writeVarintField(root, 4, 0); // BundleType.REGULAR = 0
        return root.toByteArray();
    }

    private static byte[] buildSplitDimension(int value) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeVarintField(out, 1, value);
        return out.toByteArray();
    }

    public static byte[] patchProtoManifest(byte[] rawXmlNode,
                                            String packageName,
                                            int versionCode,
                                            String versionName,
                                            int minSdk,
                                            int targetSdk,
                                            boolean hardwareAccelerated,
                                            List<String> permissions) throws Exception {
        List<WireField> nodeFields = parseFields(rawXmlNode);
        for (WireField wf : nodeFields) {
            if (wf.fieldNum == 1 && wf.wireType == 2) {
                wf.bytesVal = patchXmlElement(
                        wf.bytesVal, packageName, versionCode, versionName,
                        minSdk, targetSdk, hardwareAccelerated, permissions);
            }
        }
        return encodeFields(nodeFields);
    }

    private static byte[] patchXmlElement(byte[] elemBytes,
                                          String packageName,
                                          int versionCode,
                                          String versionName,
                                          int minSdk,
                                          int targetSdk,
                                          boolean hardwareAccelerated,
                                          List<String> permissions) throws Exception {
        List<WireField> fields = parseFields(elemBytes);
        String elemName = "";
        for (WireField wf : fields) {
            if (wf.fieldNum == 3 && wf.wireType == 2) {
                elemName = new String(wf.bytesVal, StandardCharsets.UTF_8);
            }
        }

        List<WireField> outFields = new ArrayList<>();
        boolean insertedPerms = false;

        for (WireField wf : fields) {
            if (wf.fieldNum == 4 && wf.wireType == 2) {
                // XmlAttribute
                wf.bytesVal = patchXmlAttribute(
                        wf.bytesVal, elemName, packageName, versionCode, versionName,
                        minSdk, targetSdk, hardwareAccelerated);
                outFields.add(wf);
            } else if (wf.fieldNum == 5 && wf.wireType == 2) {
                // Child XmlNode
                String childName = peekElementName(wf.bytesVal);
                if ("manifest".equals(elemName) && "application".equals(childName) && !insertedPerms) {
                    insertedPerms = true;
                    if (permissions != null) {
                        for (String perm : permissions) {
                            if (perm == null || perm.trim().isEmpty()) continue;
                            WireField permField = new WireField();
                            permField.fieldNum = 5;
                            permField.wireType = 2;
                            permField.bytesVal = buildUsesPermissionXmlNode(perm.trim());
                            outFields.add(permField);
                        }
                    }
                }
                wf.bytesVal = patchProtoManifest(
                        wf.bytesVal, packageName, versionCode, versionName,
                        minSdk, targetSdk, hardwareAccelerated, permissions);
                outFields.add(wf);
            } else {
                outFields.add(wf);
            }
        }
        return encodeFields(outFields);
    }

    private static String peekElementName(byte[] xmlNodeBytes) {
        for (WireField wf : parseFields(xmlNodeBytes)) {
            if (wf.fieldNum == 1 && wf.wireType == 2) {
                for (WireField ef : parseFields(wf.bytesVal)) {
                    if (ef.fieldNum == 3 && ef.wireType == 2) {
                        return new String(ef.bytesVal, StandardCharsets.UTF_8);
                    }
                }
            }
        }
        return "";
    }

    private static byte[] patchXmlAttribute(byte[] attrBytes,
                                            String elemName,
                                            String packageName,
                                            int versionCode,
                                            String versionName,
                                            int minSdk,
                                            int targetSdk,
                                            boolean hardwareAccelerated) throws Exception {
        List<WireField> fields = parseFields(attrBytes);
        String attrName = "";
        for (WireField wf : fields) {
            if (wf.fieldNum == 2 && wf.wireType == 2) {
                attrName = new String(wf.bytesVal, StandardCharsets.UTF_8);
            }
        }

        for (WireField wf : fields) {
            if (wf.fieldNum == 3 && wf.wireType == 2) {
                if ("manifest".equals(elemName)) {
                    if ("package".equals(attrName)) {
                        wf.bytesVal = packageName.getBytes(StandardCharsets.UTF_8);
                    } else if ("versionCode".equals(attrName)) {
                        wf.bytesVal = String.valueOf(versionCode).getBytes(StandardCharsets.UTF_8);
                    } else if ("versionName".equals(attrName)) {
                        wf.bytesVal = versionName.getBytes(StandardCharsets.UTF_8);
                    }
                } else if ("uses-sdk".equals(elemName)) {
                    if ("minSdkVersion".equals(attrName)) {
                        wf.bytesVal = String.valueOf(minSdk).getBytes(StandardCharsets.UTF_8);
                    } else if ("targetSdkVersion".equals(attrName)) {
                        wf.bytesVal = String.valueOf(targetSdk).getBytes(StandardCharsets.UTF_8);
                    }
                } else if ("application".equals(elemName) && "hardwareAccelerated".equals(attrName)) {
                    wf.bytesVal = String.valueOf(hardwareAccelerated).getBytes(StandardCharsets.UTF_8);
                }
            } else if (wf.fieldNum == 6 && wf.wireType == 2) {
                // Item compiled_item -> Primitive (field 7) -> int_decimal_value (field 3) or boolean_value (field 18)
                if ("manifest".equals(elemName) && "versionCode".equals(attrName)) {
                    wf.bytesVal = buildIntPrimitiveItem(versionCode);
                } else if ("uses-sdk".equals(elemName) && "minSdkVersion".equals(attrName)) {
                    wf.bytesVal = buildIntPrimitiveItem(minSdk);
                } else if ("uses-sdk".equals(elemName) && "targetSdkVersion".equals(attrName)) {
                    wf.bytesVal = buildIntPrimitiveItem(targetSdk);
                } else if ("application".equals(elemName) && "hardwareAccelerated".equals(attrName)) {
                    wf.bytesVal = buildBoolPrimitiveItem(hardwareAccelerated);
                }
            }
        }
        return encodeFields(fields);
    }

    private static byte[] buildIntPrimitiveItem(int value) throws Exception {
        ByteArrayOutputStream prim = new ByteArrayOutputStream();
        writeVarintField(prim, 3, value);
        ByteArrayOutputStream item = new ByteArrayOutputStream();
        writeBytes(item, 7, prim.toByteArray());
        return item.toByteArray();
    }

    private static byte[] buildBoolPrimitiveItem(boolean value) throws Exception {
        ByteArrayOutputStream prim = new ByteArrayOutputStream();
        writeVarintField(prim, 18, value ? 1 : 0);
        ByteArrayOutputStream item = new ByteArrayOutputStream();
        writeBytes(item, 7, prim.toByteArray());
        return item.toByteArray();
    }

    private static byte[] buildUsesPermissionXmlNode(String permission) throws Exception {
        ByteArrayOutputStream attr = new ByteArrayOutputStream();
        writeString(attr, 1, "http://schemas.android.com/apk/res/android");
        writeString(attr, 2, "name");
        writeString(attr, 3, permission);
        writeVarintField(attr, 5, 0x01010003L);

        ByteArrayOutputStream elem = new ByteArrayOutputStream();
        writeString(elem, 3, "uses-permission");
        writeBytes(elem, 4, attr.toByteArray());

        ByteArrayOutputStream node = new ByteArrayOutputStream();
        writeBytes(node, 1, elem.toByteArray());
        return node.toByteArray();
    }

    public static byte[] patchProtoResources(byte[] rawResourcesPb,
                                             String newAppName,
                                             String newPackageName) throws Exception {
        List<WireField> rootFields = parseFields(rawResourcesPb);
        for (WireField wf : rootFields) {
            if (wf.fieldNum == 2 && wf.wireType == 2) {
                // aapt.pb.Package
                wf.bytesVal = patchPackageMessage(wf.bytesVal, newAppName, newPackageName);
            }
        }
        return encodeFields(rootFields);
    }

    private static byte[] patchPackageMessage(byte[] pkgBytes, String newAppName, String newPackageName) throws Exception {
        List<WireField> fields = parseFields(pkgBytes);
        for (WireField wf : fields) {
            if (wf.fieldNum == 2 && wf.wireType == 2) {
                // package_name
                if ("com.droidify.template.app".equals(new String(wf.bytesVal, StandardCharsets.UTF_8))) {
                    wf.bytesVal = newPackageName.getBytes(StandardCharsets.UTF_8);
                }
            } else if (wf.fieldNum == 3 && wf.wireType == 2) {
                // Type
                wf.bytesVal = replaceUtf8LiteralInMessage(wf.bytesVal, "DroidifyApp", newAppName);
            }
        }
        return encodeFields(fields);
    }

    private static byte[] replaceUtf8LiteralInMessage(byte[] msgBytes, String target, String replacement) throws Exception {
        List<WireField> fields = parseFields(msgBytes);
        if (fields.isEmpty()) return msgBytes;
        for (WireField wf : fields) {
            if (wf.wireType == 2 && wf.bytesVal != null) {
                String asStr = new String(wf.bytesVal, StandardCharsets.UTF_8);
                if (target.equals(asStr)) {
                    wf.bytesVal = replacement.getBytes(StandardCharsets.UTF_8);
                } else if (wf.bytesVal.length > 2) {
                    List<WireField> sub = parseFields(wf.bytesVal);
                    if (!sub.isEmpty() && isExactParse(wf.bytesVal, sub)) {
                        wf.bytesVal = replaceUtf8LiteralInMessage(wf.bytesVal, target, replacement);
                    }
                }
            }
        }
        return encodeFields(fields);
    }

    private static boolean isExactParse(byte[] raw, List<WireField> fields) {
        try {
            return encodeFields(fields).length == raw.length;
        } catch (Exception e) {
            return false;
        }
    }

    private static List<WireField> parseFields(byte[] data) {
        List<WireField> list = new ArrayList<>();
        int pos = 0;
        try {
            while (pos < data.length) {
                long[] tagRes = readVarint(data, pos);
                long tag = tagRes[0];
                pos = (int) tagRes[1];
                int fieldNum = (int) (tag >>> 3);
                int wireType = (int) (tag & 0x7);
                if (fieldNum <= 0) return new ArrayList<>();
                WireField wf = new WireField();
                wf.fieldNum = fieldNum;
                wf.wireType = wireType;
                if (wireType == 0) {
                    long[] valRes = readVarint(data, pos);
                    wf.varintVal = valRes[0];
                    pos = (int) valRes[1];
                } else if (wireType == 1) {
                    if (pos + 8 > data.length) return new ArrayList<>();
                    long v = 0;
                    for (int i = 0; i < 8; i++) {
                        v |= ((long) (data[pos + i] & 0xFF)) << (8 * i);
                    }
                    wf.fixed64 = v;
                    pos += 8;
                } else if (wireType == 2) {
                    long[] lenRes = readVarint(data, pos);
                    int len = (int) lenRes[0];
                    pos = (int) lenRes[1];
                    if (len < 0 || pos + len > data.length) return new ArrayList<>();
                    wf.bytesVal = new byte[len];
                    System.arraycopy(data, pos, wf.bytesVal, 0, len);
                    pos += len;
                } else if (wireType == 5) {
                    if (pos + 4 > data.length) return new ArrayList<>();
                    int v = (data[pos] & 0xFF)
                            | ((data[pos + 1] & 0xFF) << 8)
                            | ((data[pos + 2] & 0xFF) << 16)
                            | ((data[pos + 3] & 0xFF) << 24);
                    wf.fixed32 = v;
                    pos += 4;
                } else {
                    return new ArrayList<>();
                }
                list.add(wf);
            }
        } catch (Exception e) {
            return new ArrayList<>();
        }
        return list;
    }

    private static byte[] encodeFields(List<WireField> fields) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (WireField wf : fields) {
            long tag = ((long) wf.fieldNum << 3) | (wf.wireType & 0x7);
            writeVarint(out, tag);
            if (wf.wireType == 0) {
                writeVarint(out, wf.varintVal);
            } else if (wf.wireType == 1) {
                for (int i = 0; i < 8; i++) out.write((int) ((wf.fixed64 >>> (8 * i)) & 0xFF));
            } else if (wf.wireType == 2) {
                writeVarint(out, wf.bytesVal.length);
                out.write(wf.bytesVal);
            } else if (wf.wireType == 5) {
                for (int i = 0; i < 4; i++) out.write((wf.fixed32 >>> (8 * i)) & 0xFF);
            }
        }
        return out.toByteArray();
    }

    private static long[] readVarint(byte[] data, int pos) {
        long val = 0;
        int shift = 0;
        while (pos < data.length) {
            int b = data[pos++] & 0xFF;
            val |= (long) (b & 0x7F) << shift;
            if ((b & 0x80) == 0) return new long[]{val, pos};
            shift += 7;
            if (shift > 63) throw new IllegalStateException("Varint overflow");
        }
        throw new IllegalStateException("Truncated varint");
    }

    private static void writeVarint(ByteArrayOutputStream out, long val) {
        while ((val & ~0x7FL) != 0L) {
            out.write((int) ((val & 0x7FL) | 0x80L));
            val >>>= 7;
        }
        out.write((int) (val & 0x7FL));
    }

    private static void writeVarintField(ByteArrayOutputStream out, int fieldNum, long val) {
        writeVarint(out, ((long) fieldNum << 3));
        writeVarint(out, val);
    }

    private static void writeBytes(ByteArrayOutputStream out, int fieldNum, byte[] bytes) throws Exception {
        writeVarint(out, ((long) fieldNum << 3) | 2L);
        writeVarint(out, bytes.length);
        out.write(bytes);
    }

    private static void writeString(ByteArrayOutputStream out, int fieldNum, String str) throws Exception {
        writeBytes(out, fieldNum, str.getBytes(StandardCharsets.UTF_8));
    }
}
