
package com.clinic;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class Passwords {

    private static final int ITERATIONS = 600000;
    private static final int SALT_LENGTH = 16;
    private static final int KEY_LENGTH = 256;

    private static final SecureRandom RANDOM =
        new SecureRandom();

    private Passwords() {}

    // Password validation
    private static boolean validPassword(String password) {

        return password != null
            && password.length() >= 10
            && password.length() <= 256;
    }

    // Secure key derivation
    private static byte[] derive(
            String password,
            byte[] salt,
            int rounds) throws Exception {

        PBEKeySpec spec = new PBEKeySpec(
            password.toCharArray(),
            salt,
            rounds,
            KEY_LENGTH
        );

        try {

            return SecretKeyFactory
                .getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .getEncoded();

        } finally {

            spec.clearPassword();
        }
    }

    // Secure password hashing
    public static String hash(String password)
            throws Exception {

        if (!validPassword(password)) {

            throw new IllegalArgumentException(
                "Password must contain 10 to 256 characters."
            );
        }

        byte[] salt = new byte[SALT_LENGTH];

        RANDOM.nextBytes(salt);

        byte[] hashedPassword =
            derive(password, salt, ITERATIONS);

        return ITERATIONS + ":"

            + Base64.getEncoder()
                .encodeToString(salt) + ":"

            + Base64.getEncoder()
                .encodeToString(hashedPassword);
    }

    // Secure password verification
    public static boolean verify(
            String password,
            String hash) {

        if (!validPassword(password)
                || hash == null
                || hash.length() > 255) {

            return false;
        }

        try {

            String[] parts = hash.split(":", -1);

            if (parts.length != 3) {
                return false;
            }

            int rounds = Integer.parseInt(parts[0]);

            if (rounds < 600000 || rounds > 1000000) {
                return false;
            }

            byte[] salt =
                Base64.getDecoder().decode(parts[1]);

            byte[] expected =
                Base64.getDecoder().decode(parts[2]);

            if (salt.length != SALT_LENGTH
                    || expected.length != KEY_LENGTH / 8) {

                return false;
            }

            byte[] actual =
                derive(password, salt, rounds);

            return MessageDigest.isEqual(
                expected,
                actual
            );

        } catch (Exception e) {

            return false;
        }
    }
}
