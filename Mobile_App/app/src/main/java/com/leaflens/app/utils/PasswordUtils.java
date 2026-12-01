package com.leaflens.app.utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordUtils {

    //secure pass hashing using PBKDF2 w HMAC-SHA256

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_LENGTH = 256;
    private static final int SALT_LENGTH = 16;
    public static final int MIN_PASSWORD_LENGTH = 8;

    private PasswordUtils(){ }

    //create new random salt (diff for every user)
    public static String generateSalt(){
        byte[] salt = new byte [SALT_LENGTH];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    //turn pass + salt > hash string can be store safely
    public static String hash(String password, String salt){
        byte[] saltBytes = Base64.getDecoder().decode(salt);
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), saltBytes, ITERATIONS, KEY_LENGTH);
        try{
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            byte[] hashBytes = factory.generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hashBytes);
        }catch(NoSuchAlgorithmException | InvalidKeySpecException e){
            throw new IllegalStateException ("Password hashing failed", e);
        }finally{
            spec.clearPassword();
        }
    }

    public static boolean verify (String password, String salt, String expectedHash){
        if (password == null || salt == null || expectedHash == null){
            return false;
        }

        String newHash = hash(password, salt);

        return MessageDigest.isEqual(
                newHash.getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    //clean security answer before hashing
    //small typing diff dont cause mismatch
    //ex: Kuala Lumpur and kuala lumpur become same
    public static String normalizeAnswer(String answer){
        if(answer == null) return "";
        return answer.trim()
                .replaceAll("\\s+"," ")
                .toLowerCase(java.util.Locale.ROOT);
    }

    //pass policy: at least 8 char with at least one letter and one num
    //used by created acc and forgot pass
    public static boolean isStrongPassword(String password){
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) return false;

        boolean hasLetter = false;
        boolean hasDigit = false;
        for(char c : password.toCharArray()){
            if(Character.isLetter(c)) hasLetter = true;
            if(Character.isDigit(c)) hasDigit = true;
        }
        return hasLetter && hasDigit;

    }

}
