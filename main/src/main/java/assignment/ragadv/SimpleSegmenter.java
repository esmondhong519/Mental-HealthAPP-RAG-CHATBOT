package assignment.ragadv;

import java.util.ArrayList;
import java.util.List;

public class SimpleSegmenter {
    private final int maxChars;
    private final int overlap;

    public SimpleSegmenter(int maxChars, int overlap) {
        this.maxChars = Math.max(200, maxChars);
        this.overlap = Math.max(0, overlap);
    }

    public List<String> segment(String text) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank()) return chunks;

        String[] sentences = text.split("(?<=[.!?])\s+|\n{2,}");
        StringBuilder cur = new StringBuilder();
        for (String s : sentences) {
            if (cur.length() + s.length() + 1 > maxChars) {
                if (cur.length() > 0) {
                    chunks.add(cur.toString().trim());
                    int start = Math.max(0, cur.length() - overlap);
                    cur = new StringBuilder(cur.substring(start));
                }
            }
            cur.append(s).append(" ");
        }
        if (cur.length() > 0) chunks.add(cur.toString().trim());
        return chunks;
    }
}
