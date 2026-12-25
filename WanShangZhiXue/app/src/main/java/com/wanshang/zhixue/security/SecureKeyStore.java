package com.wanshang.zhixue.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Encrypts and stores the user's DeepSeek API Key using Android Keystore (AES-256-GCM).
 * Never logs the API Key in plain text.
 */
public final class SecureKeyStore {

    private static final String ANDROID_KEYSTORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "wanshang_zhixue_deepseek_key_v1";
    private static final String PREF_NAME = "wszx_secure_prefs";
    private static final String KEY_API_CIPHER = "api_key_cipher";
    private static final String KEY_API_IV = "api_key_iv";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;

    private final SharedPreferences prefs;

    public SecureKeyStore(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    private SecretKey getOrCreateSecretKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEYSTORE);
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = keyStore.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE);
        KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build();
        keyGenerator.init(spec);
        return keyGenerator.generateKey();
    }

    public boolean saveApiKey(String plainApiKey) {
        if (plainApiKey == null || plainApiKey.trim().isEmpty()) {
            clearApiKey();
            return true;
        }
        try {
            SecretKey secretKey = getOrCreateSecretKey();
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(plainApiKey.trim().getBytes(StandardCharsets.UTF_8));

            prefs.edit()
                    .putString(KEY_API_CIPHER, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(KEY_API_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public String getApiKey() {
        String cipherB64 = prefs.getString(KEY_API_CIPHER, null);
        String ivB64 = prefs.getString(KEY_API_IV, null);
        if (cipherB64 == null || ivB64 == null) {
            return "";
        }
        try {
            SecretKey secretKey = getOrCreateSecretKey();
            byte[] iv = Base64.decode(ivB64, Base64.NO_WRAP);
            byte[] cipherBytes = Base64.decode(cipherB64, Base64.NO_WRAP);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] plain = cipher.doFinal(cipherBytes);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public boolean hasApiKey() {
        return !getApiKey().isEmpty();
    }

    public void clearApiKey() {
        prefs.edit().remove(KEY_API_CIPHER).remove(KEY_API_IV).apply();
    }
}
