package com.piyumi.finsight_backend.service;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;

import static java.nio.charset.StandardCharsets.US_ASCII;

/** Encrypts push messages so that only the receiving browser can read them (RFC 8291 and RFC 8188). */
final class WebPush {

    private static final int KEY_LENGTH = 65; // an uncompressed P-256 point: 0x04, x, y

    private WebPush() {}

    static KeyPair newKeyPair() throws GeneralSecurityException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    static byte[] encrypt(byte[] message, byte[] browserKey, byte[] browserSecret) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return encrypt(message, browserKey, browserSecret, newKeyPair(), salt);
    }

    static byte[] encrypt(byte[] message, byte[] browserKey, byte[] browserSecret, KeyPair ours, byte[] salt)
            throws GeneralSecurityException {
        byte[] ourKey = encode((ECPublicKey) ours.getPublic());

        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(ours.getPrivate());
        agreement.doPhase(decode(browserKey), true);

        byte[] info = concat("WebPush: info\0".getBytes(US_ASCII), browserKey, ourKey);
        byte[] secret = hkdf(browserSecret, agreement.generateSecret(), info, 32);
        byte[] key = hkdf(salt, secret, "Content-Encoding: aes128gcm\0".getBytes(US_ASCII), 16);
        byte[] nonce = hkdf(salt, secret, "Content-Encoding: nonce\0".getBytes(US_ASCII), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        byte[] encrypted = cipher.doFinal(concat(message, new byte[]{2})); // 2 marks the last record

        return ByteBuffer.allocate(16 + 4 + 1 + KEY_LENGTH + encrypted.length)
                .put(salt).putInt(4096).put((byte) KEY_LENGTH).put(ourKey).put(encrypted).array();
    }

    static byte[] encode(ECPublicKey key) {
        byte[] result = new byte[KEY_LENGTH];
        result[0] = 4;
        copyRight(key.getW().getAffineX(), result, 33);
        copyRight(key.getW().getAffineY(), result, 65);
        return result;
    }

    static PublicKey decode(byte[] key) throws GeneralSecurityException {
        if (key.length != KEY_LENGTH || key[0] != 4) throw new InvalidKeyException("Not an uncompressed P-256 key");
        ECPoint point = new ECPoint(new BigInteger(1, Arrays.copyOfRange(key, 1, 33)),
                new BigInteger(1, Arrays.copyOfRange(key, 33, 65)));
        AlgorithmParameters curve = AlgorithmParameters.getInstance("EC");
        curve.init(new ECGenParameterSpec("secp256r1"));
        return KeyFactory.getInstance("EC").generatePublic(
                new ECPublicKeySpec(point, curve.getParameterSpec(ECParameterSpec.class)));
    }

    private static void copyRight(BigInteger number, byte[] target, int end) {
        byte[] bytes = number.toByteArray(); // may be shorter than 32 bytes, or have a leading zero
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, target, end - length, length);
    }

    /** One block is enough: no more than 32 bytes are ever needed. */
    private static byte[] hkdf(byte[] salt, byte[] input, byte[] info, int length) throws GeneralSecurityException {
        byte[] extracted = hmac(salt, input);
        return Arrays.copyOf(hmac(extracted, concat(info, new byte[]{1})), length);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] concat(byte[]... parts) {
        ByteBuffer buffer = ByteBuffer.allocate(Arrays.stream(parts).mapToInt(p -> p.length).sum());
        for (byte[] part : parts) buffer.put(part);
        return buffer.array();
    }
}
