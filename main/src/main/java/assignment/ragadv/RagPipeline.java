package assignment.ragadv;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.Tokenizer;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.model.openai.OpenAiTokenizer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;


public class RagPipeline {

    private java.io.File docsDir = new java.io.File("./data/docs");
    private java.io.File notesDir = new java.io.File("./data/notes");

    private final Properties cfg = new Properties();
    private final OpenAiChatModel chat;
    private final OpenAiEmbeddingModel embeddings;
    private final Tokenizer tokenizer;

    private final SimpleEmbeddingStore storeDocs = new SimpleEmbeddingStore();
    private final SimpleEmbeddingStore storeNotes = new SimpleEmbeddingStore();

    private final SimpleSegmenter segmenter = new SimpleSegmenter(800, 80);

    private final int topK;
    private final int maxPerSource;
    private final boolean rerankWithLlm;
    private final int rrfK;
    private final double mmrLambda;
    private final int mmrLimit;

    private final EvalStore evalStore = new EvalStore();

    public RagPipeline() {
        try { cfg.load(RagPipeline.class.getResourceAsStream("/application.properties")); }
        catch (IOException e) { throw new RuntimeException(e); }

        String OPENAI_API_KEY = "";

        chat = OpenAiChatModel.builder()
                .apiKey(OPENAI_API_KEY) // .apiKey(System.getenv("OPENAI_API_KEY"))
                .modelName(cfg.getProperty("llm.model","gpt-4o-mini"))
                .temperature(0.2)
                .build();

        embeddings = OpenAiEmbeddingModel.builder()
                .apiKey(OPENAI_API_KEY) // .apiKey(System.getenv("OPENAI_API_KEY"))
                .modelName(cfg.getProperty("embedding.model","text-embedding-3-small"))
                .build();

        tokenizer = new OpenAiTokenizer(cfg.getProperty("llm.model","gpt-4o-mini"));

        topK = Integer.parseInt(cfg.getProperty("retriever.topK","6"));
        maxPerSource = Integer.parseInt(cfg.getProperty("retriever.maxPerSource","4"));
        rerankWithLlm = Boolean.parseBoolean(cfg.getProperty("rerank.useLlm","false"));
        rrfK = Integer.parseInt(cfg.getProperty("rerank.rrf.k","60"));
        mmrLambda = Double.parseDouble(cfg.getProperty("mmr.lambda","0.5"));
        mmrLimit = Integer.parseInt(cfg.getProperty("mmr.limit","6"));
    }

    public void setDocsDir(java.io.File f) { this.docsDir = f; }
    public void setNotesDir(java.io.File f) { this.notesDir = f; }
    public EvalStore getEvalStore() { return evalStore; }

    public void indexAll() {
        indexDir(docsDir, storeDocs, "docs");
        indexDir(notesDir, storeNotes, "notes");
    }

    public void reindexAll() {
        storeDocs.clear();
        storeNotes.clear();
        indexAll();
    }

    private void indexDir(java.io.File dir, SimpleEmbeddingStore store, String label) {
        if (dir == null || !dir.exists()) return;

        try (var paths = Files.walk(dir.toPath())) {

            var files = paths
                    .filter(p -> !Files.isDirectory(p))
                    .filter(p -> {
                        String s = p.toString().toLowerCase();
                        return s.endsWith(".txt") || s.endsWith(".md") || s.endsWith(".pdf");
                    })
                    .map(Path::toFile)
                    .toList();

            for (java.io.File f : files) {
                String text = readFileAsText(f);
                if (text == null || text.isBlank()) continue;

                for (String chunk : segmenter.segment(text)) {
                    Embedding emb = embeddings.embed(chunk).content();
                    float[] vec = emb.vector();
                    store.add(new SimpleEmbeddingStore.Item(label, f.getPath(), chunk, vec));
                }
            }

        } catch (IOException ex) {
            throw new RuntimeException(ex);
        }
    }


    public RagResult run(String query) {
        List<String> rewrites = queryRewrite(query, 3);

        float[] qVec = embeddings.embed(query).content().vector();
        var hitsDocs = toHits("docs", storeDocs.findRelevant(qVec, topK)).stream().limit(maxPerSource).toList();
        var hitsNotes = toHits("notes", storeNotes.findRelevant(qVec, topK)).stream().limit(maxPerSource).toList();

        Map<String, List<RetrievalHit>> bySource = new LinkedHashMap<>();
        bySource.put("docs", hitsDocs);
        bySource.put("notes", hitsNotes);

        List<RetrievalHit> fused = rerankAndDiversify(bySource);
        String answer = answer(query, fused);
        return new RagResult(rewrites, fused, answer);
    }

    private List<RetrievalHit> toHits(String label, java.util.List<SimpleEmbeddingStore.Item> items) {
        List<RetrievalHit> out = new ArrayList<>();
        for (var it : items) out.add(new RetrievalHit(label, it.path, it.text, 0.0));
        return out;
    }

    private List<String> queryRewrite(String query, int n) {
        String prompt = """
Generate %d diverse, short sub-queries (one per line) that would help retrieve relevant context for: "%s"
Avoid numbering; return plain lines only.
""".formatted(n, query);
        String raw = chat.generate(prompt);
        return Arrays.stream(raw.split("\r?\n")).map(String::trim).filter(s -> !s.isEmpty()).limit(n).toList();
    }

    private List<RetrievalHit> rerankAndDiversify(Map<String, List<RetrievalHit>> bySource) {
        Map<RetrievalHit, Double> scores = new LinkedHashMap<>();
        for (List<RetrievalHit> list : bySource.values()) {
            for (int i=0;i<list.size();i++) {
                RetrievalHit h = list.get(i);
                double s = 1.0 / (rrfK + i + 1.0);
                scores.merge(h, s, Double::sum);
            }
        }
        List<RetrievalHit> fused = scores.entrySet().stream()
                .sorted((a,b)->Double.compare(b.getValue(), a.getValue()))
                .map(java.util.Map.Entry::getKey).limit(mmrLimit*2L).collect(Collectors.toList());

        if (rerankWithLlm) {
            for (int i=0;i<fused.size();i++) {
                var h = fused.get(i);
                String prompt = "Score 0..1 relevance for the passage to the user's question. Passage:\n---\n"
                        + h.snippet() + "\n---\nReturn only a number.";
                String out = chat.generate(prompt).trim();   //.content().text().trim();
                try { double v = Double.parseDouble(out); fused.set(i, h.withScore(v)); } catch (Exception ignored) {}
            }
            fused = fused.stream().sorted((a,b)->Double.compare(b.score(), a.score())).toList();
        }

        return Mmr.diversify(fused, mmrLambda, mmrLimit, TokenUtils::tokenOverlap);
    }

    private String readFileAsText(java.io.File f) {
        String name = f.getName().toLowerCase();

        try {
            if (name.endsWith(".txt") || name.endsWith(".md")) {
                return Files.readString(f.toPath(), StandardCharsets.UTF_8);
            }

            if (name.endsWith(".pdf")) {
                try (PDDocument doc = PDDocument.load(f)) {
                    PDFTextStripper stripper = new PDFTextStripper();
                    String text = stripper.getText(doc);

                    return text == null ? "" : text.replace("\r", "");
                }
            }

            return "";
        } catch (Exception e) {
            System.out.println("Failed to read file: " + f.getPath() + " reason: " + e.getMessage());
            return "";
        }
    }

    private String answer(String question, List<RetrievalHit> hits) {
        StringBuilder ctx = new StringBuilder();
        int i = 1;
        for (RetrievalHit h : hits) {
            ctx.append("[").append(i++).append("] Source=").append(h.source()).append(" Path=").append(h.path()).append("\n");
            ctx.append(h.snippet()).append("\n\n");
        }
        String prompt = """
You are a supportive academic wellbeing assistant focused on student stress and anxiety.

STRICT RULES (must follow):
- Use a calm, empathetic, non-judgmental tone.
- Answer ONLY using the CONTEXT.
- EVERY factual or practical suggestion MUST include at least one citation like [1], [2].
- If no citation is possible, say: "I’m unsure based on the provided materials."
- Do NOT diagnose or provide medical treatment.
- If the user expresses panic, feeling unsafe, or self-harm thoughts, gently encourage contacting campus counselling services, a trusted person, or local emergency support.

Citations must refer to the numbered sources in CONTEXT.

CONTEXT:
%s

QUESTION:
%s
""".formatted(ctx, question);
        return chat.generate(prompt);
    }
}
