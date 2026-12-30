package editor;

import java.util.Arrays;
import java.util.Random;

final class Verification {
    private int checks;

    static void run() {
        Verification suite = new Verification();
        suite.catalogExample();
        suite.search();
        suite.randomEdits();
        System.out.println("Passed " + suite.checks + " checks.");
    }

    private void catalogExample() {
        EditorModel model = new EditorModel(DemoText.SHORT);
        EditorModel.Caret selection = new EditorModel.Caret(6, 10);
        PieceBuffer.Snapshot original = model.snapshot();
        var edited = model.replace(6, 4, "gamma", selection);
        require(model.snapshot().text().equals("alpha gamma alpha"), "Replace example");
        require(edited.caret().equals(EditorModel.Caret.at(11)), "Caret after replace");
        require(original.text().equals(DemoText.SHORT), "Original snapshot survived modification");
        require(model.undo().caret().equals(selection), "Undo restores backward selection");
        require(model.snapshot().text().equals(DemoText.SHORT), "Undo restores original text");
        require(Arrays.equals(TextSearch.find(model.snapshot(), "alpha").offsets(), new int[]{0, 11}),
                "Original alpha matches after undo");
        require(model.redo().caret().equals(EditorModel.Caret.at(11)), "Redo restores caret");
        require(model.snapshot().text().equals("alpha gamma alpha"), "Redo restores replacement");
        require(Arrays.equals(TextSearch.find(model.snapshot(), "alpha").offsets(), new int[]{0, 12}),
                "Updated alpha matches after redo");
        model.undo();
        model.replace(0, 0, "🌿 ", EditorModel.Caret.at(0));
        require(model.redo() == null, "Editing a branch clears redo");
        require(model.historyBytes() == 6, "History counts UTF-16 payload only");
        require(model.snapshot().text().startsWith("🌿 "), "Unicode insertion");
        model.undo();
        require(model.snapshot().text().equals(DemoText.SHORT), "Unicode undo");
        require(model.undo() == null, "Empty undo is safe");
    }

    private void search() {
        EditorModel model = new EditorModel("aaaa");
        model.replace(2, 0, "a", EditorModel.Caret.at(2));
        TextSearch.Result overlaps = TextSearch.find(model.snapshot(), "aaa");
        require(Arrays.equals(overlaps.offsets(), new int[]{0, 1, 2}), "Matches overlap across pieces");
        require(overlaps.scanned() == 5, "Search scans every unit once");
        require(overlaps.firstAtOrAfter(2) == 2 && overlaps.firstAtOrAfter(3) == 3, "Search next index");
        require(TextSearch.find(model.snapshot(), "").size() == 0, "Empty search is idle");
        require(TextSearch.find(model.snapshot(), "A").size() == 0, "Search is case-sensitive");
        require(TextSearch.find(new EditorModel("").snapshot(), "x").size() == 0, "Empty document search");
        require(new EditorModel(DemoText.large()).snapshot().length() == 100_000, "Demo document size");
    }

    private void randomEdits() {
        Random random = new Random(88);
        String seed = "beginning\nmiddle\nending";
        EditorModel core = new EditorModel(seed);
        StringBuilder ref = new StringBuilder(seed);
        int edits = 0;
        for (int i = 0; i < 2_500; i++) {
            int offset = random.nextInt(ref.length() + 1);
            int count = random.nextInt(Math.min(14, ref.length() - offset) + 1);
            String inserted = switch (random.nextInt(5)) {
                case 0 -> "";
                case 1 -> "\nalpha\n";
                case 2 -> "a".repeat(random.nextInt(16));
                case 3 -> "beta🌿";
                default -> " data ";
            };
            core.replace(offset, count, inserted, EditorModel.Caret.at(offset));
            ref.replace(offset, offset + count, inserted);
            require(core.snapshot().text().contentEquals(ref), "Random edit " + i);
            int lower = random.nextInt(ref.length() + 1);
            int upper = lower + random.nextInt(ref.length() - lower + 1);
            require(core.snapshot().slice(lower, upper - lower).equals(ref.substring(lower, upper)), "Random slice " + i);
            if (i % 17 == 0) {
                require(Arrays.equals(TextSearch.find(core.snapshot(), "aa").offsets(),
                        Benchmark.indexMatches(ref.toString(), "aa")), "Random search " + i);
            }
            if (count != 0 || !inserted.isEmpty()) {
                edits++;
            }
        }
        String finalText = ref.toString();
        for (int i = 0; i < edits; i++) {
            require(core.undo() != null, "Undo replay " + i);
        }
        require(core.snapshot().text().equals(seed) && core.undoSize() == 0, "Undo all");
        for (int i = 0; i < edits; i++) {
            require(core.redo() != null, "Redo replay " + i);
        }
        require(core.snapshot().text().equals(finalText) && core.redoSize() == 0, "Redo all");
    }

    private void require(boolean condition, String reason) {
        if (!condition) {
            throw new AssertionError(reason);
        }
        checks++;
    }
}
