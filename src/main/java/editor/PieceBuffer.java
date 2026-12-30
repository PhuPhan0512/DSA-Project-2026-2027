package editor;

import java.util.Random;
import java.util.function.Consumer;

final class PieceBuffer {
    private record Piece(String source, int start, int length) {
    }

    private static final class Node {
        private final Node left;
        private final Node right;
        private final Piece piece;
        private final long priority;
        private final int length;
        private final int count;

        private Node(Node left, Piece piece, Node right, long priority) {
            this.left = left;
            this.piece = piece;
            this.right = right;
            this.priority = priority;
            length = length(left) + piece.length() + length(right);
            count = (left == null ? 0 : left.count) + 1 + (right == null ? 0 : right.count);
        }
    }

    record Snapshot(Node root) {
        int length() {
            return PieceBuffer.length(root);
        }

        int pieces() {
            return root == null ? 0 : root.count;
        }

        String text() {
            return slice(0, length());
        }

        String slice(int offset, int count) {
            checkRange(offset, count, length());
            if (count == 0) {
                return "";
            }
            StringBuilder text = new StringBuilder(count);
            visit(root, offset, offset + count, p -> text.append(p.source(), p.start(), p.start() + p.length()));
            return text.toString();
        }

        void scan(ChunkReader reader) {
            visit(root, 0, length(), p -> reader.read(p.source(), p.start(), p.length()));
        }
    }

    interface ChunkReader {
        void read(String source, int offset, int length);
    }

    record EditWork(String removed, int pieceVisits, int rebuiltNodes, int extractedUnits) {
    }

    private record Split(Node before, Node after) {
    }

    private static final class Counter {
        int visits;
        int created;
    }

    private final Random priorities = new Random(707);
    private Node root;

    PieceBuffer(String original) {
        if (!original.isEmpty()) {
            root = new Node(null, new Piece(original, 0, original.length()), null, priorities.nextLong());
        }
    }

    Snapshot snapshot() {
        return new Snapshot(root);
    }

    EditWork replace(int offset, int count, String inserted, boolean captureRemoved) {
        checkRange(offset, count, length(root));
        if (count == 0 && inserted.isEmpty()) {
            return new EditWork("", 0, 0, 0);
        }
        Counter counter = new Counter();
        Split prefix = split(root, offset, counter);
        Split suffix = split(prefix.after(), count, counter);
        String removed = captureRemoved ? new Snapshot(suffix.before()).text() : "";
        Node middle = inserted.isEmpty() ? null : newNode(null, new Piece(inserted, 0, inserted.length()),
                null, priorities.nextLong(), counter);
        root = merge(merge(prefix.before(), middle, counter), suffix.after(), counter);
        return new EditWork(removed, counter.visits, counter.created, removed.length());
    }

    private Split split(Node node, int at, Counter counter) {
        if (at == 0) {
            return new Split(null, node);
        }
        if (at == length(node)) {
            return new Split(node, null);
        }
        counter.visits++;
        int leftLength = length(node.left);
        int end = leftLength + node.piece.length();
        if (at < leftLength) {
            Split split = split(node.left, at, counter);
            Node rest = newNode(null, node.piece, node.right, node.priority, counter);
            return new Split(split.before(), merge(split.after(), rest, counter));
        }
        if (at > end) {
            Split split = split(node.right, at - end, counter);
            Node first = newNode(node.left, node.piece, null, node.priority, counter);
            return new Split(merge(first, split.before(), counter), split.after());
        }
        if (at == leftLength) {
            return new Split(node.left, newNode(null, node.piece, node.right, node.priority, counter));
        }
        if (at == end) {
            return new Split(newNode(node.left, node.piece, null, node.priority, counter), node.right);
        }
        int taken = at - leftLength;
        Piece before = new Piece(node.piece.source(), node.piece.start(), taken);
        Piece after = new Piece(node.piece.source(), node.piece.start() + taken, node.piece.length() - taken);
        return new Split(merge(node.left, newNode(null, before, null, priorities.nextLong(), counter), counter),
                merge(newNode(null, after, null, priorities.nextLong(), counter), node.right, counter));
    }

    private static Node merge(Node left, Node right, Counter counter) {
        if (left == null || right == null) {
            return left == null ? right : left;
        }
        counter.visits++;
        if (left.priority >= right.priority) {
            return newNode(left.left, left.piece, merge(left.right, right, counter), left.priority, counter);
        }
        return newNode(merge(left, right.left, counter), right.piece, right.right, right.priority, counter);
    }

    private static Node newNode(Node left, Piece piece, Node right, long priority, Counter counter) {
        counter.created++;
        return new Node(left, piece, right, priority);
    }

    private static void visit(Node node, int from, int to, Consumer<Piece> output) {
        if (node == null || from >= to) {
            return;
        }
        int start = length(node.left);
        int end = start + node.piece.length();
        if (from < start) {
            visit(node.left, from, Math.min(start, to), output);
        }
        int lower = Math.max(from, start);
        int upper = Math.min(to, end);
        if (lower < upper) {
            output.accept(new Piece(node.piece.source(), node.piece.start() + lower - start, upper - lower));
        }
        if (to > end) {
            visit(node.right, Math.max(0, from - end), to - end, output);
        }
    }

    private static int length(Node node) {
        return node == null ? 0 : node.length;
    }

    private static void checkRange(int offset, int count, int length) {
        if (offset < 0 || count < 0 || offset > length || count > length - offset) {
            throw new IndexOutOfBoundsException("Invalid range " + offset + " + " + count + " for " + length);
        }
    }
}
