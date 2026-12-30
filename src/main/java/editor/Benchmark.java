package editor;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.IntStream;

final class Benchmark {
    private enum Phase {
        START, MIDDLE, END, UNDO, REDO, SEARCH
    }

    private record ReferenceEdit(int offset, String removed, String inserted, EditorModel.Caret before) {
    }

    private static final class Series {
        private final List<Long> coreNanos = new ArrayList<>();
        private final List<Long> referenceNanos = new ArrayList<>();
        private long work;
        private long extracted;

        void record(long core, long reference, long visited, long copied) {
            coreNanos.add(core);
            referenceNanos.add(reference);
            work += visited;
            extracted += copied;
        }
    }

    static void run(Path output) throws IOException {
        replay(600);
        var report = replay(10_000);
        Path target = output.toAbsolutePath();
        Files.createDirectories(target.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(target)) {
            writer.write("phase,engine,operations,mean_ms,p95_ms,total_piece_visits,total_extracted_units,"
                    + "history_payload_bytes_after_replay");
            writer.newLine();
            for (var entry : report.series().entrySet()) {
                Phase phase = entry.getKey();
                Series series = entry.getValue();
                String core = phase == Phase.SEARCH ? "PIECE_KMP" : "PIECE_TABLE";
                String reference = phase == Phase.SEARCH ? "INDEX_OF" : "STRING_BUILDER";
                row(writer, phase, core, series.coreNanos, series.work, series.extracted, report.historyBytes());
                row(writer, phase, reference, series.referenceNanos, null, null, report.historyBytes());
            }
        }
        System.out.println("Verified 10,000 edits, 10,000 undos, 10,000 redos and 30 searches.");
        System.out.println("Initial document: " + DemoText.LARGE_LENGTH + " UTF-16 units.");
        System.out.println("History payload: " + report.historyBytes() + " bytes.");
        System.out.println("Benchmark CSV: " + target);
    }

    private record Report(EnumMap<Phase, Series> series, long historyBytes) {
    }

    private static Report replay(int edits) {
        String original = DemoText.large();
        EditorModel core = new EditorModel(original);
        StringBuilder reference = new StringBuilder(original);
        Deque<ReferenceEdit> undo = new ArrayDeque<>();
        Deque<ReferenceEdit> redo = new ArrayDeque<>();
        EnumMap<Phase, Series> series = new EnumMap<>(Phase.class);
        for (Phase phase : Phase.values()) {
            series.put(phase, new Series());
        }
        Random random = new Random(707);
        for (int i = 0; i < edits; i++) {
            int region = i % 3;
            int length = reference.length();
            int offset = switch (region) {
                case 0 -> random.nextInt(64);
                case 1 -> length / 2 + random.nextInt(64) - 32;
                default -> length - 1 - random.nextInt(64);
            };
            int operation = i / 3 % 3;
            int count = operation == 0 ? 0 : Math.min(1 + random.nextInt(12), length - offset);
            String insert = operation == 1 ? "" : (i % 11 == 0 ? "alpha" : "t" + random.nextInt(1000));
            EditorModel.Caret before = new EditorModel.Caret(offset + count, offset);
            long began = System.nanoTime();
            EditorModel.Change result = core.replace(offset, count, insert, before);
            long elapsedCore = System.nanoTime() - began;
            began = System.nanoTime();
            String removed = reference.substring(offset, offset + count);
            reference.replace(offset, offset + count, insert);
            if (!removed.isEmpty() || !insert.isEmpty()) {
                undo.push(new ReferenceEdit(offset, removed, insert, before));
            }
            long elapsedReference = System.nanoTime() - began;
            expect(EditorModel.Caret.at(offset + insert.length()).equals(result.caret()), "Edit caret mismatch");
            record(series.get(Phase.values()[region]), core, elapsedCore, elapsedReference);
            checkDocument(core, reference, i, edits);
        }
        int actualEdits = undo.size();
        expect(actualEdits == edits, "Benchmark must contain exactly " + edits + " effective edits");
        for (int i = 0; i < actualEdits; i++) {
            long began = System.nanoTime();
            EditorModel.Change result = core.undo();
            long elapsedCore = System.nanoTime() - began;
            began = System.nanoTime();
            ReferenceEdit edit = undo.pop();
            reference.replace(edit.offset(), edit.offset() + edit.inserted().length(), edit.removed());
            redo.push(edit);
            long elapsedReference = System.nanoTime() - began;
            expect(edit.before().equals(result.caret()), "Undo caret mismatch");
            record(series.get(Phase.UNDO), core, elapsedCore, elapsedReference);
            checkDocument(core, reference, i, actualEdits);
        }
        expect(core.snapshot().text().equals(original), "Undo did not restore original text");
        for (int i = 0; i < actualEdits; i++) {
            long began = System.nanoTime();
            EditorModel.Change result = core.redo();
            long elapsedCore = System.nanoTime() - began;
            began = System.nanoTime();
            ReferenceEdit edit = redo.pop();
            reference.replace(edit.offset(), edit.offset() + edit.removed().length(), edit.inserted());
            undo.push(edit);
            long elapsedReference = System.nanoTime() - began;
            expect(EditorModel.Caret.at(edit.offset() + edit.inserted().length()).equals(result.caret()),
                    "Redo caret mismatch");
            record(series.get(Phase.REDO), core, elapsedCore, elapsedReference);
            checkDocument(core, reference, i, actualEdits);
        }
        String flat = reference.toString();
        String[] queries = {"alpha", "beta alpha", "missing-pattern-707"};
        for (int i = 0; i < 30; i++) {
            String query = queries[i % queries.length];
            TextSearch.Result hits = TextSearch.find(core.snapshot(), query);
            long began = System.nanoTime();
            int[] expected = indexMatches(flat, query);
            long elapsedReference = System.nanoTime() - began;
            expect(Arrays.equals(hits.offsets(), expected), "Search mismatch: " + query);
            series.get(Phase.SEARCH).record(hits.nanos(), elapsedReference, 0, 0);
        }
        return new Report(series, core.historyBytes());
    }

    static int[] indexMatches(String text, String query) {
        if (query.isEmpty()) {
            return new int[0];
        }
        IntStream.Builder offsets = IntStream.builder();
        for (int index = text.indexOf(query); index >= 0; index = text.indexOf(query, index + 1)) {
            offsets.accept(index);
        }
        return offsets.build().toArray();
    }

    private static void checkDocument(EditorModel core, StringBuilder reference, int index, int total) {
        expect(core.snapshot().length() == reference.length(), "Length mismatch at operation " + index);
        if (index % 100 == 0 || index == total - 1) {
            expect(core.snapshot().text().contentEquals(reference), "Text mismatch at operation " + index);
        }
    }

    private static void record(Series series, EditorModel core, long coreNanos, long referenceNanos) {
        EditorModel.Metrics metrics = core.metrics();
        series.record(coreNanos, referenceNanos, metrics.pieceVisits(), metrics.extractedUnits());
    }

    private static void row(BufferedWriter writer, Phase phase, String engine, List<Long> samples,
                            Long work, Long extracted, long history) throws IOException {
        long[] sorted = samples.stream().mapToLong(Long::longValue).sorted().toArray();
        double mean = Arrays.stream(sorted).average().orElseThrow() / 1_000_000.0;
        double p95 = sorted[(int) Math.ceil(sorted.length * 0.95) - 1] / 1_000_000.0;
        writer.write(String.format(Locale.ROOT, "%s,%s,%d,%.6f,%.6f,%s,%s,%d%n",
                phase, engine, sorted.length, mean, p95, work == null ? "" : work,
                extracted == null ? "" : extracted, history));
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
