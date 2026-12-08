//date: 09_12_2026
//name helpers: skip titles (encik, puan, haji...) and make initials

package com.leaflens.app.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class NameUtils {

    //titles to skip (e.g. "Encik Ali Ahmad" > Ali Ahmad)
    private static final Set<String> TITLES = new HashSet<>(Arrays.asList(
            "encik", "en", "en.", "puan", "pn", "pn.", "cik", "tuan", "tn", "tn.",
            "haji", "hj", "hj.", "hajah", "hjh", "hjh.",
            "dr", "dr.", "mr", "mr.", "mrs", "mrs.", "ms", "ms.",
            "dato", "dato'", "datuk", "datin"));

    private NameUtils(){}   //no objects, only static helpers

    //name words without titles
    private static List<String> realWords(String fullName){
        List<String> words = new ArrayList<>();
        if(fullName == null) return words;
        for(String word : fullName.trim().split("\\s+")){
            if(!word.isEmpty() && !TITLES.contains(word.toLowerCase(Locale.ROOT))){
                words.add(word);
            }
        }
        return words;
    }

    //"Encik Ali Ahmad" > "AA", "Siti" > "S", empty > "?"
    public static String initials(String fullName){
        List<String> words = realWords(fullName);
        if(words.isEmpty()) return "?";

        StringBuilder sb = new StringBuilder();
        sb.append(words.get(0).charAt(0));
        if(words.size() > 1) sb.append(words.get(1).charAt(0));
        return sb.toString().toUpperCase(Locale.ROOT);
    }
}