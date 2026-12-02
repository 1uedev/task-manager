package taskmanager.wiki.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * TASK-127 (DEC-173, rule 2): the simple Markdown of the AI revision. Everything a section holds comes back unchanged when the
 * text is read again, images, links to wiki pages and blocks it cannot hold are placeholders that must return exactly once and in
 * their kind of place (prüffall A05), and nothing in the text of the model becomes markup the editor would run (prüffall A15).
 */
class WikiMarkdownTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String IMAGE = "{\"type\":\"image\",\"attrs\":{\"src\":\"/api/v1/wiki/images/11111111-1111-1111-1111-111111111111\",\"alt\":\"Formular\"}}";
    private static final String WIKI_LINK = "{\"type\":\"text\",\"text\":\"Anleitung\",\"marks\":[{\"type\":\"link\",\"attrs\":{\"href\":\"wiki:22222222-2222-2222-2222-222222222222\"}}]}";

    private static List<JsonNode> blocks(String json) {
        List<JsonNode> blocks = new ArrayList<>();
        JSON.readTree(json).forEach(blocks::add);
        return blocks;
    }

    private static JsonNode roundTrip(String json) {
        WikiMarkdown.Text text = WikiMarkdown.write(blocks(json));
        JsonNode read = WikiMarkdown.read(text.markdown(), text.placeholders());
        assertEquals(JSON.readTree(json), read, text.markdown());
        return read;
    }

    @Test
    void headingsParagraphsMarksListsQuotesAndRulesComeBackUnchanged() {
        roundTrip("""
            [{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"Angaben zu einer Störung"}]},
             {"type":"paragraph","content":[{"type":"text","text":"Keine Passwörter","marks":[{"type":"bold"}]},{"type":"text","text":" in eine "},
               {"type":"text","text":"Supportanfrage","marks":[{"type":"italic"}]},{"type":"text","text":" eintragen, "},
               {"type":"text","text":"DEMO-42","marks":[{"type":"code"}]},{"type":"hardBreak"},
               {"type":"text","text":"Hilfe","marks":[{"type":"link","attrs":{"href":"https://example.org/hilfe"}}]}]},
             {"type":"orderedList","attrs":{"start":1},"content":[
               {"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"Anfrage öffnen."}]}]},
               {"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"Zeitpunkt ergänzen."}]},
                 {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"Datum"}]}]}]}]}]},
             {"type":"blockquote","content":[{"type":"paragraph","content":[{"type":"text","text":"Zitat"}]}]},
             {"type":"horizontalRule"}]
            """);
    }

    @Test
    void charactersOfMarkdownInTheTextStayText() {
        JsonNode read = roundTrip("""
            [{"type":"paragraph","content":[{"type":"text","text":"# kein Titel, *kein Stern*, [kein](Link) und `kein Code` \\\\ <script>alert(1)</script>"}]},
             {"type":"paragraph","content":[{"type":"text","text":"1. keine Liste"}]},
             {"type":"paragraph","content":[{"type":"text","text":"- auch keine"}]}]
            """);
        assertTrue(read.toString().contains("<script>alert(1)</script>"), "a script stays plain text of a paragraph");
    }

    @Test
    void imagesWikiLinksAndOtherBlocksArePlaceholders() {
        String json = "[" + IMAGE + ",{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Siehe \"}," + WIKI_LINK + "]},"
            + "{\"type\":\"codeBlock\",\"attrs\":{\"language\":\"text\"},\"content\":[{\"type\":\"text\",\"text\":\"Fehlercode: DEMO-42\"}]},"
            + "{\"type\":\"table\",\"content\":[{\"type\":\"tableRow\",\"content\":[{\"type\":\"tableCell\",\"content\":[{\"type\":\"paragraph\","
            + "\"content\":[{\"type\":\"text\",\"text\":\"Zelle\"}]}]}]}]}]";
        WikiMarkdown.Text text = WikiMarkdown.write(blocks(json));
        assertEquals(List.of("[[IMAGE-1]]", "[[LINK-1]]", "[[BLOCK-1]]", "[[BLOCK-2]]"),
            text.placeholders().stream().map(WikiMarkdown.Placeholder::token).toList());
        assertTrue(text.markdown().contains("Siehe [[LINK-1]]"), text.markdown());
        assertTrue(!text.markdown().contains("wiki:") && !text.markdown().contains("/api/v1/wiki/images/"), "no identifier reaches the model");
        roundTrip(json);

        // The revised text may move a block placeholder between paragraphs and rewrite the text around a link.
        String revised = "## Neu\n\n[[BLOCK-1]]\n\nKurz: siehe **[[LINK-1]]**.\n\n[[IMAGE-1]]\n\n[[BLOCK-2]]\n";
        JsonNode read = WikiMarkdown.read(revised, text.placeholders());
        assertEquals("codeBlock", read.get(1).get("type").asString());
        assertTrue(read.toString().contains("wiki:22222222-2222-2222-2222-222222222222"), read.toString());
        assertTrue(read.toString().contains("/api/v1/wiki/images/11111111-1111-1111-1111-111111111111"), read.toString());
    }

    @Test
    void aLostDoubledOrMisplacedPlaceholderIsRefused() {
        String json = "[" + IMAGE + ",{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Siehe \"}," + WIKI_LINK + "]}]";
        WikiMarkdown.Text text = WikiMarkdown.write(blocks(json));
        List<String> tokens = text.placeholders().stream().map(WikiMarkdown.Placeholder::token).toList();
        assertNull(WikiMarkdown.problem(text.markdown(), tokens));
        for (String changed : List.of("Siehe [[LINK-1]]", "[[IMAGE-1]]\n\nSiehe", "[[IMAGE-1]]\n\n[[IMAGE-1]]\n\nSiehe [[LINK-1]]",
                "Bild [[IMAGE-1]] im Satz\n\nSiehe [[LINK-1]]", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] und [[LINK-9]]")) {
            assertEquals(WikiMarkdown.PLACEHOLDERS_CHANGED, WikiMarkdown.problem(changed, tokens), changed);
            assertThrows(WikiMarkdown.Invalid.class, () -> WikiMarkdown.read(changed, text.placeholders()), changed);
        }
    }

    @Test
    void aNewLinkToAWikiPageIsRefused() {
        assertThrows(WikiMarkdown.Invalid.class,
            () -> WikiMarkdown.read("Siehe [hier](wiki:22222222-2222-2222-2222-222222222222)", List.of()));
        assertEquals("ai.invalid_output", WikiMarkdown.problem("Siehe [hier](wiki:22222222-2222-2222-2222-222222222222)", List.of()));
    }

    @Test
    void theRevisedMarkdownBecomesBlocksOfTheEditor() {
        JsonNode read = WikiMarkdown.read("# Titel\n\nErster **fett** und *kursiv* mit `code`.\nZweite Zeile\n\n- a\n- b\n  - c\n\n3. drei\n4. vier\n\n> Zitat\n\n---\n",
            List.of());
        List<String> types = new ArrayList<>();
        read.forEach(block -> types.add(block.get("type").asString()));
        assertEquals(List.of("heading", "paragraph", "bulletList", "orderedList", "blockquote", "horizontalRule"), types);
        assertEquals(1, read.get(0).get("attrs").get("level").asInt());
        assertEquals(3, read.get(3).get("attrs").get("start").asInt());
        assertTrue(read.get(1).toString().contains("hardBreak"), "a line break inside a paragraph stays a break");
        WikiDocument.check(JSON.readTree("{\"type\":\"doc\",\"content\":" + read + "}"));
    }

    // ---------------------------------------------------------------- TASK-147, F5: the way there is lossless

    /** The blocks of a document as the wiki stores them, normalized by its checker. */
    private static List<JsonNode> normalized(String json) {
        List<JsonNode> blocks = new ArrayList<>();
        WikiDocument.check(JSON.readTree("{\"type\":\"doc\",\"content\":" + json + "}")).tree().get("content").forEach(blocks::add);
        return blocks;
    }

    private static List<String> tokens(WikiMarkdown.Text text) {
        return text.placeholders().stream().map(WikiMarkdown.Placeholder::token).toList();
    }

    /** An unchanged answer gives exactly the blocks of the source, at the fetch and at the end of the execution. */
    private static WikiMarkdown.Text unchanged(List<JsonNode> blocks) {
        WikiMarkdown.Text text = WikiMarkdown.write(blocks);
        ArrayNode expected = JsonNodeFactory.instance.arrayNode().addAll(blocks);
        assertEquals(expected, WikiMarkdown.read(text.markdown(), text.placeholders()), text.markdown());
        assertNull(WikiMarkdown.problem(text.markdown(), tokens(text)), text.markdown());
        int reserved = 0;
        for (Matcher found = WikiMarkdown.RESERVED.matcher(text.markdown()); found.find(); ) {
            reserved++;
        }
        assertEquals(text.placeholders().size(), reserved, "every string in placeholder form is one of the placeholders: " + text.markdown());
        return text;
    }

    @Test
    void everyCaseOfTheReportComesBackUnchangedWithAnIdenticalAnswer() {
        // An empty paragraph between two others: it goes as a placeholder, its neighbours stay text.
        WikiMarkdown.Text empty = unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"Davor"}]},{"type":"paragraph"},
             {"type":"paragraph","content":[{"type":"text","text":"Danach"}]}]
            """));
        assertEquals("Davor\n\n[[BLOCK-1]]\n\nDanach", empty.markdown());
        // A paragraph with two hard breaks one after the other and white space at the edges of its lines.
        WikiMarkdown.Text breaks = unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"Erste Zeile "},{"type":"hardBreak"},{"type":"hardBreak"},
              {"type":"text","text":"Dritte Zeile"}]}]
            """));
        assertEquals("Erste Zeile \\\n\\\nDritte Zeile", breaks.markdown(), "two breaks never leave an empty line");
        unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"Eins"},{"type":"hardBreak"},{"type":"text","text":"  eingerückt"}]}]
            """));
        unchanged(normalized("""
            [{"type":"blockquote","content":[{"type":"paragraph","content":[{"type":"text","text":"a"},{"type":"hardBreak"},{"type":"hardBreak"},
              {"type":"text","text":"b"}]}]},
             {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"c"},
              {"type":"hardBreak"},{"type":"hardBreak"},{"type":"text","text":"d"}]}]}]}]
            """));
        // A heading that ends with "#".
        WikiMarkdown.Text heading = unchanged(normalized("""
            [{"type":"heading","attrs":{"level":2},"content":[{"type":"text","text":"Kapitel #"}]},
             {"type":"heading","attrs":{"level":1},"content":[{"type":"text","text":"C#"}]}]
            """));
        assertTrue(heading.placeholders().isEmpty(), "the heading stays text for the model: " + heading.markdown());
        // Two neighbouring lists of the same kind, numbered from 3 and from 8, and two bullet lists.
        WikiMarkdown.Text lists = unchanged(normalized("""
            [{"type":"orderedList","attrs":{"start":3},"content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"drei"}]}]}]},
             {"type":"orderedList","attrs":{"start":8},"content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"acht"}]}]}]},
             {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"x"}]}]}]},
             {"type":"bulletList","content":[{"type":"listItem","content":[{"type":"paragraph","content":[{"type":"text","text":"y"}]}]}]}]
            """));
        assertEquals(2, lists.placeholders().size(), "one list of each pair goes as a placeholder: " + lists.markdown());
        assertTrue(lists.markdown().contains("3. drei") && lists.markdown().contains("- x"), lists.markdown());
    }

    @Test
    void marksInTheOrderOfTheEditorStayTextOtherOrdersAndEdgesBecomeTextPlaceholders() {
        WikiMarkdown.Text editor = unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"fett verlinkt","marks":[{"type":"link","attrs":{"href":"https://example.org/a"}},
              {"type":"bold"}]},{"type":"text","text":" und "},{"type":"text","text":"beides","marks":[{"type":"bold"},{"type":"italic"}]}]}]
            """));
        assertTrue(editor.placeholders().isEmpty(), editor.markdown());
        WikiMarkdown.Text other = unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"verlinkt","marks":[{"type":"bold"},{"type":"link","attrs":{"href":"https://example.org/a"}}]},
              {"type":"text","text":" und "},{"type":"text","text":" Rand ","marks":[{"type":"italic"}]}]}]
            """));
        assertEquals(List.of("[[TEXT-1]]", "[[TEXT-2]]"), tokens(other), other.markdown());
        assertEquals("[[TEXT-1]] und [[TEXT-2]]", other.markdown(), "the paragraph itself stays text for the model");
    }

    @Test
    void textOfTheSourceThatLooksLikeAPlaceholderNeverCountsAsOne() {
        WikiMarkdown.Text text = unchanged(normalized("""
            [{"type":"paragraph","content":[{"type":"text","text":"Schreibweise [[IMAGE-1]] und [[TEXT-12]]"}]},
             {"type":"paragraph","content":[{"type":"text","text":"[[LINK-1]]","marks":[{"type":"code"}]}]},
             {"type":"paragraph","content":[{"type":"text","text":"Ziel","marks":[{"type":"link","attrs":{"href":"https://example.org/[[BLOCK-1]]"}}]}]}]
            """));
        assertTrue(text.markdown().startsWith("Schreibweise \\[\\[IMAGE-1\\]\\]"), text.markdown());
        assertEquals(List.of("[[TEXT-1]]", "[[TEXT-2]]"), tokens(text), "code and an address with that form go as placeholders");
    }

    /**
     * Every document the wiki takes, written and read back unchanged, gives exactly its blocks (F5), the text holds no string in
     * placeholder form but the placeholders (F6), and the check at the end of the execution takes it (F8). Random documents from
     * the characters and structures Markdown gives a meaning to, with a fixed seed.
     */
    @Test
    void randomDocumentsComeBackExactly() {
        Random random = new Random(147);
        int forced = 0;
        int total = 0;
        for (int round = 0; round < 3000; round++) {
            ArrayNode content = JsonNodeFactory.instance.arrayNode();
            int count = 1 + random.nextInt(6);
            for (int i = 0; i < count; i++) {
                content.add(randomBlock(random, 0));
            }
            List<JsonNode> blocks;
            try {
                blocks = normalized(content.toString());
            } catch (WikiDocument.Invalid notTaken) {
                continue;
            }
            WikiMarkdown.Text text = unchanged(blocks);
            total += blocks.size();
            forced += (int) text.placeholders().stream().filter(p -> p.block() && "paragraph".equals(p.node().path("type").asString())).count();
        }
        assertTrue(total > 5000, "enough blocks were tried: " + total);
        assertTrue(forced * 4 < total, "most paragraphs stay text: " + forced + " of " + total);
    }

    /**
     * A whole version of many blocks is written exactly and in bounded time: the checks alone and in pairs settle almost every
     * block, so the check of the whole text runs only a few times (own counter review of TASK-147, F5).
     */
    @Test
    void aLargeVersionIsWrittenExactlyInBoundedTime() {
        Random random = new Random(1471);
        List<JsonNode> blocks = new ArrayList<>();
        while (blocks.size() < 1500) {
            try {
                blocks.addAll(normalized(JsonNodeFactory.instance.arrayNode().add(randomBlock(random, 0)).toString()));
            } catch (WikiDocument.Invalid notTaken) {
                // the generator also makes blocks the wiki does not take
            }
        }
        long begin = System.nanoTime();
        unchanged(blocks);
        long millis = (System.nanoTime() - begin) / 1_000_000;
        assertTrue(millis < 15_000, "1500 blocks took " + millis + " ms");
    }

    private static final String[] PIECES = {"a", "Wort", " ", "  ", "#", "##", "*", "**", "_", "`", "[", "]", "(", ")", "\\", "-", "+", ">",
        "1.", "2)", "!", "~", "~~~", "```", "---", "|", "<b>", "ä", "\t", "[[IMAGE-1]]", "[[TEXT-2]]", "wiki:x", "x.", " #"};
    private static final String[] HREFS = {"https://example.org/a", "https://example.org/(x)", "https://example.org/[[IMAGE-1]]",
        "mailto:hilfe@example.org", "https://example.org/a_b*c", "wiki:22222222-2222-2222-2222-222222222222", "https://example.org/a]b"};
    private static final String[] MARKS = {"link", "bold", "code", "italic"};

    private static ObjectNode randomBlock(Random random, int depth) {
        JsonNodeFactory nodes = JsonNodeFactory.instance;
        int kind = random.nextInt(depth > 1 ? 3 : 10);
        ObjectNode block = nodes.objectNode();
        switch (kind) {
            case 0, 1, 2 -> {
                block.put("type", "paragraph");
                inlines(random, block, true);
            }
            case 3 -> {
                block.put("type", "heading").putObject("attrs").put("level", 1 + random.nextInt(3));
                inlines(random, block, random.nextInt(5) == 0);
            }
            case 4, 5 -> {
                boolean ordered = kind == 5;
                block.put("type", ordered ? "orderedList" : "bulletList");
                if (ordered) {
                    block.putObject("attrs").put("start", 1 + random.nextInt(10));
                }
                ArrayNode items = block.putArray("content");
                for (int i = 0, n = 1 + random.nextInt(3); i < n; i++) {
                    ArrayNode inner = items.addObject().put("type", "listItem").putArray("content");
                    ObjectNode paragraph = inner.addObject().put("type", "paragraph");
                    inlines(random, paragraph, true);
                    if (random.nextInt(4) == 0) {
                        inner.add(randomBlock(random, depth + 2).put("type", random.nextBoolean() ? "bulletList" : "orderedList"));
                    }
                }
            }
            case 6 -> {
                block.put("type", "blockquote");
                ArrayNode inner = block.putArray("content");
                for (int i = 0, n = 1 + random.nextInt(2); i < n; i++) {
                    inlines(random, inner.addObject().put("type", "paragraph"), true);
                }
            }
            case 7 -> block.put("type", "horizontalRule");
            case 8 -> block.put("type", "image").putObject("attrs").put("src", "/api/v1/wiki/images/11111111-1111-1111-1111-111111111111").put("alt", "Bild");
            default -> {
                block.put("type", "codeBlock").putObject("attrs").put("language", "text");
                block.putArray("content").addObject().put("type", "text").put("text", "x [[BLOCK-1]] `y`");
            }
        }
        if (("bulletList".equals(block.path("type").asString()) || "orderedList".equals(block.path("type").asString())) && !block.has("content")) {
            ArrayNode items = block.putArray("content");
            inlines(random, items.addObject().put("type", "listItem").putArray("content").addObject().put("type", "paragraph"), true);
            if ("orderedList".equals(block.path("type").asString())) {
                block.putObject("attrs").put("start", 1 + random.nextInt(3));
            }
        }
        return block;
    }

    private static void inlines(Random random, ObjectNode block, boolean breaks) {
        int count = random.nextInt(5);
        if (count == 0) {
            return;
        }
        ArrayNode content = block.putArray("content");
        for (int i = 0; i < count; i++) {
            if (breaks && random.nextInt(6) == 0) {
                content.addObject().put("type", "hardBreak");
                continue;
            }
            StringBuilder text = new StringBuilder();
            for (int j = 0, n = 1 + random.nextInt(4); j < n; j++) {
                text.append(PIECES[random.nextInt(PIECES.length)]);
            }
            ObjectNode node = content.addObject().put("type", "text").put("text", text.toString());
            if (random.nextBoolean()) {
                ArrayNode marks = node.putArray("marks");
                List<String> chosen = new ArrayList<>();
                for (String mark : MARKS) {
                    if (random.nextInt(3) == 0) {
                        chosen.add(mark);
                    }
                }
                if (random.nextInt(4) == 0) {
                    java.util.Collections.shuffle(chosen, random);
                }
                for (String mark : chosen) {
                    ObjectNode m = marks.addObject().put("type", mark);
                    if ("link".equals(mark)) {
                        m.putObject("attrs").put("href", HREFS[random.nextInt(HREFS.length)]);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- TASK-148, F5: run time and stack depth of every line form

    /** About the longest text one block of a wiki version can hold: the version has at most 1 MiB. */
    private static final int LONG = 900_000;
    private static final Duration BOUND = Duration.ofSeconds(20);

    private static String paragraph(String text) {
        return "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(text) + "}]}]";
    }

    private static String run(String piece, int length) {
        return piece.repeat(Math.max(1, length / piece.length()));
    }

    /**
     * Every line form of the reader with a long single line the wiki takes (TASK-148, F5): an indented paragraph of repeated rule
     * characters (the case of the report), a heading, a list item, a quote, a numbered line and a code mark with long runs of white
     * space. The writer gives back exactly the block, without a stack overflow and in bounded time; a quadratic reader would take
     * many minutes, a recursive one ends with {@link StackOverflowError}.
     */
    @Test
    void longValidLinesOfEveryFormAreWrittenExactlyInBoundedTime() {
        List<String> cases = List.of(
            paragraph("   " + run("- ", LONG) + "x"),
            paragraph("   " + run("_ ", LONG) + "x"),
            paragraph("   " + run("- ", LONG)),
            paragraph("   " + run("_\t", LONG / 2)),
            paragraph("a" + " ".repeat(LONG) + "b"),
            paragraph("1." + " ".repeat(LONG) + "x"),
            paragraph(" ".repeat(3) + "#" + " ".repeat(LONG) + "#"),
            paragraph("   ```" + " ".repeat(LONG) + "x y"),
            "[{\"type\":\"heading\",\"attrs\":{\"level\":2},\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString("a" + " ".repeat(LONG) + "b")
                + "}]}]",
            "[{\"type\":\"heading\",\"attrs\":{\"level\":1},\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString("a" + run(" #", LONG) + " x")
                + "}]}]",
            "[{\"type\":\"bulletList\",\"content\":[{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":"
                + JSON.writeValueAsString("x" + " ".repeat(LONG) + "y") + "}]}]}]}]",
            "[{\"type\":\"blockquote\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":"
                + JSON.writeValueAsString(run("- ", LONG) + "x") + "}]}]}]",
            "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString("a" + " ".repeat(LONG) + "b")
                + ",\"marks\":[{\"type\":\"code\"}]}]}]");
        for (String json : cases) {
            List<JsonNode> blocks = normalized(json);
            assertTimeoutPreemptively(BOUND, () -> unchanged(blocks), () -> "line of " + json.substring(0, 60));
        }
    }

    /**
     * Every line form and inline form in an answer of the model, each one long line (TASK-148, F5): the reader refuses or takes it
     * in bounded time, at the end of the execution and at the fetch, and nothing but {@link WikiMarkdown.Invalid} leaves it.
     */
    @Test
    void longAnswersOfEveryFormAreReadInBoundedTimeWithoutAnotherError() {
        StringBuilder nested = new StringBuilder();
        for (int depth = 0; depth < 1500; depth++) {
            nested.append("  ".repeat(depth)).append("- a\n");
        }
        List<String> answers = List.of(
            "```" + " ".repeat(LONG) + "x y",
            "~~~" + " ".repeat(LONG) + "`",
            "# a" + " ".repeat(LONG) + "b",
            "# a" + run(" \t", LONG) + "#b",
            "-" + run(" -", LONG) + " x",
            "*" + run(" *", LONG) + " x",
            "_" + run("\t_", LONG),
            "-" + " ".repeat(LONG) + "x",
            "1)" + " ".repeat(LONG) + "x",
            ">" + run(" >", LONG),
            " ".repeat(LONG) + "[[BLOCK-1]]" + " ".repeat(LONG) + "x",
            "[".repeat(LONG),
            run("[a](", LONG),
            run("[a]", LONG),
            run("a * ", LONG),
            run("**a ", LONG),
            run("`a", LONG),
            run("\\", LONG),
            run("\\\n", LONG) + "x",
            "a " + " ".repeat(LONG) + "\u0085b",
            nested.toString());
        for (String answer : answers) {
            assertTimeoutPreemptively(BOUND, () -> {
                WikiMarkdown.problem(answer, List.of());
                try {
                    WikiMarkdown.read(answer, List.of());
                } catch (WikiMarkdown.Invalid refused) {
                    // a refusal is a correct answer; only another error or a long run time is not
                }
            }, () -> "answer " + answer.substring(0, Math.min(40, answer.length())).replace("\n", "\\n"));
        }
    }

    /**
     * The scans of heading, rule and fence decide every short line exactly like the patterns they replace (TASK-148, F5), read
     * with UNIX_LINES, so only their run time changed: all lines up to length 6 over the characters that matter.
     */
    @Test
    void theScansOfHeadingRuleAndFenceDecideLikeThePatternsTheyReplace() {
        java.util.regex.Pattern heading = java.util.regex.Pattern.compile("^ {0,3}(#{1,6})[ \\t]+(.*?)(?:[ \\t]+#+)?[ \\t]*$",
            java.util.regex.Pattern.UNIX_LINES);
        java.util.regex.Pattern rule = java.util.regex.Pattern.compile("^ {0,3}([-*_])(?:[ \\t]*\\1){2,}[ \\t]*$", java.util.regex.Pattern.UNIX_LINES);
        java.util.regex.Pattern fence = java.util.regex.Pattern.compile("^ {0,3}(```+|~~~+)[ \\t]*([^`\\s]*)[ \\t]*$", java.util.regex.Pattern.UNIX_LINES);
        char[] alphabet = {' ', '\t', '#', '-', '*', '_', '`', '~', 'a', '\f'};
        int checked = 0;
        for (int length = 0; length <= 6; length++) {
            int[] digits = new int[length];
            while (true) {
                StringBuilder line = new StringBuilder();
                for (int digit : digits) {
                    line.append(alphabet[digit]);
                }
                String text = line.toString();
                Matcher h = heading.matcher(text);
                WikiMarkdown.HeadingLine scanned = WikiMarkdown.heading(text);
                assertEquals(h.matches() ? h.group(1).length() + "|" + h.group(2) : null,
                    scanned == null ? null : scanned.level() + "|" + scanned.text(), "heading " + text);
                assertEquals(rule.matcher(text).matches(), WikiMarkdown.rule(text), "rule " + text);
                Matcher f = fence.matcher(text);
                WikiMarkdown.FenceLine fenced = WikiMarkdown.fence(text);
                assertEquals(f.matches() ? f.group(1) + "|" + f.group(2) : null,
                    fenced == null ? null : fenced.marker() + "|" + fenced.info(), "fence " + text);
                checked++;
                int at = length - 1;
                while (at >= 0 && digits[at] == alphabet.length - 1) {
                    digits[at--] = 0;
                }
                if (at < 0) {
                    break;
                }
                digits[at]++;
            }
        }
        assertEquals(1_111_111, checked);
    }

    // ---------------------------------------------------------------- TASK-149, F5: no conversion of unchecked text

    /** The Greek capital sigma, the letter whose lower case depends on its surroundings (final sigma). */
    private static final String SIGMA_LETTER = "\u03A3";
    private static final int SIGMAS = 90_000;
    private static final Duration SIGMA_BOUND = Duration.ofSeconds(5);

    private static String sigmas() {
        return SIGMA_LETTER.repeat(SIGMAS);
    }

    /**
     * The language of a code fence is decided by length and characters before anything is converted (F5): at most 20 characters of
     * letters of ASCII, digits, plus, hash and minus, lowered by hand. Letters that only look like ASCII (the Kelvin sign, a
     * dotted capital I, Cyrillic) are no language, and a line the size of the document is refused after 21 characters.
     */
    @Test
    void theLanguageOfACodeFenceIsCheckedByLengthAndCharactersBeforeAnyConversion() {
        assertEquals("java", WikiMarkdown.codeLanguage("Java"));
        assertEquals("c++", WikiMarkdown.codeLanguage("C++"));
        assertEquals("c#", WikiMarkdown.codeLanguage("C#"));
        assertEquals("x-1", WikiMarkdown.codeLanguage("X-1"));
        assertEquals("abcdefghijklmnopqrst", WikiMarkdown.codeLanguage("ABCDEFGHIJKLMNOPQRST"));
        assertNull(WikiMarkdown.codeLanguage("ABCDEFGHIJKLMNOPQRSTU"), "21 characters");
        assertNull(WikiMarkdown.codeLanguage(""));
        for (String refused : List.of("ja va", "ja_va", "java\t", "\u212Aotlin", "\u0130", "j\u0430va", SIGMA_LETTER, "\u03C2", "j\u00E4va", "\uD83D\uDE00")) {
            assertNull(WikiMarkdown.codeLanguage(refused), "no language: " + refused);
        }
        assertTimeoutPreemptively(SIGMA_BOUND, () -> {
            assertNull(WikiMarkdown.codeLanguage(sigmas()));
            assertNull(WikiMarkdown.codeLanguage("a".repeat(LONG)));
        });
    }

    /**
     * The scheme {@code wiki:} of a link is found after white space in any case by comparing five characters (F5); the rest of the
     * address, however long, is neither lowered nor copied.
     */
    @Test
    void theWikiSchemeOfALinkIsFoundByFiveCharactersWithoutConvertingTheAddress() {
        for (String found : List.of("wiki:x", "WIKI:x", "Wiki:", " \t Wiki:abc", "\u001Cwiki:x", "\u2003wiki:x", "wiki:" + sigmas(), " ".repeat(LONG) + "wiki:x")) {
            assertTimeoutPreemptively(SIGMA_BOUND, () -> assertTrue(WikiMarkdown.startsWithWikiScheme(found), "scheme in " + found.substring(0, Math.min(12, found.length()))));
        }
        for (String other : List.of("", "wiki", "wik:", "xwiki:", "https://wiki:", "\u00A0wiki:x", "w iki:", "wiki;x", sigmas() + "wiki:", sigmas())) {
            assertTimeoutPreemptively(SIGMA_BOUND, () -> assertTrue(!WikiMarkdown.startsWithWikiScheme(other), "no scheme in " + other.substring(0, Math.min(12, other.length()))));
        }
    }

    /**
     * Every place where the wiki reader or writer meets text of the model or of a page in bounded time, with a line of 90,000 Greek
     * capital sigmas in it (F5). The block the writer makes comes back exactly; an answer is read or refused by the strict reader in
     * bounded time. The class of the finding is the conversion of text that length and characters were not checked for, so every
     * form that has a text position is a case: code fence, link target and text, marks, heading, lists, quote, placeholder look
     * alikes.
     */
    @Test
    void aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace() {
        String sigmas = sigmas();
        List<String> written = List.of(
            paragraph(sigmas),
            paragraph("wiki:" + sigmas),
            paragraph("[[BLOCK-1]]" + sigmas),
            paragraph(sigmas + "[[IMAGE-1]]"),
            "[{\"type\":\"heading\",\"attrs\":{\"level\":2},\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + "}]}]",
            "[{\"type\":\"bulletList\",\"content\":[{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":"
                + JSON.writeValueAsString(sigmas) + "}]}]}]}]",
            "[{\"type\":\"orderedList\",\"attrs\":{\"start\":1},\"content\":[{\"type\":\"listItem\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":"
                + JSON.writeValueAsString(sigmas) + "}]}]}]}]",
            "[{\"type\":\"blockquote\",\"content\":[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + "}]}]}]",
            "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + ",\"marks\":[{\"type\":\"bold\"}]}]}]",
            "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + ",\"marks\":[{\"type\":\"italic\"}]}]}]",
            "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + ",\"marks\":[{\"type\":\"code\"}]}]}]",
            "[{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas)
                + ",\"marks\":[{\"type\":\"link\",\"attrs\":{\"href\":\"https://example.org/a\"}}]}]}]",
            "[{\"type\":\"codeBlock\",\"attrs\":{\"language\":\"text\"},\"content\":[{\"type\":\"text\",\"text\":" + JSON.writeValueAsString(sigmas) + "}]}]");
        for (String json : written) {
            List<JsonNode> blocks = normalized(json);
            assertTimeoutPreemptively(SIGMA_BOUND, () -> unchanged(blocks), () -> "written " + json.substring(0, 70));
        }
        List<String> answers = List.of(
            "```" + sigmas,
            "```" + sigmas + "\nx\n```",
            "```Java\n" + sigmas + "\n```",
            "[a](" + sigmas + ")",
            "[a](  WIKI:" + sigmas + ")",
            "[a](" + sigmas + "wiki:x)",
            "[" + sigmas + "](https://example.org/a)",
            "[" + sigmas + "](wiki:x)",
            "*" + sigmas + "*",
            "**" + sigmas + "**",
            "`" + sigmas + "`",
            "# " + sigmas,
            "- " + sigmas,
            "1. " + sigmas,
            "> " + sigmas,
            "[[BLOCK-1]]" + sigmas,
            "[[IMAGE-1]]\n\n" + sigmas + "[[IMAGE-1]]",
            run(SIGMA_LETTER + "[[LINK-1]]", SIGMAS),
            run("* " + SIGMA_LETTER + " ", SIGMAS),
            run("[" + SIGMA_LETTER + "](" + SIGMA_LETTER + ")", SIGMAS));
        for (String answer : answers) {
            assertTimeoutPreemptively(SIGMA_BOUND, () -> {
                WikiMarkdown.problem(answer, List.of("[[IMAGE-1]]", "[[BLOCK-1]]"));
                try {
                    WikiMarkdown.read(answer, List.of());
                } catch (WikiMarkdown.Invalid refused) {
                    // a refusal is a correct answer; only another error or a long run time is not
                }
            }, () -> "answer " + answer.substring(0, Math.min(30, answer.length())).replace("\n", "\\n"));
        }
    }

    /** What a fence with a language makes of the block, and what a long line makes of it (F5): the same node, null for no language. */
    @Test
    void theLanguageOfAFenceInTheAnswerIsKeptOrDropped() {
        assertEquals("java", WikiMarkdown.read("```Java\nx\n```", List.of()).get(0).get("attrs").get("language").asString());
        assertTrue(WikiMarkdown.read("```" + sigmas() + "\nx\n```", List.of()).get(0).get("attrs").get("language").isNull());
        assertTrue(WikiMarkdown.read("```\u212Aotlin\nx\n```", List.of()).get(0).get("attrs").get("language").isNull());
        assertTrue(WikiMarkdown.read("```ABCDEFGHIJKLMNOPQRSTU\nx\n```", List.of()).get(0).get("attrs").get("language").isNull());
    }

    // ---------------------------------------------------------------- TASK-147, F6 and F8: one catalog for the end and the fetch

    private record Answer(String name, String text, String code) {
    }

    /**
     * The source of every answer below: an image, a paragraph with a link to a wiki page and a code block. Each answer goes through
     * the check at the end of the execution ({@code problem}) and through the reading at the fetch ({@code read} and the schema),
     * and both must give the same code.
     */
    @Test
    void theEndAndTheFetchJudgeEveryAnswerAlike() {
        String json = "[" + IMAGE + ",{\"type\":\"paragraph\",\"content\":[{\"type\":\"text\",\"text\":\"Siehe \"}," + WIKI_LINK + "]},"
            + "{\"type\":\"codeBlock\",\"attrs\":{\"language\":\"text\"},\"content\":[{\"type\":\"text\",\"text\":\"DEMO-42\"}]}]";
        WikiMarkdown.Text source = WikiMarkdown.write(normalized(json));
        assertEquals("[[IMAGE-1]]\n\nSiehe [[LINK-1]]\n\n[[BLOCK-1]]", source.markdown());
        String changed = WikiMarkdown.PLACEHOLDERS_CHANGED;
        List<Answer> catalog = List.of(
            new Answer("unchanged", source.markdown(), null),
            new Answer("moved and rewritten", "Kurz: **[[LINK-1]]**.\n\n[[BLOCK-1]]\n\n[[IMAGE-1]]", null),
            new Answer("escaped look alike", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] und \\[\\[IMAGE-2\\]\\]\n\n[[BLOCK-1]]", null),
            new Answer("missing", "[[IMAGE-1]]\n\nSiehe dort\n\n[[BLOCK-1]]", changed),
            new Answer("doubled", "[[IMAGE-1]]\n\n[[IMAGE-1]]\n\nSiehe [[LINK-1]]\n\n[[BLOCK-1]]", changed),
            new Answer("new", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [[LINK-2]]\n\n[[BLOCK-1]]", changed),
            new Answer("block inside a line", "Bild [[IMAGE-1]] hier\n\nSiehe [[LINK-1]]\n\n[[BLOCK-1]]", changed),
            new Answer("block inside a quote", "> [[IMAGE-1]]\n\nSiehe [[LINK-1]]\n\n[[BLOCK-1]]", changed),
            new Answer("block inside a heading", "## [[BLOCK-1]]\n\n[[IMAGE-1]]\n\nSiehe [[LINK-1]]", changed),
            new Answer("new in inline code", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] `[[IMAGE-2]]`\n\n[[BLOCK-1]]", changed),
            new Answer("doubled in inline code", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] `[[LINK-1]]`\n\n[[BLOCK-1]]", changed),
            new Answer("new in a code block", "[[IMAGE-1]]\n\nSiehe [[LINK-1]]\n\n```\n[[IMAGE-9]]\n```\n\n[[BLOCK-1]]", changed),
            new Answer("doubled in a code block", "[[IMAGE-1]]\n\nSiehe [[LINK-1]]\n\n```\n[[BLOCK-1]]\n```\n\n[[BLOCK-1]]", changed),
            new Answer("in an address", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [hier](https://example.org/[[TEXT-1]])\n\n[[BLOCK-1]]", changed),
            new Answer("half escaped", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] \\[[IMAGE-1]]\n\n[[BLOCK-1]]", changed),
            new Answer("long number", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [[TEXT-1234567]]\n\n[[BLOCK-1]]", changed),
            new Answer("leading zero", "[[IMAGE-01]]\n\nSiehe [[LINK-1]]\n\n[[BLOCK-1]]", changed),
            new Answer("new link to a wiki page", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [x](wiki:22222222-2222-2222-2222-222222222222)\n\n[[BLOCK-1]]",
                "ai.invalid_output"),
            new Answer("link the wiki refuses", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [x](ftp://example.org/datei)\n\n[[BLOCK-1]]", "ai.invalid_output"),
            new Answer("script address", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [x](javascript:alert)\n\n[[BLOCK-1]]", "ai.invalid_output"),
            new Answer("allowed address", "[[IMAGE-1]]\n\nSiehe [[LINK-1]] [Mail](mailto:hilfe@example.org)\n\n[[BLOCK-1]]", null));
        for (Answer answer : catalog) {
            assertEquals(answer.code(), WikiMarkdown.problem(answer.text(), tokens(source)), "end: " + answer.name());
            String fetched;
            try {
                ArrayNode blocks = WikiMarkdown.read(answer.text(), source.placeholders());
                ObjectNode doc = JsonNodeFactory.instance.objectNode().put("type", "doc");
                doc.set("content", blocks);
                WikiDocument.check(doc);
                fetched = null;
            } catch (WikiMarkdown.Invalid refused) {
                fetched = refused.code();
            } catch (WikiDocument.Invalid refused) {
                fetched = "ai.invalid_output";
            }
            assertEquals(answer.code(), fetched, "fetch: " + answer.name());
        }
    }
}
