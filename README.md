# Responsive Text Editor and Search Core

DSA Project A07 is a text editor built with Java 17 and Swing. It supports insertion, deletion, selection replacement, undo, redo, and text search.

![Editor displaying a sample document and the Live metrics panel](docs/editor-preview.png)

The editor displays line numbers and highlights the current line. The search bar shows the position of the selected match. The **Live metrics** panel reports document size, edit history, and the cost of recent edits and searches.

## Run the project

Install JDK 17 or later and open a terminal in the project root.

### PowerShell on Windows

```powershell
.\build.ps1 run
```

If PowerShell blocks the script, run it in a separate PowerShell process.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 run
```

Run `.\build.ps1 build` to create `build/responsive-text-editor.jar` using the JDK and PowerShell.

### Maven on Windows, macOS, and Linux

```sh
mvn package
java -jar target/responsive-text-editor.jar
```

In an IDE, select JDK 17 and run `editor.Main`.

## Editor controls

| Task | Controls |
|---|---|
| Edit text | Type at the caret, use Backspace or Delete, or select text and type to replace it. |
| Undo and redo | Use **Undo** and **Redo**, or press `Ctrl+Z` and `Ctrl+Y` on Windows. Undo restores the caret and selection direction. A new edit after Undo clears the redo history. |
| Find text | Type in **Find** or press `Ctrl+F`. Use **Find next**, Enter in the search field, or `F3` to move through matches and wrap to the beginning. Search updates after edits, is case-sensitive, and counts overlapping matches. The editor highlights up to 700 matches in the visible area at once. |
| Open and save | Use **Open**, **Save**, and **Save as** with UTF-8 text files. The editor prompts you to save unsaved changes before switching documents. |
| Load a sample | **Short demo** loads the assignment example. **100k demo** loads a document of 100,000 UTF-16 code units. Use **Start**, **Middle**, and **End** to move the caret to each region. |

## Four-minute demo

1. Click **Short demo** and enter `alpha` in **Find**. Use **Find next** to show the matches at offsets `0` and `11`. Copy `gamma`, select `beta`, and paste once with `Ctrl+V`. The text becomes `alpha gamma alpha` and the second match moves to offset `12`.
2. Click **Undo** to restore `alpha beta alpha` and the selection of `beta`. Click **Redo** to apply the replacement again. Undo once more and make a new edit to show that it clears the redo history.
3. Click **100k demo** and search for `alpha`. Use **Start**, **Middle**, and **End** to insert or delete a short passage in each region. Point to **Piece visits**, **Nodes built**, **Extracted units**, and the elapsed time. Click **Find next** after an edit to show the updated match position.
4. Open the benchmark CSV and compare p95 edit times at the start, middle, and end of the document. Point to the Undo, Redo, and Search rows. Explain how an edit rebuilds the affected tree nodes and how search scans the text to find every match.

## Tests and benchmark

```powershell
.\build.ps1 test
.\build.ps1 benchmark
```

These commands are equivalent to `java -jar <jar> --test` and `java -jar <jar> --benchmark build/benchmark.csv`. The test suite covers the `alpha beta alpha` example, backward selections, Unicode, matches across piece boundaries, randomized edits, and history restoration.

The benchmark replays 10,000 mixed edits on a document of 100,000 UTF-16 code units, then undoes and redoes all edits. It uses `StringBuilder` as a reference model. It checks document length and caret state after each operation, compares the full text every 100 operations and at the end of each pass, and validates 30 searches against `String.indexOf`. The CSV records operation counts, mean and p95 latency, piece visits, code units extracted for history, and history payload size. Timings cover the editor core and reference model outside the Swing rendering and update cycle.

## Project structure

| Path | Contents |
|---|---|
| `src/main/java/editor/` | Editing core, search, Swing UI, verification suite, and benchmark. |
| `docs/editor-preview.png` | Application screenshot. |
| `pom.xml`, `build.ps1` | Maven configuration and a Windows build script that uses the JDK directly. |

## Design and team responsibilities

| Team member | Responsibilities |
|---|---|
| Member 1 | `PieceBuffer` and `EditorModel`. Implement the piece table, implicit treap, and edit history. |
| Member 2 | `EditorFrame` and `SearchController`. Connect Swing controls to the editing core and handle files, navigation, and match highlighting. |
| Member 3 | `TextSearch`, `Verification`, and `Benchmark`. Implement KMP, validate results, and prepare the demo. |

The editor core uses Java UTF-16 offsets, which match Swing caret positions. Pieces reference immutable strings containing the original text or inserted text. The implicit treap splits and joins pieces during edits and rebuilds the affected nodes. Each history entry stores the deleted and inserted text along with the caret state. **History payload** counts two bytes per stored UTF-16 code unit. Actual heap usage also includes the JVM, tree nodes, Swing components, and history objects.

Search runs KMP in a background thread over the pieces in an immutable snapshot. The editor cancels or discards stale results when the query or document changes. The search panel reports the number of comparisons made during the scan.

The ignore rules exclude generated JARs, benchmark CSV files, and local IDE settings.
