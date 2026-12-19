package org.phoneblocker.android;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Arrays;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Secret {
    private static byte[] derive(char[] password, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(password, salt, 210000, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
            Arrays.fill(password, '\0');
        }
    }

    static String create(char[] password) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        Base64.Encoder enc = Base64.getEncoder();
        return enc.encodeToString(salt) + "." + enc.encodeToString(derive(password, salt));
    }

    static boolean verify(char[] attempt, String saved) throws GeneralSecurityException {
        String[] parts = saved.split("\\.", -1);
        if (parts.length != 2) return false;
        Base64.Decoder dec = Base64.getDecoder();
        return MessageDigest.isEqual(dec.decode(parts[1]), derive(attempt, dec.decode(parts[0])));
    }
}
