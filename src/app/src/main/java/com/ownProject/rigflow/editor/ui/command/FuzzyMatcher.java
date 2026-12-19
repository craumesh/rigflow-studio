package com.ownProject.rigflow.editor.ui.command;

import java.util.Locale;

/**
 * Fuzzy prefix, word-boundary, and ordered subsequence scorer for {@link StudioCommand}s.
 */
public final class FuzzyMatcher {
    private FuzzyMatcher() {
    }

    public static int score(String query, StudioCommand command) {
        if (command == null) {
            return -1;
        }
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            return 100;
        }
        String[] tokens = trimmed.toLowerCase(Locale.ROOT).split("\\s+");
        String title = command.title();
        String fallback = (command.category() + " " + command.subtitle() + " " + command.searchText()).trim();
        int totalScore = 0;
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            int titleScore = scoreToken(token, title, true);
            if (titleScore >= 0) {
                totalScore += titleScore;
            } else {
                int fallbackScore = scoreToken(token, fallback, false);
                if (fallbackScore < 0) {
                    return -1;
                }
                totalScore += fallbackScore;
            }
        }
        String fullLower = trimmed.toLowerCase(Locale.ROOT);
        String titleLower = title.toLowerCase(Locale.ROOT);
        if (titleLower.equals(fullLower)) {
            totalScore += 400;
        } else if (titleLower.startsWith(fullLower)) {
            totalScore += 60;
        }
        return totalScore;
    }

    public static int scoreText(String query, String target) {
        if (target == null) {
            return -1;
        }
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            return 100;
        }
        String[] tokens = trimmed.toLowerCase(Locale.ROOT).split("\\s+");
        int total = 0;
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            int s = scoreToken(token, target, true);
            if (s < 0) {
                return -1;
            }
            total += s;
        }
        return total;
    }

    private static int scoreToken(String tokenLower, String target, boolean isPrimaryTitle) {
        if (target == null || target.isEmpty()) {
            return -1;
        }
        String lower = target.toLowerCase(Locale.ROOT);
        if (!isPrimaryTitle) {
            int idx = lower.indexOf(tokenLower);
            if (idx >= 0) {
                return Math.max(25, 90 - Math.min(idx, 50));
            }
            return subsequenceScore(tokenLower, target, false);
        }

        if (lower.equals(tokenLower)) {
            return 1000;
        }
        if (lower.startsWith(tokenLower)) {
            return Math.max(460, 650 - Math.min(180, target.length() - tokenLower.length()));
        }
        int subIdx = lower.indexOf(tokenLower);
        if (subIdx >= 0) {
            if (isWordBoundary(target, subIdx)) {
                return Math.max(340, 450 - subIdx);
            }
            return Math.max(200, 320 - subIdx * 2);
        }
        return subsequenceScore(tokenLower, target, true);
    }

    private static int subsequenceScore(String tokenLower, String target, boolean isPrimaryTitle) {
        String lower = target.toLowerCase(Locale.ROOT);
        int qi = 0;
        int lastMatch = -1;
        int consecutive = 0;
        int boundaryHits = 0;
        int gaps = 0;
        for (int ti = 0; ti < lower.length() && qi < tokenLower.length(); ti++) {
            if (lower.charAt(ti) == tokenLower.charAt(qi)) {
                if (lastMatch >= 0) {
                    int gap = ti - lastMatch - 1;
                    if (gap == 0) {
                        consecutive++;
                    } else {
                        gaps += gap;
                    }
                }
                if (isWordBoundary(target, ti)) {
                    boundaryHits++;
                }
                lastMatch = ti;
                qi++;
            }
        }
        if (qi < tokenLower.length()) {
            return -1;
        }
        if (!isPrimaryTitle) {
            return Math.max(10, 35 + consecutive * 4 - Math.min(20, gaps));
        }
        int raw = 140 + consecutive * 18 + boundaryHits * 26 - gaps * 2;
        return Math.max(20, raw);
    }

    private static boolean isWordBoundary(String text, int index) {
        if (index <= 0) {
            return true;
        }
        char prev = text.charAt(index - 1);
        char curr = text.charAt(index);
        if (prev == ' ' || prev == '_' || prev == '-' || prev == '/' || prev == ':') {
            return true;
        }
        return Character.isLowerCase(prev) && Character.isUpperCase(curr);
    }
}
