package assignment.ragadv;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class EvalRecord {
    public final LocalDateTime ts = LocalDateTime.now();
    public final String query;
    public final List<String> rewrites;
    public final String answer;
    public final List<RetrievalHit> hits;
    public final String label;
    public final String notes;

    public EvalRecord(String query, List<String> rewrites, String answer, List<RetrievalHit> hits, String label, String notes) {
        this.query = query;
        this.rewrites = rewrites;
        this.answer = answer;
        this.hits = hits;
        this.label = label;
        this.notes = notes;
    }

    public String rewritesJoined() { return String.join(" | ", rewrites); }
    public String hitsJoined() { return hits.stream().map(h -> h.source()+":"+h.path()).collect(Collectors.joining(" | ")); }
}
