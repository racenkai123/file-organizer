package com.racenkai.fileorganizer.data;

import java.util.ArrayList;
import java.util.List;

final class Paths {

    private Paths() {
    }

    static String join(List<String> paths) {
        return paths == null ? "" : String.join("\n", paths);
    }

    static List<String> split(String joined) {
        List<String> out = new ArrayList<>();
        if (joined != null) {
            for (String line : joined.split("\n")) {
                if (!line.isBlank()) {
                    out.add(line);
                }
            }
        }
        return out;
    }
}
