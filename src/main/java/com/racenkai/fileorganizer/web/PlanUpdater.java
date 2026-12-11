package com.racenkai.fileorganizer.web;

import com.racenkai.fileorganizer.core.PlannedMove;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class PlanUpdater {

    private PlanUpdater() {
    }

    public static List<String> update(List<PlannedMove> plan, Map<String, String> form) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < plan.size(); i++) {
            PlannedMove m = plan.get(i);
            String typed = clean(form.get("other_" + i));
            String picked = clean(form.get("dest_" + i));
            boolean ticked = form.containsKey("apply_" + i);

            if (!typed.isEmpty()) {
                try {
                    Path folder = Path.of(typed);
                    if (!folder.isAbsolute()) {
                        problems.add("\"" + typed + "\" for " + m.getItem().name() + " needs to be a full folder path, like C:\\Users\\you\\Documents\\Taxes.");
                        continue;
                    }
                    m.setDestination(folder.normalize());
                    ticked = true;
                } catch (InvalidPathException e) {
                    problems.add("\"" + typed + "\" isn't a valid folder path.");
                    continue;
                }
            } else if (!picked.isEmpty() && (m.getDestination() == null || !picked.equals(m.getDestination().toString()))) {
                m.setDestination(Path.of(picked));
            }
            m.setApply(ticked && m.getDestination() != null);
        }
        return problems;
    }

    static String clean(String s) {
        if (s == null) {
            return "";
        }
        s = s.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        return s;
    }
}
