import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;

/**
 * Reading and writing files (input text, word lists, reports).
 * Uses java.io.File + Scanner, the same way as in the course material.
 */
public class FileHelper {

    /** Reads a whole text file. Line breaks are kept as '\n'. */
    public static String readText(String path) throws FileNotFoundException {
        StringBuilder text = new StringBuilder();
        try (Scanner scanner = new Scanner(new File(path), "UTF-8")) {
            boolean first = true;
            while (scanner.hasNextLine()) {
                if (!first) {
                    text.append('\n');
                }
                text.append(scanner.nextLine());
                first = false;
            }
        }
        return text.toString();
    }

    /**
     * Loads a word list: one word per line, lowercase, '#' starts a comment.
     * A missing file gives an empty set and a warning, so the program still runs.
     */
    public static Set<String> loadWordList(String path) {
        Set<String> words = new HashSet<>();
        File file = new File(path);
        if (!file.exists()) {
            System.out.println("Warning: word list not found: " + path);
            return words;
        }
        try (Scanner scanner = new Scanner(file, "UTF-8")) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine().trim().toLowerCase(Locale.ROOT);
                if (!line.isEmpty() && !line.startsWith("#")) {
                    words.add(line);
                }
            }
        } catch (FileNotFoundException e) {
            System.out.println("Warning: cannot read " + path);
        }
        return words;
    }

    /** Writes text to a file, replacing it if it exists. */
    public static void writeText(String path, String content) throws IOException {
        File file = new File(path);
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (FileWriter writer = new FileWriter(file, java.nio.charset.StandardCharsets.UTF_8)) {
            writer.write(content);
        }
    }

    /** File name without folders: "data/article.txt" -> "article.txt". */
    public static String fileName(String path) {
        return new File(path).getName();
    }
}
