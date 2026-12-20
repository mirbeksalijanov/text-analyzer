import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * All text-processing algorithms of the project.
 * Every method is static and works only with its arguments (no hidden state),
 * so each one can be explained and tested separately.
 */
public class TextAnalyzer {

    /** Titles: always followed by a name, so their dot never ends a sentence ("Dr. Smith"). */
    private static final Set<String> TITLES = new HashSet<>(Arrays.asList(
            "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "vs", "fig", "approx"));

    /**
     * Other abbreviations: their dot ends a sentence only if the next word
     * starts with a capital letter ("... plans, etc. The meeting ...").
     */
    private static final Set<String> ABBREVIATIONS = new HashSet<>(Arrays.asList(
            "etc", "inc", "ltd", "co", "e.g", "i.e", "u.s", "u.k", "a.m", "p.m",
            "jan", "feb", "mar", "apr", "jun", "jul", "aug", "sep", "sept", "oct", "nov", "dec"));

    /** Words that flip the polarity of a sentiment word that follows them. */
    private static final Set<String> NEGATIONS = new HashSet<>(Arrays.asList(
            "not", "never", "no", "hardly", "nor", "neither", "without", "barely"));

    /** How many words before a sentiment word are checked for a negation. */
    public static final int NEGATION_WINDOW = 2;

    /**
     * One token of the text: a word or a number.
     * Tokens are kept in reading order together with the index of their sentence.
     */
    public static class Token {
        public final String text;      // the token exactly as written (dots of abbreviations removed)
        public final boolean numeric;  // true for 2.5, 1,000, 42 ...
        public final int sentence;     // index of the sentence the token belongs to

        public Token(String text, boolean numeric, int sentence) {
            this.text = text;
            this.numeric = numeric;
            this.sentence = sentence;
        }

        public String lower() {
            return text.toLowerCase(Locale.ROOT);
        }
    }

    /** A sentiment word found in the text, possibly negated. */
    public static class SentimentHit {
        public final String phrase;    // e.g. "clear" or "not worried"
        public final int score;        // +1 or -1 after negation is applied
        public final boolean negated;

        public SentimentHit(String phrase, int score, boolean negated) {
            this.phrase = phrase;
            this.score = score;
            this.negated = negated;
        }
    }

    // Token pattern, tried left to right:
    //  1) numbers: 42, 2.5, 1,000.75
    //  2) dotted abbreviations: U.S., e.g., i.e.
    //  3) words with inner apostrophes or hyphens: don't, well-known
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)*)"
                    + "|([A-Za-z](?:\\.[A-Za-z])+\\.?)"
                    + "|([A-Za-z]+(?:['\u2019\\-][A-Za-z]+)*)");

    // ============================================================
    // 1. SENTENCE SEGMENTATION
    // ============================================================

    /**
     * Splits text into sentences at '.', '!' and '?'.
     * Does not split on abbreviations (Dr., e.g., U.S.), decimals (2.5) or ellipses (...).
     */
    public static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int n = text.length();

        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            current.append(c);

            if (c != '.' && c != '!' && c != '?') {
                continue;
            }
            // Ellipsis "...": never a sentence boundary
            if (c == '.' && isEllipsisAt(text, i)) {
                while (i + 1 < n && text.charAt(i + 1) == '.') {
                    current.append('.');
                    i++;
                }
                continue;
            }
            if (c == '.' && isDecimalPoint(text, i)) {
                continue;
            }
            // inner dot of "a.m." / "U.S." — a letter follows immediately
            if (c == '.' && i + 1 < n && Character.isLetter(text.charAt(i + 1))) {
                continue;
            }
            if (c == '.' && isAbbreviationBefore(text, i)) {
                continue;
            }
            // Group runs like "?!" or "!!!" into one boundary
            while (i + 1 < n && (text.charAt(i + 1) == '!' || text.charAt(i + 1) == '?')) {
                current.append(text.charAt(++i));
            }
            // Closing quotes/brackets stay with the sentence they close
            while (i + 1 < n && "\"')]\u201D\u2019".indexOf(text.charAt(i + 1)) >= 0) {
                current.append(text.charAt(++i));
            }
            addSentence(sentences, current);
        }
        addSentence(sentences, current);
        return sentences;
    }

    /** Adds the collected sentence if it contains at least one letter or digit. */
    private static void addSentence(List<String> sentences, StringBuilder current) {
        String s = current.toString().trim();
        if (s.matches("(?s).*[A-Za-z0-9].*")) {
            sentences.add(s);
        }
        current.setLength(0);
    }

    /** True if the dot at position i is part of "..." (two or more dots in a row). */
    static boolean isEllipsisAt(String text, int i) {
        boolean dotAfter = i + 1 < text.length() && text.charAt(i + 1) == '.';
        boolean dotBefore = i > 0 && text.charAt(i - 1) == '.';
        return dotAfter || dotBefore;
    }

    /** True if the dot at position i sits between two digits, as in 2.5. */
    static boolean isDecimalPoint(String text, int i) {
        return i > 0 && i + 1 < text.length()
                && Character.isDigit(text.charAt(i - 1))
                && Character.isDigit(text.charAt(i + 1));
    }

    /**
     * True if the dot at position i belongs to an abbreviation and does NOT end the sentence:
     * a title (Dr.), an initial (J.), or another abbreviation followed by a lowercase word (e.g. budgets).
     */
    static boolean isAbbreviationBefore(String text, int i) {
        int start = i;
        // walk back over letters and inner dots: "e.g" / "U.S" / "Dr"
        while (start > 0 && (Character.isLetter(text.charAt(start - 1)) || text.charAt(start - 1) == '.')) {
            start--;
        }
        String word = text.substring(start, i).toLowerCase(Locale.ROOT);
        if (word.startsWith(".")) {
            word = word.substring(1);
        }
        if (word.isEmpty()) {
            return false;
        }
        // a single capital letter like "J." in "J. Smith" is an initial
        boolean initial = word.length() == 1 && Character.isUpperCase(text.charAt(i - 1));
        if (TITLES.contains(word) || initial) {
            return true;
        }
        return ABBREVIATIONS.contains(word) && !nextWordIsCapitalized(text, i);
    }

    /** True if the first letter after position i (skipping spaces) is uppercase. */
    static boolean nextWordIsCapitalized(String text, int i) {
        for (int k = i + 1; k < text.length(); k++) {
            char c = text.charAt(k);
            if (Character.isLetter(c)) {
                return Character.isUpperCase(c);
            }
            if (!Character.isWhitespace(c) && "\"'(\u201C".indexOf(c) < 0) {
                return false;
            }
        }
        return true; // end of text: the abbreviation closes the last sentence
    }

    // ============================================================
    // 2. TOKENIZATION
    // ============================================================

    /** Splits text into word and number tokens, remembering the sentence of every token. */
    public static List<Token> tokenize(String text) {
        List<Token> tokens = new ArrayList<>();
        List<String> sentences = splitSentences(text);
        for (int s = 0; s < sentences.size(); s++) {
            Matcher m = TOKEN_PATTERN.matcher(sentences.get(s));
            while (m.find()) {
                if (m.group(1) != null) {
                    tokens.add(new Token(m.group(1), true, s));
                } else {
                    String word = (m.group(2) != null ? m.group(2) : m.group(3)).replace(".", "");
                    tokens.add(new Token(word.replace('\u2019', '\''), false, s));
                }
            }
        }
        return tokens;
    }

    /** Only the alphabetic words, in reading order. */
    public static List<String> extractWords(List<Token> tokens) {
        List<String> words = new ArrayList<>();
        for (Token t : tokens) {
            if (!t.numeric) {
                words.add(t.text);
            }
        }
        return words;
    }

    /** Only the numeric tokens (2.5, 1,000 ...), in reading order. */
    public static List<String> extractNumbers(List<Token> tokens) {
        List<String> numbers = new ArrayList<>();
        for (Token t : tokens) {
            if (t.numeric) {
                numbers.add(t.text);
            }
        }
        return numbers;
    }

    // ============================================================
    // 3. BASIC COUNTS (menu options 1-7)
    // ============================================================

    public static int countCharacters(String text, boolean withSpaces) {
        if (withSpaces) {
            return text.length();
        }
        return text.replaceAll("\\s", "").length();
    }

    /** Number of distinct word spellings (case-sensitive, as in the sample report). */
    public static int countUniqueWords(List<String> words) {
        return new HashSet<>(words).size();
    }

    /** Average number of letters per word. */
    public static double averageWordLength(List<String> words) {
        if (words.isEmpty()) {
            return 0;
        }
        int letters = 0;
        for (String w : words) {
            letters += countLetters(w);
        }
        return (double) letters / words.size();
    }

    /** Letters only: apostrophes and hyphens are not counted. */
    static int countLetters(String word) {
        int count = 0;
        for (char c : word.toCharArray()) {
            if (Character.isLetter(c)) {
                count++;
            }
        }
        return count;
    }

    /** Longest word (first one wins a tie). Returns "" for an empty list. */
    public static String findLongestWord(List<String> words) {
        String best = "";
        for (String w : words) {
            if (countLetters(w) > countLetters(best)) {
                best = w;
            }
        }
        return best;
    }

    /** Shortest word (first one wins a tie). Returns "" for an empty list. */
    public static String findShortestWord(List<String> words) {
        String best = "";
        for (String w : words) {
            if (best.isEmpty() || countLetters(w) < countLetters(best)) {
                best = w;
            }
        }
        return best;
    }

    // ============================================================
    // 4. SYLLABLES AND READABILITY
    // ============================================================

    /**
     * Heuristic syllable count:
     * vowel groups (a e i o u y) minus a silent final -e (but not -le),
     * minus a silent final -ed, at least 1.
     */
    public static int countSyllables(String word) {
        String w = word.toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        if (w.isEmpty()) {
            return 0;
        }
        int groups = 0;
        boolean previousVowel = false;
        for (char c : w.toCharArray()) {
            boolean vowel = "aeiouy".indexOf(c) >= 0;
            if (vowel && !previousVowel) {
                groups++;
            }
            previousVowel = vowel;
        }
        if (w.endsWith("e") && !w.endsWith("le")) {
            groups--;
        }
        if (hasSilentEd(w)) {
            groups--;
        }
        return Math.max(1, groups);
    }

    /**
     * Silent "-ed": jumped (1), reviewed (2) — but not wanted/needed (t, d before "ed")
     * and not worried/played, where the "e" is already part of a vowel group.
     */
    static boolean hasSilentEd(String w) {
        if (w.length() <= 3 || !w.endsWith("ed")) {
            return false;
        }
        char before = w.charAt(w.length() - 3);
        return "aeiouy".indexOf(before) < 0 && before != 't' && before != 'd';
    }

    public static int totalSyllables(List<String> words) {
        int sum = 0;
        for (String w : words) {
            sum += countSyllables(w);
        }
        return sum;
    }

    /** Flesch Reading Ease = 206.835 - 1.015*(words/sentences) - 84.6*(syllables/words). */
    public static double fleschReadingEase(int words, int sentences, int syllables) {
        if (words == 0 || sentences == 0) {
            return 0;
        }
        return 206.835 - 1.015 * ((double) words / sentences) - 84.6 * ((double) syllables / words);
    }

    /** Flesch-Kincaid Grade = 0.39*(words/sentences) + 11.8*(syllables/words) - 15.59. */
    public static double fleschKincaidGrade(int words, int sentences, int syllables) {
        if (words == 0 || sentences == 0) {
            return 0;
        }
        return 0.39 * ((double) words / sentences) + 11.8 * ((double) syllables / words) - 15.59;
    }

    /** Human-readable difficulty for a Flesch Reading Ease score. */
    public static String readabilityLabel(double score) {
        if (score >= 90) return "Very Easy";
        if (score >= 80) return "Easy";
        if (score >= 70) return "Fairly Easy";
        if (score >= 60) return "Standard";
        if (score >= 50) return "Fairly Difficult";
        if (score >= 30) return "Difficult";
        return "Very Confusing";
    }

    /** Type-Token Ratio = unique words / total words * 100%. */
    public static double typeTokenRatio(List<String> words) {
        if (words.isEmpty()) {
            return 0;
        }
        return 100.0 * countUniqueWords(words) / words.size();
    }

    // ============================================================
    // 5. KEYWORDS AND N-GRAMS
    // ============================================================

    /**
     * Word frequencies (lowercase) without stop-words, sorted by count (desc),
     * ties keep the order of first appearance.
     */
    public static List<Map.Entry<String, Integer>> topKeywords(List<String> words, Set<String> stopWords, int limit) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String w : words) {
            String key = w.toLowerCase(Locale.ROOT);
            if (key.length() < 2 || stopWords.contains(key)) {
                continue;
            }
            counts.merge(key, 1, Integer::sum);
        }
        return sortByCount(counts, limit, 1);
    }

    /**
     * Repeated n-word phrases (n = 2 or 3) inside sentences.
     * A phrase made only of stop-words ("of the") is skipped.
     */
    public static List<Map.Entry<String, Integer>> topNGrams(List<Token> tokens, int n, Set<String> stopWords, int limit) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        List<Token> words = new ArrayList<>();
        for (Token t : tokens) {
            if (!t.numeric) {
                words.add(t);
            }
        }
        for (int i = 0; i + n <= words.size(); i++) {
            // the phrase must not cross a sentence boundary
            if (words.get(i).sentence != words.get(i + n - 1).sentence) {
                continue;
            }
            StringBuilder phrase = new StringBuilder();
            boolean allStop = true;
            for (int j = i; j < i + n; j++) {
                String w = words.get(j).lower();
                if (!stopWords.contains(w)) {
                    allStop = false;
                }
                if (phrase.length() > 0) {
                    phrase.append(' ');
                }
                phrase.append(w);
            }
            if (!allStop) {
                counts.merge(phrase.toString(), 1, Integer::sum);
            }
        }
        return sortByCount(counts, limit, 2); // "repeated" = at least 2 times
    }

    /** Sorts map entries by value (desc), keeps insertion order for ties, drops entries below minCount. */
    static List<Map.Entry<String, Integer>> sortByCount(Map<String, Integer> counts, int limit, int minCount) {
        List<Map.Entry<String, Integer>> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() >= minCount) {
                list.add(e);
            }
        }
        // stable sort: equal counts keep the order of first appearance
        Collections.sort(list, (a, b) -> b.getValue() - a.getValue());
        return list.subList(0, Math.min(limit, list.size()));
    }

    // ============================================================
    // 6. NEGATION-AWARE SENTIMENT
    // ============================================================

    /**
     * Finds positive and negative words. If a negation word appears up to
     * NEGATION_WINDOW words before a sentiment word in the same sentence,
     * the polarity is flipped ("not worried" becomes positive).
     */
    public static List<SentimentHit> findSentiment(List<Token> tokens, Set<String> positive, Set<String> negative) {
        List<SentimentHit> hits = new ArrayList<>();
        List<Token> words = new ArrayList<>();
        for (Token t : tokens) {
            if (!t.numeric) {
                words.add(t);
            }
        }
        for (int i = 0; i < words.size(); i++) {
            String w = words.get(i).lower();
            int polarity = positive.contains(w) ? 1 : negative.contains(w) ? -1 : 0;
            if (polarity == 0) {
                continue;
            }
            int negationIndex = findNegationBefore(words, i);
            if (negationIndex >= 0) {
                hits.add(new SentimentHit(words.get(negationIndex).lower() + " " + w, -polarity, true));
            } else {
                hits.add(new SentimentHit(w, polarity, false));
            }
        }
        return hits;
    }

    /** Index of a negation word within the look-behind window, or -1. */
    static int findNegationBefore(List<Token> words, int index) {
        for (int k = index - 1; k >= Math.max(0, index - NEGATION_WINDOW); k--) {
            if (words.get(k).sentence != words.get(index).sentence) {
                break; // never look into the previous sentence
            }
            if (isNegation(words.get(k).lower())) {
                return k;
            }
        }
        return -1;
    }

    /** "not", "never", "no", "hardly" ... and contractions like "don't", "isn't". */
    static boolean isNegation(String word) {
        return NEGATIONS.contains(word) || word.endsWith("n't");
    }

    public static int netSentiment(List<SentimentHit> hits) {
        int sum = 0;
        for (SentimentHit h : hits) {
            sum += h.score;
        }
        return sum;
    }

    public static String sentimentLabel(int score) {
        if (score > 0) return "POSITIVE";
        if (score < 0) return "NEGATIVE";
        return "NEUTRAL";
    }

    // ============================================================
    // 7. KEYWORD IN CONTEXT (bonus) AND CUSTOM OPTION
    // ============================================================

    /** Every occurrence of target with up to "window" words on each side: "... the [plan] was ...". */
    public static List<String> keywordInContext(List<Token> tokens, String target, int window) {
        List<String> lines = new ArrayList<>();
        String t = target.toLowerCase(Locale.ROOT).trim();
        for (int i = 0; i < tokens.size(); i++) {
            if (!tokens.get(i).lower().equals(t)) {
                continue;
            }
            StringBuilder line = new StringBuilder();
            int from = Math.max(0, i - window);
            int to = Math.min(tokens.size() - 1, i + window);
            if (from > 0) line.append("... ");
            for (int j = from; j <= to; j++) {
                line.append(j == i ? "[" + tokens.get(j).text + "]" : tokens.get(j).text);
                if (j < to) line.append(' ');
            }
            if (to < tokens.size() - 1) line.append(" ...");
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * CUSTOM OPTION: word-length distribution.
     * result[k] = number of words with exactly k letters; the last cell collects 12+ letters.
     */
    public static int[] wordLengthDistribution(List<String> words) {
        int[] buckets = new int[13];
        for (String w : words) {
            buckets[Math.min(12, countLetters(w))]++;
        }
        return buckets;
    }

    /** Estimated silent reading time in seconds at 200 words per minute. */
    public static int readingTimeSeconds(int words) {
        return (int) Math.round(words * 60.0 / 200.0);
    }
}
