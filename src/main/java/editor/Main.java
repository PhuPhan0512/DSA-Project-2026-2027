package editor;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import java.io.IOException;
import java.nio.file.Path;

public final class Main {
    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            SwingUtilities.invokeLater(() -> {
                setLookAndFeel();
                new EditorFrame().setVisible(true);
            });
        } else if (args.length == 1 && args[0].equals("--test")) {
            Verification.run();
        } else if (args.length <= 2 && args[0].equals("--benchmark")) {
            Benchmark.run(args.length == 2 ? Path.of(args[1]) : Path.of("benchmark.csv"));
        } else {
            System.err.println("Usage: java -jar responsive-text-editor.jar [--test | --benchmark [output.csv]]");
            System.exit(2);
        }
    }

    private static void setLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException ignored) {
        }
    }
}
