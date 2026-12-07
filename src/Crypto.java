import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** De drie cryptografische primitieven uit de opgave (JCA/JCE). */
public final class Crypto {

    static final SecureRandom RANDOM = new SecureRandom();

    /** Hashfunctie B(.) : SHA-256. */
    static byte[] hash(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** KDF(.) : nieuwe sleutel = HMAC-SHA256(oude sleutel, "kdf") (HKDF-expand stap). */
    static byte[] kdf(byte[] key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal("kdf".getBytes());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** Authenticated encryption met AES-256-GCM. Resultaat = iv || ciphertext. */
    static byte[] encrypt(byte[] key, byte[] plain) {
        try {
            byte[] iv = randomBytes(12);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            byte[] ct = cipher.doFinal(plain);
            return ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** open(.) : geeft de plaintext terug, of null (⊥) als de tag niet klopt. */
    static byte[] decrypt(byte[] key, byte[] data) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, data, 0, 12));
            return cipher.doFinal(data, 12, data.length - 12);
        } catch (Exception e) {
            return null;
        }
    }

    static byte[] randomBytes(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }

    // ---- Proof-of-work (Hashcash) tegen DoS ----

    /** Aantal nulbits waarmee hash(i || v || t || nonce) moet beginnen (~65 000 pogingen). */
    static final int POW_BITS = 16;

    static boolean validPow(int i, byte[] v, byte[] t, long nonce) {
        byte[] h = hash(ByteBuffer.allocate(4 + v.length + t.length + 8).putInt(i).put(v).put(t).putLong(nonce).array());
        return new BigInteger(1, h).bitLength() <= 256 - POW_BITS;
    }

    /** Zoekt (door brute force) een geldige nonce. Kost de client wat rekenwerk per bericht. */
    static long solvePow(int i, byte[] v, byte[] t) {
        long nonce = 0;
        while (!validPow(i, v, t, nonce)) nonce++;
        return nonce;
    }
}
