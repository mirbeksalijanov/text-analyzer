import java.util.Set;

/** The three dictionaries used by the analyzer, loaded once from the data folder. */
public class WordLists {
    public final Set<String> stopWords;
    public final Set<String> positive;
    public final Set<String> negative;

    public WordLists(Set<String> stopWords, Set<String> positive, Set<String> negative) {
        this.stopWords = stopWords;
        this.positive = positive;
        this.negative = negative;
    }

    /** Loads stopwords.txt, positive.txt and negative.txt from the given folder. */
    public static WordLists load(String folder) {
        return new WordLists(
                FileHelper.loadWordList(folder + "/stopwords.txt"),
                FileHelper.loadWordList(folder + "/positive.txt"),
                FileHelper.loadWordList(folder + "/negative.txt"));
    }
}
