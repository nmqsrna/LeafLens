package com.leaflens.app.utils;

import androidx.annotation.Nullable;

/**
 * Phone number helper for login.
 * Users type a phone number; Firebase Authentication uses a hidden email made from it.
 * Example: "012-345 6789" -> "0123456789" -> "60123456789@leaflens.app"
 */
public final class PhoneUtils {

    private static final String LOGIN_DOMAIN = "@leaflens.app";

    private PhoneUtils() { }

    /**
     * Cleans what the user typed into a local number like "0123456789".
     * Accepts spaces, dashes and +60. Returns null if it is not a valid Malaysian mobile number.
     */
    @Nullable
    public static String normalize(String input) {
        if (input == null) return null;

        // Keep digits only: "+60 12-345 6789" -> "60123456789"
        String digits = input.replaceAll("[^0-9]", "");

        // Country code -> local format: "60123456789" -> "0123456789"
        if (digits.startsWith("60")) {
            digits = "0" + digits.substring(2);
        }

        return isValidMobile(digits) ? digits : null;
    }

    /** Malaysian mobile: starts with 01, 10 or 11 digits in total. */
    public static boolean isValidMobile(String digits) {
        return digits != null && digits.matches("01\\d{8,9}");
    }

    /** "0123456789" -> "60123456789@leaflens.app" (the hidden login email) */
    public static String toLoginEmail(String localNumber) {
        return "60" + localNumber.substring(1) + LOGIN_DOMAIN;
    }

    /** For display: "0123456789" -> "012-345 6789", "01112345678" -> "011-1234 5678" */
    public static String format(String localNumber) {
        if (localNumber == null || localNumber.length() < 10) return localNumber;
        String prefix = localNumber.substring(0, 3);
        String rest = localNumber.substring(3);
        int split = rest.length() - 4;
        return prefix + "-" + rest.substring(0, split) + " " + rest.substring(split);
    }
}