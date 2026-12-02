package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * TASK-149 (F5): every conversion of text by Unicode rules in the modules of the AI assistance has a named bound for the text it
 * runs over. {@code String.toLowerCase} reads the context of a Greek capital sigma for its final form and takes quadratic time for
 * a long run of them, so a conversion may only run over text whose length or character set was checked before. A new conversion
 * fails this test until its bound is written into the table below and a test of the bound exists; the table is the list of all
 * places in the sources, not a sample.
 */
class UnicodeConversionSourceTest {
    private static final Path MAIN = Path.of("src", "main", "java", "taskmanager");
    private static final List<String> MODULES = List.of("ai", "assist", "wiki", "requirements");
    private static final Pattern CONVERSION = Pattern.compile(
        "toLowerCase|toUpperCase|toTitleCase|Normalizer|equalsIgnoreCase|compareToIgnoreCase|regionMatches\\(true|CASE_INSENSITIVE|UNICODE_CASE|\\(\\?i\\)");

    /** The place (file, text of the line) and why the text it runs over is bounded; the test that holds the bound is named. */
    private record Place(String file, String fragment, String bound) {
    }

    private static final List<Place> PLACES = List.of(
        new Place("ai/internal/AiTargets.java", "(?i)(https?)://",
            "no UNICODE_CASE, so only the ASCII letters of the scheme change case; the address is at most 200 characters (canonical) [AiInternalsTest]"),
        new Place("ai/internal/AiTargets.java", "parts.group(1).toLowerCase(Locale.ROOT)",
            "the group is the scheme http or https of the pattern above, at most 5 ASCII characters [AiInternalsTest]"),
        new Place("ai/internal/AiTargets.java", "IDN.toASCII(host, IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT)",
            "the result of IDN.toASCII, ASCII only, of an address of at most 200 characters [AiInternalsTest]"),
        new Place("ai/internal/AiTargets.java", "bracketed.substring(1, bracketed.length() - 1).toLowerCase(Locale.ROOT)",
            "after the check of at most 60 characters of the whole literal [AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion]"),
        new Place("ai/internal/AiTargets.java", "return entry.toLowerCase(Locale.ROOT);",
            "after the check of at most 260 characters of the entry of the release list [AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion]"),
        new Place("wiki/internal/WikiMarkdown.java", "target.regionMatches(true, start, \"wiki:\", 0, 5)",
            "compares five characters one by one without context; the rest of the address is not read [WikiMarkdownTest#theWikiSchemeOfALinkIsFoundByFiveCharactersWithoutConvertingTheAddress]"),
        new Place("wiki/internal/WikiDocument.java", "Pattern.compile(\"(?i)(https?://",
            "no UNICODE_CASE, so only ASCII letters; a plain linear find over the text of a node, which the document limit of 1 MiB bounds [WikiMarkdownTest#aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace]"),
        new Place("wiki/internal/WikiService.java", "item.title().toLowerCase(Locale.ROOT)",
            "titles of pages are at most 200 characters (TITLE_MAX, checked when a page is written) [WikiService title check]"));

    private static String code(String line) {
        String text = line.strip();
        if (text.startsWith("//") || text.startsWith("*") || text.startsWith("/*")) {
            return "";
        }
        int comment = text.indexOf(" // ");
        return comment >= 0 ? text.substring(0, comment) : text;
    }

    @Test
    void everyConversionByUnicodeRulesInTheModulesIsListedWithItsBound() throws IOException {
        List<String> found = new ArrayList<>();
        for (String module : MODULES) {
            try (Stream<Path> files = Files.walk(MAIN.resolve(module))) {
                for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                    String relative = MAIN.relativize(file).toString().replace('\\', '/');
                    for (String line : Files.readAllLines(file)) {
                        if (CONVERSION.matcher(code(line)).find()) {
                            found.add(relative + " | " + line.strip());
                        }
                    }
                }
            }
        }
        TreeMap<String, Integer> listed = new TreeMap<>();
        for (Place place : PLACES) {
            int hits = 0;
            for (String entry : found) {
                if (entry.startsWith(place.file() + " | ") && entry.contains(place.fragment())) {
                    hits++;
                }
            }
            listed.put(place.file() + " | " + place.fragment(), hits);
            assertEquals(1, hits, "this place is listed once and exists once: " + place.file() + " | " + place.fragment() + " (" + place.bound() + ")");
        }
        List<String> unlisted = new ArrayList<>();
        for (String entry : found) {
            boolean known = PLACES.stream().anyMatch(place -> entry.startsWith(place.file() + " | ") && entry.contains(place.fragment()));
            if (!known) {
                unlisted.add(entry);
            }
        }
        assertEquals(List.of(), unlisted, "a conversion by Unicode rules needs a bound for its text and a test of the bound");
        assertEquals(PLACES.size(), found.size(), "every found line is one listed place");
    }

    /** The place that was the finding itself must not return: no conversion of a whole answer, address or info string. */
    @Test
    void theConversionsOfTheFindingAreGone() throws IOException {
        String adapters = Files.readString(MAIN.resolve("ai/internal/AiAdapters.java"));
        String markdown = Files.readString(MAIN.resolve("wiki/internal/WikiMarkdown.java"));
        assertEquals(0, count(adapters, "answer.text().toLowerCase"), "the answer of a provider is searched, not converted");
        assertEquals(0, count(markdown, "fence.info().toLowerCase"), "the info string of a fence is checked before it is lowered");
        assertEquals(0, count(markdown, ".strip().toLowerCase"), "a link target is compared by five characters");
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + 1)) {
            count++;
        }
        return count;
    }
}
