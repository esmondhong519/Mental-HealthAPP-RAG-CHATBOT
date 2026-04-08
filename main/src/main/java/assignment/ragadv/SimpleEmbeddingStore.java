package assignment.ragadv;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SimpleEmbeddingStore {

    public static class Item {
        public final String source;
        public final String path;
        public final String text;
        public final float[] vector;
        public Item(String source, String path, String text, float[] vector) {
            this.source = source; this.path = path; this.text = text; this.vector = vector;
        }
    }

    private final List<Item> items = new ArrayList<>();

    public void add(Item it) { items.add(it); }

    public void clear() {
        items.clear();
    }

    public int size() {
        return items.size();
    }

    public List<Item> findRelevant(float[] queryVec, int topK) {
        record Scored(Item item, double score) {}
        return items.stream()
                .map(it -> new Scored(it, cosine(queryVec, it.vector)))
                .sorted(Comparator.comparingDouble(Scored::score).reversed())
                .limit(topK)
                .map(Scored::item)
                .toList();
    }

    private static double cosine(float[] a, float[] b) {
        double dot=0, na=0, nb=0;
        int n = Math.min(a.length, b.length);
        for (int i=0;i<n;i++){ dot += a[i]*b[i]; na += a[i]*a[i]; nb += b[i]*b[i]; }
        double denom = Math.sqrt(na)*Math.sqrt(nb);
        return denom==0?0:dot/denom;
    }
}
