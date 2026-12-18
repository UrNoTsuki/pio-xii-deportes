package com.UrNoTsuki.PIOXII;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

final class BiometricSessionStore {
    private static final String KEY_ALIAS = "pio_xii_biometric_session_key";
    private static final String PREFERENCES = "biometric_session";
    private static final String WRAPPED_KEY = "wrapped_key";
    private static final String WRAPPED_KEY_IV = "wrapped_key_iv";
    private static final String REFRESH_TOKEN = "refresh_token";
    private static final String REFRESH_TOKEN_IV = "refresh_token_iv";
    private static final int GCM_TAG_BITS = 128;
    private static final int DATA_KEY_BYTES = 32;

    private final SharedPreferences preferences;

    BiometricSessionStore(Context context) {
        preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    boolean hasSavedSession() {
        return !preferences.getString(WRAPPED_KEY, "").isEmpty()
                && !preferences.getString(WRAPPED_KEY_IV, "").isEmpty()
                && !preferences.getString(REFRESH_TOKEN, "").isEmpty()
                && !preferences.getString(REFRESH_TOKEN_IV, "").isEmpty();
    }

    Cipher createEnrollmentCipher() throws IOException {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
            return cipher;
        } catch (GeneralSecurityException error) {
            try {
                deleteKey();
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey());
                return cipher;
            } catch (GeneralSecurityException retryError) {
                retryError.addSuppressed(error);
                throw new IOException(
                        "No se pudo preparar el acceso biométrico.", retryError);
            }
        }
    }

    Cipher createUnlockCipher() throws IOException {
        if (!hasSavedSession()) {
            throw new IOException("No hay una sesión guardada para desbloquear.");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    getExistingKey(),
                    new GCMParameterSpec(
                            GCM_TAG_BITS,
                            decode(preferences.getString(WRAPPED_KEY_IV, ""))));
            return cipher;
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            clearSavedSession();
            throw new IOException(
                    "La huella guardada ya no está disponible. Inicia sesión con tu "
                            + "contraseña y vuelve a activar el acceso biométrico.",
                    error);
        }
    }

    byte[] saveSession(Cipher wrappingCipher, String refreshToken) throws IOException {
        byte[] dataKey = new byte[DATA_KEY_BYTES];
        new SecureRandom().nextBytes(dataKey);
        try {
            byte[] wrappedKey = wrappingCipher.doFinal(dataKey);
            byte[] wrappedKeyIv = wrappingCipher.getIV();
            EncryptedValue encryptedToken = encrypt(dataKey, refreshToken);
            boolean saved = preferences.edit()
                    .putString(WRAPPED_KEY, encode(wrappedKey))
                    .putString(WRAPPED_KEY_IV, encode(wrappedKeyIv))
                    .putString(REFRESH_TOKEN, encode(encryptedToken.value))
                    .putString(REFRESH_TOKEN_IV, encode(encryptedToken.iv))
                    .commit();
            if (!saved) {
                throw new IOException("No se pudo guardar la sesión biométrica.");
            }
            return dataKey;
        } catch (GeneralSecurityException error) {
            throw new IOException("No se pudo proteger la sesión biométrica.", error);
        }
    }

    byte[] unlockDataKey(Cipher cipher) throws IOException {
        try {
            return cipher.doFinal(decode(preferences.getString(WRAPPED_KEY, "")));
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            clearSavedSession();
            throw new IOException(
                    "No se pudo desbloquear la sesión. Inicia sesión con tu contraseña.",
                    error);
        }
    }

    String readRefreshToken(byte[] dataKey) throws IOException {
        try {
            byte[] encryptedToken = decode(preferences.getString(REFRESH_TOKEN, ""));
            byte[] iv = decode(preferences.getString(REFRESH_TOKEN_IV, ""));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(dataKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encryptedToken), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException error) {
            clearSavedSession();
            throw new IOException(
                    "No se pudo abrir la sesión guardada. Inicia sesión con tu contraseña.",
                    error);
        }
    }

    void updateRefreshToken(byte[] dataKey, String refreshToken) throws IOException {
        try {
            EncryptedValue encryptedToken = encrypt(dataKey, refreshToken);
            boolean saved = preferences.edit()
                    .putString(REFRESH_TOKEN, encode(encryptedToken.value))
                    .putString(REFRESH_TOKEN_IV, encode(encryptedToken.iv))
                    .commit();
            if (!saved) {
                throw new IOException("No se pudo actualizar la sesión biométrica.");
            }
        } catch (GeneralSecurityException error) {
            clearSavedSession();
            throw new IOException("No se pudo proteger la sesión actualizada.", error);
        }
    }

    void clearSavedSession() throws IOException {
        if (!preferences.edit().clear().commit()) {
            throw new IOException("No se pudo borrar la sesión biométrica guardada.");
        }
    }

    void clear() throws IOException {
        clearSavedSession();
        try {
            deleteKey();
        } catch (GeneralSecurityException error) {
            throw new IOException("No se pudo borrar la clave biométrica.", error);
        }
    }

    private void deleteKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = loadKeyStore();
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS);
        }
    }

    private SecretKey getOrCreateKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = loadKeyStore();
        if (keyStore.containsAlias(KEY_ALIAS)) {
            try {
                return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
            } catch (GeneralSecurityException error) {
                keyStore.deleteEntry(KEY_ALIAS);
            }
        }

        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                    0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        } else {
            builder.setUserAuthenticationValidityDurationSeconds(-1);
        }

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(builder.build());
        return generator.generateKey();
    }

    private SecretKey getExistingKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = loadKeyStore();
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            throw new GeneralSecurityException("No existe la clave biométrica.");
        }
        return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
    }

    private KeyStore loadKeyStore() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        return keyStore;
    }

    private EncryptedValue encrypt(byte[] key, String value)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.ENCRYPT_MODE,
                new SecretKeySpec(key, "AES"));
        return new EncryptedValue(
                cipher.getIV(),
                cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)));
    }

    private String encode(byte[] value) {
        return Base64.encodeToString(value, Base64.NO_WRAP);
    }

    private byte[] decode(String value) {
        return Base64.decode(value, Base64.NO_WRAP);
    }

    private static final class EncryptedValue {
        private final byte[] iv;
        private final byte[] value;

        EncryptedValue(byte[] iv, byte[] value) {
            this.iv = iv;
            this.value = value;
        }
    }
}
