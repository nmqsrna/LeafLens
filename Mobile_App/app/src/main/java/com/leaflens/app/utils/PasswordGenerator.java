//date: 09_12_2026
//makes a strong temporary password for new staff (FR-STF-01)
//8 chars: at least 1 upper, 1 lower, 1 digit, 1 symbol
//no look-alike characters (0 O 1 l I) so staff can type it from whatsapp easily

package com.leaflens.app.utils;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

public final class PasswordGenerator {

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";    //no I, O
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";   //no l
    private static final String DIGITS = "23456789";                   //no 0, 1
    private static final String SYMBOLS = "@#$%&*";
    private static final String ALL = UPPER + LOWER + DIGITS + SYMBOLS;
    private static final int LENGTH = 8;

    //same rule as set password screen and server
    private static final Pattern STRONG =
            Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");

    //securerandom = unpredictable (normal Random can be guessed)
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator(){}

    public static String generate(){
        List<Character> chars = new ArrayList<>();

        //1. one of each type (so the rule is always met)
        chars.add(pick(UPPER));
        chars.add(pick(LOWER));
        chars.add(pick(DIGITS));
        chars.add(pick(SYMBOLS));

        //2. fill the rest from all types
        while(chars.size() < LENGTH){
            chars.add(pick(ALL));
        }

        //3. shuffle so the first 4 are not always upper, lower, digit, symbol
        Collections.shuffle(chars, RANDOM);

        StringBuilder sb = new StringBuilder();
        for(char c : chars) sb.append(c);
        return sb.toString();
    }

    public static boolean isStrong(String password){
        return password != null && STRONG.matcher(password).matches();
    }

    private static char pick(String from){
        return from.charAt(RANDOM.nextInt(from.length()));
    }
}