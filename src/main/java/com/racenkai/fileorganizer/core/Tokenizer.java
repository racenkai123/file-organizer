package com.racenkai.fileorganizer.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Tokenizer {
    private static final Set<String> STOPWORDS = Set.of(
            "the", "and", "of", "for", "to", "in", "on", "at", "by", "an", "my",
            "copy", "final", "new", "file", "img", "image", "doc", "untitled",
            "misc", "stuff", "temp", "tmp", "draft", "v1", "v2", "v3",
            "win", "mac", "linux", "x64", "x86", "amd", "arm", "exe", "setup", "install",
            "installer", "readme", "notice", "manifest", "ufs", "non");

    private Tokenizer() {
    }

    public static List<String> tokenize(String name) {
        List<String> words = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        char prev = 0;
        char[] chars = name.toCharArray();
        for (int i = 0; i < chars.length; i++) {
            char c = chars[i];
            if (!Character.isLetterOrDigit(c)) {
                flush(cur, words);
                prev = 0;
                continue;
            }
            if (prev != 0) {
                char next = i + 1 < chars.length ? chars[i + 1] : 0;
                boolean boundary = (Character.isLowerCase(prev) && Character.isUpperCase(c))

                        || (Character.isUpperCase(prev) && Character.isUpperCase(c) && Character.isLowerCase(next))
                        || (Character.isLetter(prev) && Character.isDigit(c))
                        || (Character.isDigit(prev) && Character.isLetter(c));
                if (boundary) {
                    flush(cur, words);
                }
            }
            cur.append(c);
            prev = c;
        }
        flush(cur, words);

        Set<String> out = new LinkedHashSet<>();
        for (String w : words) {
            w = w.toLowerCase(Locale.ROOT);
            boolean numeric = w.chars().allMatch(Character::isDigit);
            boolean year = numeric && w.length() == 4 && (w.startsWith("19") || w.startsWith("20"));
            if (w.length() < 2 || (numeric && !year)) {
                continue;
            }
            String s = singular(w);
            if (STOPWORDS.contains(w) || STOPWORDS.contains(s)) {
                continue;
            }
            out.add(s);
        }
        return new ArrayList<>(out);
    }

    static String singular(String w) {
        if (w.length() <= 3) {
            return w;
        }
        if (w.endsWith("ies")) {
            return w.substring(0, w.length() - 3) + "y";
        }
        if (w.endsWith("sses")) {
            return w.substring(0, w.length() - 2);
        }
        for (String end : new String[] {"xes", "ches", "shes", "zes"}) {
            if (w.endsWith(end)) {
                return w.substring(0, w.length() - 2);
            }
        }
        if (w.endsWith("s") && !w.endsWith("ss") && !w.endsWith("us") && !w.endsWith("is")
                && !w.endsWith("ics")) {
            return w.substring(0, w.length() - 1);
        }
        return w;
    }

    private static void flush(StringBuilder cur, List<String> words) {
        if (cur.length() > 0) {
            words.add(cur.toString());
            cur.setLength(0);
        }
    }
}
