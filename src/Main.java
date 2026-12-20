import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Scanner;

/**
 * Text Analyzer — console program with a menu.
 *
 * Run:
 *   java -cp out Main                      (interactive menu)
 *   java -cp out Main input.txt report.txt (writes the full report and exits)
 */
public class Main {

    private static final String DATA_FOLDER = "data";
    private static final Scanner IN = new Scanner(System.in);

    private static String text = "";
    private static String sourcePath = "";
    private static WordLists lists;

    public static void main(String[] args) {
        lists = WordLists.load(DATA_FOLDER);

        if (args.length >= 1) {
            runBatch(args[0], args.length >= 2 ? args[1] : "analysis_report.txt");
            return;
        }

        System.out.println("=== TEXT ANALYZER ===");
        while (!loadFile(askLine("Enter the path to a text file (e.g. data/article_input.txt): "))) {
            System.out.println("Please try again.");
        }
        runMenu();
    }

    /** Non-interactive mode: analyze one file and save the report. */
    static void runBatch(String inputPath, String outputPath) {
        try {
            String content = FileHelper.readText(inputPath);
            String report = ReportGenerator.generate(content, FileHelper.fileName(inputPath), lists);
            FileHelper.writeText(outputPath, report);
            System.out.println(report);
            System.out.println("Report saved to " + outputPath);
        } catch (FileNotFoundException e) {
            System.out.println("Error: file not found: " + inputPath);
        } catch (IOException e) {
            System.out.println("Error: cannot write " + outputPath + ": " + e.getMessage());
        }
    }

    /** Reads the file into memory. Returns false if it cannot be read. */
    static boolean loadFile(String path) {
        try {
            text = FileHelper.readText(path);
            sourcePath = path;
            System.out.println("Loaded " + FileHelper.fileName(path) + " (" + text.length() + " characters).");
            if (text.trim().isEmpty()) {
                System.out.println("Note: the file is empty — all counts will be 0.");
            }
            return true;
        } catch (FileNotFoundException e) {
            System.out.println("Error: file not found: " + path);
            return false;
        }
    }

    static void printMenu() {
        System.out.println();
        System.out.println("---------- MENU (" + FileHelper.fileName(sourcePath) + ") ----------");
        System.out.println(" 1. Total word count");
        System.out.println(" 2. Unique word count");
        System.out.println(" 3. Average word length");
        System.out.println(" 4. Sentence count");
        System.out.println(" 5. Most frequent words");
        System.out.println(" 6. Longest word");
        System.out.println(" 7. Shortest word");
        System.out.println(" 8. Custom: word-length histogram & reading time");
        System.out.println(" 9. Readability (syllables, Flesch, Flesch-Kincaid)");
        System.out.println("10. Repeated phrases (2-grams and 3-grams)");
        System.out.println("11. Sentiment analysis (negation-aware)");
        System.out.println("12. Keyword in context (KWIC) search");
        System.out.println("13. Show sentences");
        System.out.println("14. Full report (save to file)");
        System.out.println("15. Open another file");
        System.out.println(" 0. Exit");
    }

    static void runMenu() {
        while (true) {
            printMenu();
            String choice = askLine("Choose an option: ");
            List<TextAnalyzer.Token> tokens = TextAnalyzer.tokenize(text);
            List<String> words = TextAnalyzer.extractWords(tokens);

            switch (choice) {
                case "1": System.out.println("Total words: " + words.size()); break;
                case "2": System.out.println("Unique words: " + TextAnalyzer.countUniqueWords(words)); break;
                case "3": System.out.printf(Locale.US, "Average word length: %.2f letters%n", TextAnalyzer.averageWordLength(words)); break;
                case "4": System.out.println("Sentences: " + TextAnalyzer.splitSentences(text).size()); break;
                case "5": showMostFrequent(words); break;
                case "6": System.out.println("Longest word: " + ReportGenerator.describeWord(TextAnalyzer.findLongestWord(words))); break;
                case "7": System.out.println("Shortest word: " + ReportGenerator.describeWord(TextAnalyzer.findShortestWord(words))); break;
                case "8": showHistogram(words); break;
                case "9": showReadability(words); break;
                case "10": showNGrams(tokens); break;
                case "11": showSentiment(tokens); break;
                case "12": showKwic(tokens); break;
                case "13": showSentences(); break;
                case "14": saveReport(); break;
                case "15": loadFile(askLine("New file path: ")); break;
                case "0": System.out.println("Goodbye!"); return;
                default: System.out.println("Unknown option, enter a number from the menu.");
            }
        }
    }

    static void showMostFrequent(List<String> words) {
        int n = askInt("How many words to show? ", 10);
        List<Map.Entry<String, Integer>> top = TextAnalyzer.topKeywords(words, lists.stopWords, n);
        if (top.isEmpty()) {
            System.out.println("No meaningful words found.");
            return;
        }
        System.out.println("Most frequent words (stop-words excluded):");
        int rank = 1;
        for (Map.Entry<String, Integer> e : top) {
            System.out.printf("%3d. %-20s %d%n", rank++, e.getKey(), e.getValue());
        }
    }

    /** Custom option: ASCII bar chart of word lengths + reading time. */
    static void showHistogram(List<String> words) {
        int[] buckets = TextAnalyzer.wordLengthDistribution(words);
        int max = 1;
        for (int b : buckets) max = Math.max(max, b);
        System.out.println("Word-length distribution:");
        for (int len = 1; len < buckets.length; len++) {
            if (buckets[len] == 0) continue;
            int bar = (int) Math.round(30.0 * buckets[len] / max);
            String label = len == 12 ? "12+" : String.valueOf(len);
            System.out.printf("%4s letters | %-30s %d%n", label, "#".repeat(Math.max(1, bar)), buckets[len]);
        }
        int seconds = TextAnalyzer.readingTimeSeconds(words.size());
        System.out.printf("Estimated reading time: %d min %d sec (200 words/min)%n", seconds / 60, seconds % 60);
    }

    static void showReadability(List<String> words) {
        int sentences = TextAnalyzer.splitSentences(text).size();
        int syllables = TextAnalyzer.totalSyllables(words);
        System.out.println("Syllables: " + syllables);
        if (words.isEmpty() || sentences == 0) {
            System.out.println("Readability: N/A (no sentences)");
            return;
        }
        double ease = TextAnalyzer.fleschReadingEase(words.size(), sentences, syllables);
        System.out.printf(Locale.US, "Flesch Reading Ease: %.2f / 100 (%s)%n", ease, TextAnalyzer.readabilityLabel(ease));
        System.out.printf(Locale.US, "Flesch-Kincaid Grade: %.2f%n", TextAnalyzer.fleschKincaidGrade(words.size(), sentences, syllables));
        System.out.printf(Locale.US, "Vocabulary richness (TTR): %.2f%%%n", TextAnalyzer.typeTokenRatio(words));
    }

    static void showNGrams(List<TextAnalyzer.Token> tokens) {
        System.out.println("Top 2-grams: " + ReportGenerator.formatCounts(TextAnalyzer.topNGrams(tokens, 2, lists.stopWords, 10), true));
        System.out.println("Top 3-grams: " + ReportGenerator.formatCounts(TextAnalyzer.topNGrams(tokens, 3, lists.stopWords, 10), true));
    }

    static void showSentiment(List<TextAnalyzer.Token> tokens) {
        List<TextAnalyzer.SentimentHit> hits = TextAnalyzer.findSentiment(tokens, lists.positive, lists.negative);
        System.out.println("Positive: " + ReportGenerator.formatHits(hits, true));
        System.out.println("Negative: " + ReportGenerator.formatHits(hits, false));
        int net = TextAnalyzer.netSentiment(hits);
        System.out.println("Net score: " + (net > 0 ? "+" : "") + net + " (" + TextAnalyzer.sentimentLabel(net) + ")");
    }

    static void showKwic(List<TextAnalyzer.Token> tokens) {
        String target = askLine("Word to search: ");
        int window = askInt("Words of context on each side? ", 3);
        List<String> lines = TextAnalyzer.keywordInContext(tokens, target, window);
        if (lines.isEmpty()) {
            System.out.println("\"" + target + "\" was not found.");
            return;
        }
        System.out.println(lines.size() + " occurrence(s):");
        for (String line : lines) {
            System.out.println("  " + line);
        }
    }

    static void showSentences() {
        List<String> sentences = TextAnalyzer.splitSentences(text);
        for (int i = 0; i < sentences.size(); i++) {
            System.out.println((i + 1) + ") " + sentences.get(i));
        }
        if (sentences.isEmpty()) {
            System.out.println("No sentences.");
        }
    }

    static void saveReport() {
        String report = ReportGenerator.generate(text, FileHelper.fileName(sourcePath), lists);
        System.out.println(report);
        String out = askLine("Save as (Enter = analysis_report.txt): ");
        if (out.isEmpty()) {
            out = "analysis_report.txt";
        }
        try {
            FileHelper.writeText(out, report);
            System.out.println("Report saved to " + out);
        } catch (IOException e) {
            System.out.println("Error: cannot write file: " + e.getMessage());
        }
    }

    static String askLine(String prompt) {
        System.out.print(prompt);
        return IN.hasNextLine() ? IN.nextLine().trim() : "0";
    }

    /** Reads a positive number; Enter or bad input gives the default value. */
    static int askInt(String prompt, int defaultValue) {
        String s = askLine(prompt + "[" + defaultValue + "] ");
        try {
            int v = Integer.parseInt(s);
            return v > 0 ? v : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
