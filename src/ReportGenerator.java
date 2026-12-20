import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the full text report (same layout as the sample analysis_report.txt). */
public class ReportGenerator {

    private static final int LABEL_WIDTH = 28;

    /** Runs every analysis on the text and returns the formatted report. */
    public static String generate(String text, String sourceName, WordLists lists) {
        List<TextAnalyzer.Token> tokens = TextAnalyzer.tokenize(text);
        List<String> words = TextAnalyzer.extractWords(tokens);
        List<String> numbers = TextAnalyzer.extractNumbers(tokens);
        int sentences = TextAnalyzer.splitSentences(text).size();
        int syllables = TextAnalyzer.totalSyllables(words);

        StringBuilder r = new StringBuilder();
        r.append("=== TEXT ANALYSIS REPORT ===\n\n");
        r.append("Source File: ").append(sourceName).append("\n\n");

        r.append("--- 1. STRUCTURAL METRICS ---\n");
        line(r, "Characters (with spaces):", String.valueOf(TextAnalyzer.countCharacters(text, true)));
        line(r, "Characters (no spaces):", String.valueOf(TextAnalyzer.countCharacters(text, false)));
        line(r, "Alphabetic Words:", String.valueOf(words.size()));
        line(r, "Numeric Tokens:", numbers.size() + (numbers.isEmpty() ? "" : " (" + joinLimited(numbers, 5) + ")"));
        line(r, "Sentences:", String.valueOf(sentences));
        double avgSentence = sentences == 0 ? 0 : (double) words.size() / sentences;
        line(r, "Avg. Sentence Length:", fmt(avgSentence) + " words");
        line(r, "Avg. Word Length:", fmt(TextAnalyzer.averageWordLength(words)) + " letters");
        line(r, "Longest Word:", describeWord(TextAnalyzer.findLongestWord(words)));
        line(r, "Shortest Word:", describeWord(TextAnalyzer.findShortestWord(words)));
        r.append('\n');

        r.append("--- 2. READABILITY & VOCABULARY ---\n");
        line(r, "Estimated Syllables:", String.valueOf(syllables));
        if (words.isEmpty() || sentences == 0) {
            line(r, "Flesch Reading Ease:", "N/A (no sentences)");
            line(r, "Flesch-Kincaid Grade:", "N/A");
        } else {
            double ease = TextAnalyzer.fleschReadingEase(words.size(), sentences, syllables);
            line(r, "Flesch Reading Ease:", fmt(ease) + " / 100 (" + TextAnalyzer.readabilityLabel(ease) + ")");
            line(r, "Flesch-Kincaid Grade:", fmt(TextAnalyzer.fleschKincaidGrade(words.size(), sentences, syllables)));
        }
        line(r, "Unique Words:", String.valueOf(TextAnalyzer.countUniqueWords(words)));
        line(r, "Vocabulary Richness (TTR):", fmt(TextAnalyzer.typeTokenRatio(words)) + "%");
        r.append('\n');

        r.append("--- 3. TOP KEYWORDS & PHRASES (EXCLUDING STOP-WORDS) ---\n");
        r.append("Top Words:    ").append(formatCounts(TextAnalyzer.topKeywords(words, lists.stopWords, 5), false)).append('\n');
        r.append("Top 2-Grams:  ").append(formatCounts(TextAnalyzer.topNGrams(tokens, 2, lists.stopWords, 5), true)).append('\n');
        r.append("Top 3-Grams:  ").append(formatCounts(TextAnalyzer.topNGrams(tokens, 3, lists.stopWords, 5), true)).append('\n');
        r.append('\n');

        r.append("--- 4. SENTIMENT & TONE ANALYSIS ---\n");
        List<TextAnalyzer.SentimentHit> hits = TextAnalyzer.findSentiment(tokens, lists.positive, lists.negative);
        r.append("Positive Signals: ").append(formatHits(hits, true)).append('\n');
        r.append("Negative Signals: ").append(formatHits(hits, false)).append('\n');
        int net = TextAnalyzer.netSentiment(hits);
        r.append("Net Sentiment Score: ").append(net > 0 ? "+" + net : String.valueOf(net))
                .append(" (").append(TextAnalyzer.sentimentLabel(net)).append(")\n");
        return r.toString();
    }

    /** One "label   value" line; values start in the same column. */
    static void line(StringBuilder r, String label, String value) {
        r.append(String.format(Locale.US, "%-" + LABEL_WIDTH + "s%s", label, value)).append('\n');
    }

    /** Two decimals with a dot, regardless of the computer's language. */
    static String fmt(double value) {
        return String.format(Locale.US, "%.2f", value);
    }

    static String describeWord(String word) {
        return word.isEmpty() ? "-" : word + " (" + TextAnalyzer.countLetters(word) + ")";
    }

    /** "a, b, c" — at most "limit" items, then ", ...". */
    static String joinLimited(List<String> items, int limit) {
        List<String> shown = new ArrayList<>(items.subList(0, Math.min(limit, items.size())));
        String joined = String.join(", ", shown);
        return items.size() > limit ? joined + ", ..." : joined;
    }

    /** plan (2), clear (2) — phrases are put in quotes. */
    static String formatCounts(List<Map.Entry<String, Integer>> entries, boolean quote) {
        if (entries.isEmpty()) {
            return "None";
        }
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Integer> e : entries) {
            String key = quote ? "\"" + e.getKey() + "\"" : e.getKey();
            parts.add(key + " (" + e.getValue() + ")");
        }
        return String.join(", ", parts);
    }

    /** "clear" (+1), "not worried" (+1, negated) */
    static String formatHits(List<TextAnalyzer.SentimentHit> hits, boolean positive) {
        List<String> parts = new ArrayList<>();
        for (TextAnalyzer.SentimentHit h : hits) {
            if ((h.score > 0) == positive) {
                String sign = h.score > 0 ? "+1" : "-1";
                parts.add("\"" + h.phrase + "\" (" + sign + (h.negated ? ", negated" : "") + ")");
            }
        }
        return parts.isEmpty() ? "None" : String.join(", ", parts);
    }
}
