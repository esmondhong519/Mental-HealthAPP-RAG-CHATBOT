package assignment.ragadv;

import java.util.List;

public record RagResult(List<String> rewrites, List<RetrievalHit> hits, String answer) {}
