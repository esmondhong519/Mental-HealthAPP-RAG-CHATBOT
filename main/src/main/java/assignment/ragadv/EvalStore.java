package assignment.ragadv;

import com.opencsv.CSVWriter;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class EvalStore {

    private final List<EvalRecord> rows = new ArrayList<>();
    private final Path evalDir = Path.of("./eval");

    public EvalStore() {
        try { Files.createDirectories(evalDir); } catch (IOException ignored) {}
    }

    public void add(EvalRecord r) { rows.add(r); }

    public void exportCsv() {
        File f = evalDir.resolve("eval.csv").toFile();
        boolean exists = f.exists();
        try (var writer = new CSVWriter(new FileWriter(f, true))) {
            if (!exists) {
                writer.writeNext(new String[]{"timestamp","query","rewrites","answer","hits","label","notes"});
            }
            for (EvalRecord r : rows) {
                writer.writeNext(new String[]{
                        r.ts.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        r.query,
                        r.rewritesJoined(),
                        r.answer.replaceAll("\s+"," ").trim(),
                        r.hitsJoined(),
                        r.label,
                        r.notes
                });
            }
            rows.clear();
        } catch (IOException e) { throw new RuntimeException(e); }
    }
}
