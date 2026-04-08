package assignment.ragadv;

import java.util.HashSet;
import java.util.Set;

public class TokenUtils {
    public static int tokenOverlap(String a, String b) {
        Set<String> ta = toSet(a);
        Set<String> tb = toSet(b);
        ta.retainAll(tb);
        return ta.size();
    }
    private static Set<String> toSet(String s) {
        Set<String> set = new HashSet<>();
        for (String w : s.toLowerCase().replaceAll("[^a-z0-9 ]"," ").split("\s+")) {
            if (!w.isBlank()) set.add(w);
        }
        return set;
    }
}
