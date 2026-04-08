# DEMO SCRIPT 
### For Custom SimpleSegmenter + SimpleEmbeddingStore; RRF+MMR; JavaFX eval dashboard.
### Modified by Steve

## 0) Prereqs & Run

1. Install **JDK 21+** and **Maven 3.9+**.
2. Set your OpenAI key (for chat + embeddings):

    * macOS/Linux: `export OPENAI_API_KEY=sk-...`
    * Windows (PowerShell): `$env:OPENAI_API_KEY="sk-..."`
3. Unzip the project and run:

   ```bash
   mvn -q -DskipTests package
   mvn -q javafx:run
   ```
4. The app window “**RAG Plus (ALT) — JavaFX + LangChain4j**” opens.

## 1) Index some content (multi-source)

The ALT project ships with tiny samples, but let’s give it more to chew on.

* Drop a few `.txt` or `.md` files into:

    * `data/docs/` (e.g., “RAG pipelines”, “vector DBs”, “MMR examples”)
    * `data/notes/` (e.g., “meeting notes”, “how-to run demos”)
* In the app, click **(Re)Index**.
  This runs:

    * `SimpleSegmenter` (sentence/paragraph chunking, overlap)
    * `OpenAiEmbeddingModel` to embed chunks
    * `SimpleEmbeddingStore` to store vectors in memory

> Tip: Keep some **overlapping content** between `docs/` and `notes/` so you can see cross-source fusion in the “Retrieved” table.

## 2) Run a query & see Query Rewrite

1. In **Query** box, ask something grounded in your content, e.g.:

    * “What are the stages of a RAG pipeline?”
    * “How does MMR reduce redundancy in retrieval?”
2. Click **Run RAG**.
3. Open the **Rewrites** tab:

    * You’ll see **3 sub-queries** the model generated to broaden/clarify retrieval.

## 3) Inspect Multi-source Retrieval (embedding search)

1. Open the **Retrieved** tab:

    * Columns:

        * **Source**: shows `docs` or `notes` (which corpus the hit came from)
        * **Path**: which file
        * **Snippet**: the retrieved chunk text
        * **Score**: post-fusion score (see below)
2. Under the hood for each query:

    * Embedding search per source (docs + notes) using cosine similarity.
    * Top-K per source capped by `retriever.maxPerSource`.

> Try queries that should appear in **both** sources to see multi-source coverage.

## 4) See Re-ranking & Diversification (RRF + MMR)

* The pipeline performs:

    * **RRF (Reciprocal Rank Fusion)** across the two sources.
    * **MMR** (Maximal Marginal Relevance) to reduce redundancy among top hits.
* Effect you’ll notice:

    * Top items in the **Retrieved** table tend to be both relevant **and** non-duplicative.
    * The **Score** column reflects fused ordering (RRF) and optional LLM re-score (disabled by default).

## 5) Generate the grounded Answer (with citations)

1. Open the **Answer** tab.
2. You’ll see a synthesized answer that references retrieved snippets with bracketed indices like `[1]`, `[2]`, etc.
3. These indices correspond to the order of snippets passed into the answer prompt (pulled from the “Retrieved” list).

> If the app can’t find enough signal, it will (appropriately) say it’s unsure.

## 6) Evaluate answers & Export CSV

1. At the bottom of the window, set **Label** to:

    * **Correct**, **Partially correct**, or **Incorrect** (default: Unlabeled)
2. Add any **Notes / rationale**.
3. Click **Export CSV**.

    * Output is appended to `./eval/eval.csv` with:

        * timestamp, query, rewrites, answer (flattened), hits (file paths), label, notes
    * Use this to build a small eval set over time.

## 7) Toggle LLM reranking (optional)

If you want to include an **LLM-as-judge re-score** (slower, more compute):

1. Open `src/main/resources/application.properties`
2. Set:

   ```
   rerank.useLlm=true
   ```
3. Save & rerun the app.
   Now each top candidate gets an LLM relevance score (0..1) and the list is re-sorted before MMR diversification.

## 8) Useful property knobs (quick experiments)

Open `src/main/resources/application.properties` and tweak, then restart:

* **Models**

  ```
  llm.model=gpt-4o-mini
  embedding.model=text-embedding-3-small
  ```

  (Swap to other OpenAI models you have access to.)
* **Retriever & fusion**

  ```
  retriever.topK=6            # initial candidate pool per source
  retriever.maxPerSource=4    # cap per source for fairness
  rerank.rrf.k=60             # RRF smoothing constant (smaller -> stronger top bias)
  mmr.lambda=0.5              # higher favours relevance; lower favours diversity
  mmr.limit=6                 # final number of diversified hits
  ```
* **Paths**

  ```
  corpus.docs=./data/docs
  corpus.notes=./data/notes
  eval.dir=./eval
  ```

## 9) Mini “demo script” for live demo (5–7 minutes)

1. **(Re)Index** with default samples.
2. Ask: “What are the stages of a RAG pipeline?”
   → Show **Rewrites** → Show **Retrieved** (note both `docs` and `notes`) → Show **Answer**.
3. Change query to: “How does MMR reduce duplication in retrieval?”
   → Show different hits and a focused answer.
4. **Label** one result “Partially correct”, add a note, click **Export CSV**.
   → Open `eval/eval.csv` to verify the row.
5. Edit `application.properties` → `rerank.useLlm=true` → restart → rerun the same query.
   → Point out any reordering in **Retrieved**.
6. Drop a new `.md` into `data/notes/` with content that overlaps `data/docs/`.
   → **(Re)Index**, rerun a query; highlight **multi-source fusion** effect.

## 10) Troubleshooting

* **Blank answer or low-quality retrieval**

    * Add more/better `.txt`/`.md` in `data/docs` & `data/notes`, then **(Re)Index**.
    * Increase `retriever.topK` and/or `mmr.limit`.
* **Auth/401 errors** → ensure `OPENAI_API_KEY` is set in the same shell you run Maven from.
* **Slow** → leave `rerank.useLlm=false`; reduce `topK` and `mmr.limit`.

