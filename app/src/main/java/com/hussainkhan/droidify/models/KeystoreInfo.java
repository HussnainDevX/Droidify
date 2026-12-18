package com.hussainkhan.droidify.models;

public class KeystoreInfo {
    public String id;
    public String name;
    public String filePath;
    public String alias;
    public String storeType; // PKCS12, BKS, JKS
    public String subjectDn;
    public String sha1;
    public String sha256;
    public long validFrom;
    public long validUntil;
    public long createdAt;
    public boolean isDefault;
}
