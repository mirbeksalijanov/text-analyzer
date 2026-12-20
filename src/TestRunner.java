import java.io.File;
import java.io.FileNotFoundException;
import java.util.Arrays;

/**
 * Runs every test case:
 *   tests/input/testNN_name.txt      -> analyzed by ReportGenerator
 *   tests/expected/testNN_name.txt   -> expected report
 * Prints PASS/FAIL for each and the first differing line on failure.
 *
 * Run: java -cp out TestRunner
 */
public class TestRunner {

    public static void main(String[] args) throws FileNotFoundException {
        WordLists lists = WordLists.load("data");
        File[] inputs = new File("tests/input").listFiles((dir, name) -> name.endsWith(".txt"));
        if (inputs == null || inputs.length == 0) {
            System.out.println("No test files found in tests/input");
            System.exit(1);
        }
        Arrays.sort(inputs);

        int passed = 0;
        for (File input : inputs) {
            File expectedFile = new File("tests/expected", input.getName());
            String actual = ReportGenerator.generate(FileHelper.readText(input.getPath()), input.getName(), lists);
            if (!expectedFile.exists()) {
                System.out.println("MISSING  " + input.getName() + " (no expected file)");
                continue;
            }
            String expected = FileHelper.readText(expectedFile.getPath());
            if (normalize(actual).equals(normalize(expected))) {
                System.out.println("PASS     " + input.getName());
                passed++;
            } else {
                System.out.println("FAIL     " + input.getName());
                printFirstDifference(expected, actual);
            }
        }
        System.out.println();
        System.out.println(passed + "/" + inputs.length + " tests passed");
        System.exit(passed == inputs.length ? 0 : 1);
    }

    /** Ignores Windows/Unix line-ending differences and trailing blank lines. */
    static String normalize(String s) {
        return s.replace("\r\n", "\n").trim();
    }

    static void printFirstDifference(String expected, String actual) {
        String[] e = normalize(expected).split("\n");
        String[] a = normalize(actual).split("\n");
        for (int i = 0; i < Math.max(e.length, a.length); i++) {
            String el = i < e.length ? e[i] : "<none>";
            String al = i < a.length ? a[i] : "<none>";
            if (!el.equals(al)) {
                System.out.println("   line " + (i + 1) + ":");
                System.out.println("   expected: " + el);
                System.out.println("   actual:   " + al);
                return;
            }
        }
    }
}
