# Text Analyzer — String Processing in Java

A console program that reads any text file and analyzes its **structure, readability, vocabulary and tone**:
smart sentence segmentation, heuristic syllable counting, Flesch Reading Ease and Flesch-Kincaid Grade,
Type-Token Ratio, top keywords and repeated phrases (n-grams), negation-aware sentiment scoring
and keyword-in-context search. Results are shown in a menu and saved as `analysis_report.txt`.

**Author:** Mirbek Salizhanov · SCA-25A · Ala-Too International University

| | Link |
|---|---|
| 📊 Presentation | https://claude.ai/artifact/He1im6oe5h41zMVzLg9cGE |
| 🎬 Video walkthrough | _add the video link here_ |
| 💻 Repository | https://github.com/mirbeksalijanov/text-analyzer |

---

## Table of contents

1. [Overview](#overview)
2. [Features](#features)
3. [How to run](#how-to-run)
4. [Project structure](#project-structure)
5. [Algorithms and data structures](#algorithms-and-data-structures)
6. [Functions](#functions)
7. [Test cases](#test-cases)
8. [Screenshots](#screenshots)
9. [Sample report](#sample-report)

---

## Overview

### Design

The program is split into six classes, each with one responsibility:

| Class | Responsibility |
|---|---|
| `Main` | Console menu, asks for the file path, calls the analysis functions |
| `TextAnalyzer` | **All algorithms** (33 static functions): segmentation, tokenization, counts, syllables, readability, keywords, n-grams, sentiment, KWIC, histogram |
| `FileHelper` | Reading the input text and word lists, writing the report (`java.io.File` + `Scanner`, `FileWriter`) |
| `WordLists` | Loads `stopwords.txt`, `positive.txt`, `negative.txt` from the `data` folder |
| `ReportGenerator` | Builds the full report in the same layout as the sample `analysis_report.txt` |
| `TestRunner` | Runs every file in `tests/input` and compares the result with `tests/expected` |

Every analysis starts with the same two steps: **text → sentences → tokens**.
Each token remembers the sentence it came from, so n-grams and negations never cross a sentence boundary.
All functions in `TextAnalyzer` are static and depend only on their arguments, so each one can be explained and tested on its own.

### Challenges

- **Dots that are not sentence ends.** `Dr. Smith`, `2.5 million`, `Well...`, `U.S.` and `e.g.` all contain dots.
  A simple split on `.` gives wrong results. Solved with a character scan and five rules (see [Algorithms](#1-smart-sentence-segmentation)).
- **`etc.` can end a sentence, `Dr.` never does.** Abbreviations are split into *titles* (always followed by a name)
  and *other abbreviations*, which end a sentence only when the next word starts with a capital letter.
- **Syllables.** With the basic vowel-group rule, `reviewed` counts as 3 syllables and the sample text gives 30 instead of 29.
  A *silent -ed* rule (`jumped` = 1, `reviewed` = 2, but `wanted` = 2) fixed it, and the program now reproduces the
  sample report's numbers exactly: 29 syllables, Flesch 92.38, Grade 2.28.
- **Negation.** `not worried` must count as positive. The program looks back up to two words inside the same sentence.
- **Edge cases.** An empty file or a file with only punctuation would cause division by zero in the formulas;
  the program prints `N/A` instead.

### Possible improvements

- A pronunciation dictionary (e.g. CMUdict) for exact syllables — the heuristic gives `rhythm` = 1 instead of 2.
- Weighted sentiment with intensifiers (`very good` > `good`) and a larger sentiment lexicon.
- Support for other languages (Russian, Kyrgyz) with their own stop-words and syllable rules.
- A graphical interface (JavaFX) with charts instead of the ASCII histogram.

---

## Features

The program asks for a text file path and shows a menu:

| # | Option | Description |
|---|---|---|
| 1 | Total word count | Number of alphabetic words (numbers are counted separately) |
| 2 | Unique word count | Number of distinct word spellings |
| 3 | Average word length | Letters per word |
| 4 | Sentence count | Uses smart segmentation |
| 5 | Most frequent words | Top N words, stop-words excluded |
| 6 | Longest word | First longest word and its length |
| 7 | Shortest word | First shortest word and its length |
| 8 | **Custom option** | **Word-length histogram** (ASCII bar chart) + **estimated reading time** at 200 words/min |
| 9 | Readability | Syllables, Flesch Reading Ease (with a label), Flesch-Kincaid Grade, TTR |
| 10 | Repeated phrases | Top 2-grams and 3-grams |
| 11 | Sentiment analysis | Positive/negative signals, negations flipped, net score |
| 12 | **KWIC (bonus)** | Every occurrence of a word with N words of context: `... would [not] recommend ...` |
| 13 | Show sentences | Prints the numbered sentences — useful to check segmentation |
| 14 | Full report | Prints the report and saves it to a file (default `analysis_report.txt`) |
| 15 | Open another file | Switch files without restarting |
| 0 | Exit | |

A wrong file path prints an error and asks again. An unknown menu option prints a hint.

---

## How to run

Requires **Java 11 or newer**.

### Command line

```bash
# compile
javac -d out src/*.java

# interactive menu
java -cp out Main

# one file -> full report, no menu
java -cp out Main data/article_input.txt data/analysis_report.txt

# run all test cases
java -cp out TestRunner
```

Run the commands from the project folder: the program reads the word lists from `data/`.

### IntelliJ IDEA

1. **File → Open** and choose the project folder.
2. Mark `src` as *Sources Root* (right click → *Mark Directory as*).
3. Open `Main.java` and press ▶ next to `main`. Make sure the working directory
   (*Run → Edit Configurations*) is the project folder.
4. Enter a path such as `data/article_input.txt`.

---

## Project structure

```
text-analyzer/
├── src/
│   ├── Main.java              # menu and user input
│   ├── TextAnalyzer.java      # all algorithms
│   ├── FileHelper.java        # file reading and writing
│   ├── WordLists.java         # stop-words and sentiment dictionaries
│   ├── ReportGenerator.java   # formatted report
│   └── TestRunner.java        # automated tests
├── data/
│   ├── article_input.txt      # sample input from the assignment
│   ├── analysis_report.txt    # report produced for the sample
│   ├── stopwords.txt          # 150+ English stop-words
│   ├── positive.txt           # positive words
│   └── negative.txt           # negative words
├── tests/
│   ├── input/                 # 12 test input files
│   └── expected/              # 12 expected reports (same file names)
├── screenshots/               # console screenshots used below
└── README.md
```

---

## Algorithms and data structures

### 1. Smart sentence segmentation

`splitSentences()` scans the text character by character. At every `.`, `!` or `?` it checks:

| Rule | Example | Decision |
|---|---|---|
| Two or more dots in a row | `Well... I` | ellipsis — **not** a boundary |
| Digit on both sides | `2.5` | decimal point — not a boundary |
| A letter right after the dot | `U.S.`, `a.m.` | inner dot — not a boundary |
| Title before the dot | `Dr.` `Mr.` `Ms.` `Prof.` | always followed by a name — not a boundary |
| Other abbreviation | `etc.` `e.g.` `i.e.` | a boundary **only if** the next word is capitalized |

Runs like `?!` are kept together; closing quotes stay with their sentence.

### 2. Tokenization

`tokenize()` uses one regular expression with three alternatives, tried in order:
numbers (`2.5`, `1,200`), dotted abbreviations (`U.S.` → `US`) and words with inner apostrophes or hyphens (`don't`, `well-known`).
Numbers are reported separately as *numeric tokens* and are not counted as words.

### 3. Heuristic syllable counter

`countSyllables()`:

1. count groups of consecutive vowels `a e i o u y` — `rea·da·bi·li·ty` → 5;
2. subtract a silent final **-e**, except **-le** — `make` → 1, `table` → 2;
3. subtract a silent final **-ed** after a consonant other than `t`/`d` — `jumped` → 1, `wanted` → 2;
4. at least 1 syllable per word.

### 4. Readability formulas

```
Flesch Reading Ease  = 206.835 − 1.015 × (words / sentences) − 84.6 × (syllables / words)
Flesch-Kincaid Grade = 0.39 × (words / sentences) + 11.8 × (syllables / words) − 15.59
```

Labels: 90–100 Very Easy · 80–89 Easy · 70–79 Fairly Easy · 60–69 Standard · 50–59 Fairly Difficult · 30–49 Difficult · below 30 Very Confusing.
Very short, simple texts can score above 100 — this is a property of the formula (see tests 05 and 11).

### 5. Vocabulary richness, keywords and n-grams

- **Type-Token Ratio** = unique words ÷ total words × 100%. Unique words are counted by spelling (case-sensitive),
  which matches the sample report (17 unique of 23 words = 73.91%).
- **Top keywords:** lowercase every word, skip stop-words, count with a `LinkedHashMap`, then a *stable* sort by count,
  so words with the same count keep the order in which they first appear.
- **N-grams:** a window of 2 or 3 words slides over each sentence (never across sentences);
  phrases seen at least twice are reported; phrases made only of stop-words (`of the`) are skipped.

### 6. Negation-aware sentiment

For every word found in `positive.txt` or `negative.txt`, `findNegationBefore()` looks back up to
`NEGATION_WINDOW = 2` words **in the same sentence** for `not`, `never`, `no`, `hardly`, `nor`, `neither`, `without`, `barely`
or any word ending in `n't`. If one is found, the polarity is flipped:

| Text | Naive | This program |
|---|---|---|
| `not bad` | −1 | **+1** (negated) |
| `not worried` | −1 | **+1** (negated) |
| `hardly clean` | +1 | **−1** (negated) |

Net score > 0 is POSITIVE, < 0 NEGATIVE, 0 NEUTRAL.

### 7. Keyword in context (bonus) and custom option

- `keywordInContext()` prints every occurrence of a word with N tokens on each side.
- `wordLengthDistribution()` counts words of each length (1 … 12+ letters) for the histogram;
  `readingTimeSeconds()` assumes 200 words per minute.

### Data structures

| Structure | Where | Why |
|---|---|---|
| `ArrayList<String>` | sentences, words, numbers | ordered, indexed access |
| `ArrayList<Token>` | tokens with their sentence index | keeps reading order for n-grams and negations |
| `HashSet<String>` | stop-words, positive/negative words, abbreviations, unique words | O(1) look-up |
| `LinkedHashMap<String,Integer>` | word and phrase frequencies | counting + first-seen order for ties |
| `int[]` | word-length histogram buckets | fixed number of lengths |
| `StringBuilder` | building sentences and the report | efficient string concatenation |

---

## Functions

63 static functions in total (the task requires at least 10). The main ones:

| Function | Class | What it does |
|---|---|---|
| `splitSentences(text)` | TextAnalyzer | Splits text into sentences with the edge-case rules |
| `isEllipsisAt`, `isDecimalPoint`, `isAbbreviationBefore`, `nextWordIsCapitalized` | TextAnalyzer | The individual segmentation rules |
| `tokenize(text)` | TextAnalyzer | Words and numbers with their sentence index |
| `extractWords`, `extractNumbers` | TextAnalyzer | Separate words from numeric tokens |
| `countCharacters(text, withSpaces)` | TextAnalyzer | Characters with or without spaces |
| `countUniqueWords(words)` | TextAnalyzer | Distinct spellings |
| `averageWordLength(words)` | TextAnalyzer | Letters per word |
| `findLongestWord`, `findShortestWord` | TextAnalyzer | First longest / shortest word |
| `countSyllables(word)`, `hasSilentEd(word)` | TextAnalyzer | Heuristic syllable counter |
| `fleschReadingEase`, `fleschKincaidGrade`, `readabilityLabel` | TextAnalyzer | Readability formulas |
| `typeTokenRatio(words)` | TextAnalyzer | Vocabulary richness |
| `topKeywords(words, stopWords, limit)` | TextAnalyzer | Most frequent meaningful words |
| `topNGrams(tokens, n, stopWords, limit)` | TextAnalyzer | Repeated 2- and 3-word phrases |
| `findSentiment`, `findNegationBefore`, `isNegation`, `netSentiment`, `sentimentLabel` | TextAnalyzer | Negation-aware sentiment |
| `keywordInContext(tokens, target, window)` | TextAnalyzer | KWIC search (bonus) |
| `wordLengthDistribution`, `readingTimeSeconds` | TextAnalyzer | Custom option |
| `readText`, `loadWordList`, `writeText` | FileHelper | File input and output |
| `generate(text, source, lists)` | ReportGenerator | Full formatted report |
| `runMenu`, `loadFile`, `showHistogram`, `showKwic`, `saveReport` … | Main | Menu and user interaction |

---

## Test cases

12 test cases. Each input file in `tests/input/` has its expected report with the **same name** in `tests/expected/`.
`TestRunner` analyzes every input, compares it with the expected file and prints `PASS` or `FAIL`
(with the first differing line). Every expected value was checked by hand.

| # | File | What it checks | Type |
|---|---|---|---|
| 01 | `test01_sample_article.txt` | The sample from the assignment — 23 words, 3 sentences, 29 syllables, Flesch 92.38, Grade 2.28, sentiment +3 | normal |
| 02 | `test02_abbreviations.txt` | `Mr.`, `Ms.`, `Dr.`, `a.m.`, `U.S.`, `e.g.`, `etc.` — 3 sentences, not 8 | edge |
| 03 | `test03_decimals_numbers.txt` | `2.5`, `3.75`, `1,200`, `2024`, `0.5` — 5 numeric tokens, no false splits | edge |
| 04 | `test04_ellipses.txt` | `...` inside sentences — 3 sentences | edge |
| 05 | `test05_negation_sentiment.txt` | `not bad`, `never slow`, `not friendly`, `hardly clean` — net +2 | edge |
| 06 | `test06_empty_file.txt` | Empty file — all zeros, readability `N/A`, no crash | edge |
| 07 | `test07_single_word.txt` | One word, no punctuation — 1 sentence | edge |
| 08 | `test08_punctuation_only.txt` | Only punctuation — 0 words, 0 sentences | edge |
| 09 | `test09_repeated_phrases.txt` | `customer service` (4), `service team` (3), 3-grams | normal |
| 10 | `test10_syllables.txt` | `table`, `apple`, `jumped`, `wanted`, `played`, `readability` | normal |
| 11 | `test11_case_apostrophes.txt` | `Cat`/`cat`/`CAT`, `don't`, `isn't angry`, `well-known` | edge |
| 12 | `test12_customer_review.txt` | Real two-paragraph product review with mixed sentiment | normal |

Notes on counting: line breaks count as one character, and a line break at the very end of a file is not counted
(so the result is the same on Windows and Linux). The `.gitattributes` file keeps test files with `\n` line endings.

---

## Screenshots

**Menu and basic options**

![Menu](screenshots/01_menu.svg)

**Custom option (histogram + reading time), sentiment and KWIC**

![Custom option, sentiment and KWIC](screenshots/02_custom_sentiment_kwic.svg)

**Full report for the sample text**

![Report](screenshots/03_report.svg)

**All tests passing**

![Tests](screenshots/04_tests.svg)

---

## Sample report

Input `data/article_input.txt`:

```
Dr. Smith reviewed the 2.5 million budget report! Was the final plan clear? Yes, the plan was clear, and the team was not worried.
```

Output `data/analysis_report.txt`:

```
=== TEXT ANALYSIS REPORT ===

Source File: article_input.txt

--- 1. STRUCTURAL METRICS ---
Characters (with spaces):   130
Characters (no spaces):     107
Alphabetic Words:           23
Numeric Tokens:             1 (2.5)
Sentences:                  3
Avg. Sentence Length:       7.67 words
Avg. Word Length:           4.26 letters
Longest Word:               reviewed (8)
Shortest Word:              Dr (2)

--- 2. READABILITY & VOCABULARY ---
Estimated Syllables:        29
Flesch Reading Ease:        92.38 / 100 (Very Easy)
Flesch-Kincaid Grade:       2.28
Unique Words:               17
Vocabulary Richness (TTR):  73.91%

--- 3. TOP KEYWORDS & PHRASES (EXCLUDING STOP-WORDS) ---
Top Words:    plan (2), clear (2), smith (1), reviewed (1), million (1)
Top 2-Grams:  None
Top 3-Grams:  None

--- 4. SENTIMENT & TONE ANALYSIS ---
Positive Signals: "clear" (+1), "clear" (+1), "not worried" (+1, negated)
Negative Signals: None
Net Sentiment Score: +3 (POSITIVE)
```

All structural, readability, vocabulary and sentiment numbers match the sample report in the assignment.
The keyword list depends on the stop-word file; this sample has no phrase repeated twice inside one sentence, so no n-grams are reported.
