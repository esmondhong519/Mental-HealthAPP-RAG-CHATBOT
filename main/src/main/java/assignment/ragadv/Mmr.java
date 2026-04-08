package assignment.ragadv;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

public class Mmr {
    public static List<RetrievalHit> diversify(List<RetrievalHit> candidates, double lambda, int limit,
                                               BiFunction<String,String,Integer> overlapFn) {
        List<RetrievalHit> selected = new ArrayList<>();
        List<RetrievalHit> remaining = new ArrayList<>(candidates);
        while (selected.size() < limit && !remaining.isEmpty()) {
            RetrievalHit best = null;
            double bestScore = -1e9;
            for (RetrievalHit r : remaining) {
                double relevance = r.score();
                double redundancy = 0.0;
                for (RetrievalHit s : selected) {
                    int ov = overlapFn.apply(r.snippet(), s.snippet());
                    redundancy = Math.max(redundancy, ov);
                }
                double mmr = lambda * relevance - (1.0 - lambda) * redundancy;
                if (mmr > bestScore) { bestScore = mmr; best = r; }
            }
            selected.add(best);
            remaining.remove(best);
        }
        return selected;
    }
}
