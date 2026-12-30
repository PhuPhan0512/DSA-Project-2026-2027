package editor;

import java.util.ArrayDeque;
import java.util.Deque;

final class EditorModel {
    record Caret(int dot, int mark) {
        static Caret at(int offset) {
            return new Caret(offset, offset);
        }
    }

    record Change(int offset, int removeLength, String insert, Caret caret) {
    }

    record Metrics(String operation, long nanos, int pieceVisits, int rebuiltNodes, int extractedUnits) {
    }

    private record Edit(int offset, String removed, String inserted, Caret before, Caret after) {
        long payloadUnits() {
            return (long) removed.length() + inserted.length();
        }
    }

    private final Deque<Edit> undo = new ArrayDeque<>();
    private final Deque<Edit> redo = new ArrayDeque<>();
    private final PieceBuffer buffer;
    private long historyUnits;
    private Metrics metrics = new Metrics("Ready", 0, 0, 0, 0);

    EditorModel(String original) {
        buffer = new PieceBuffer(original);
    }

    PieceBuffer.Snapshot snapshot() {
        return buffer.snapshot();
    }

    Change replace(int offset, int count, String inserted, Caret before) {
        Caret after = Caret.at(offset + inserted.length());
        Change change = new Change(offset, count, inserted, after);
        if (count == 0 && inserted.isEmpty()) {
            return change;
        }
        String operation = count == 0 ? "Insert" : inserted.isEmpty() ? "Delete" : "Replace";
        String removed = apply(change, operation, true).removed();
        Edit edit = new Edit(offset, removed, inserted, before, after);
        for (Edit undone : redo) {
            historyUnits -= undone.payloadUnits();
        }
        redo.clear();
        undo.push(edit);
        historyUnits += edit.payloadUnits();
        return change;
    }

    Change undo() {
        if (undo.isEmpty()) {
            return null;
        }
        Edit edit = undo.pop();
        Change change = new Change(edit.offset(), edit.inserted().length(), edit.removed(), edit.before());
        apply(change, "Undo", false);
        redo.push(edit);
        return change;
    }

    Change redo() {
        if (redo.isEmpty()) {
            return null;
        }
        Edit edit = redo.pop();
        Change change = new Change(edit.offset(), edit.removed().length(), edit.inserted(), edit.after());
        apply(change, "Redo", false);
        undo.push(edit);
        return change;
    }

    private PieceBuffer.EditWork apply(Change change, String operation, boolean captureRemoved) {
        long start = System.nanoTime();
        PieceBuffer.EditWork work = buffer.replace(change.offset(), change.removeLength(), change.insert(), captureRemoved);
        metrics = new Metrics(operation, System.nanoTime() - start, work.pieceVisits(), work.rebuiltNodes(),
                work.extractedUnits());
        return work;
    }

    int undoSize() {
        return undo.size();
    }

    int redoSize() {
        return redo.size();
    }

    long historyBytes() {
        return historyUnits * 2;
    }

    Metrics metrics() {
        return metrics;
    }
}
