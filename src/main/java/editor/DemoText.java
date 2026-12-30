package editor;

final class DemoText {
    static final String SHORT = "alpha beta alpha";
    static final int LARGE_LENGTH = 100_000;

    static String large() {
        StringBuilder document = new StringBuilder(LARGE_LENGTH + 80);
        document.append("Responsive Text Editor Demo\n");
        for (int line = 1; document.length() < LARGE_LENGTH; line++) {
            document.append("Visit ").append(line).append(": alpha beta alpha. ");
            document.append("Campus library notes and editor experiments.\n");
        }
        return document.substring(0, LARGE_LENGTH);
    }
}
