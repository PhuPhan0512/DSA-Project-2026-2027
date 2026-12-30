package editor;

import java.util.Arrays;
import java.util.concurrent.CancellationException;

final class TextSearch {
    record Result(int[] offsets, int scanned, long comparisons, long nanos, int queryLength) {
        int size() {
            return offsets.length;
        }

        int firstAtOrAfter(int offset) {
            int found = Arrays.binarySearch(offsets, offset);
            return found >= 0 ? found : -found - 1;
        }
    }

    private static final class Matcher {
        private final String query;
        private final int[] prefix;
        private int[] offsets = new int[16];
        private int matched;
        private int scanned;
        private int size;
        private long comparisons;

        private Matcher(String query) {
            this.query = query;
            prefix = prefixTable(query);
        }

        private void match(String source, int start, int count) {
            for (int i = start; i < start + count; i++) {
                if ((scanned & 4095) == 0 && Thread.currentThread().isInterrupted()) {
                    throw new CancellationException();
                }
                char unit = source.charAt(i);
                while (true) {
                    comparisons++;
                    if (unit == query.charAt(matched)) {
                        matched++;
                        break;
                    }
                    if (matched == 0) {
                        break;
                    }
                    matched = prefix[matched - 1];
                }
                scanned++;
                if (matched == query.length()) {
                    if (size == offsets.length) {
                        offsets = Arrays.copyOf(offsets, offsets.length * 2);
                    }
                    offsets[size++] = scanned - matched;
                    matched = prefix[matched - 1];
                }
            }
        }
    }

    static Result find(PieceBuffer.Snapshot snapshot, String query) {
        long began = System.nanoTime();
        if (query.isEmpty()) {
            return new Result(new int[0], 0, 0, 0, 0);
        }
        Matcher matcher = new Matcher(query);
        snapshot.scan(matcher::match);
        int[] offsets = Arrays.copyOf(matcher.offsets, matcher.size);
        return new Result(offsets, matcher.scanned, matcher.comparisons, System.nanoTime() - began, query.length());
    }

    private static int[] prefixTable(String query) {
        int[] prefix = new int[query.length()];
        for (int i = 1, matched = 0; i < query.length(); i++) {
            while (matched > 0 && query.charAt(i) != query.charAt(matched)) {
                matched = prefix[matched - 1];
            }
            if (query.charAt(i) == query.charAt(matched)) {
                matched++;
            }
            prefix[i] = matched;
        }
        return prefix;
    }
}
