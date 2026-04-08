package assignment.ragadv;

public record RetrievalHit(String source, String path, String snippet, double score) {
    public RetrievalHit withScore(double s) { return new RetrievalHit(source, path, snippet, s); }
}
