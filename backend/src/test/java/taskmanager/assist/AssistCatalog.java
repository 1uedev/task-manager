package taskmanager.assist;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The shared case catalog contracts/cases/assist-routes.json for the server tests (TASK-148, TASK-149): reading it, the texts it
 * describes and the comparison of an answer with what a case expects. The stand in of the browser tests reads the same file.
 */
final class AssistCatalog {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private AssistCatalog() {
    }

    static JsonNode read() {
        try {
            return JSON.readTree(Files.readString(Path.of("..", "contracts", "cases", "assist-routes.json")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The catalog of the inputs of every route (path variables, query parameters, bodies): contracts/cases/assist-inputs.json. */
    static JsonNode inputs() {
        try {
            return JSON.readTree(Files.readString(Path.of("..", "contracts", "cases", "assist-inputs.json")));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final java.util.regex.Pattern PLACEHOLDER = java.util.regex.Pattern.compile("\\{([a-zA-Z]+)(?::([a-z]+))?}");

    /**
     * Fills the placeholders of a request line of the input catalog: {@code {name}} is the value; a modifier writes it in another
     * form: upper (upper case), spaced (between two encoded spaces), padded (after three zeros), long (after one more zero), nbsp (after an encoded no break space), arabic (the digits of a number in Arabic-Indic digits), hex (a
     * number as 0x and hexadecimal), split (a number, an encoded space and a zero).
     */
    static String fill(String template, Map<String, String> values) {
        java.util.regex.Matcher found = PLACEHOLDER.matcher(template);
        StringBuilder out = new StringBuilder();
        while (found.find()) {
            String value = values.get(found.group(1));
            if (value == null) {
                throw new IllegalStateException("a placeholder of the input catalog is not filled: " + found.group());
            }
            String modifier = found.group(2) == null ? "" : found.group(2);
            String written = switch (modifier) {
                case "" -> value;
                case "upper" -> value.toUpperCase(java.util.Locale.ROOT);
                case "spaced" -> "%20" + value + "%20";
                case "padded" -> "000" + value;
                case "long" -> "0" + value;
                case "nbsp" -> "%C2%A0" + value;
                case "arabic" -> value.chars().mapToObj(c -> "%D9%A" + (char) ('0' + (c - '0'))).collect(java.util.stream.Collectors.joining());
                case "hex" -> "0x" + Long.toHexString(Long.parseLong(value));
                case "split" -> value + "%200";
                default -> throw new IllegalStateException("a modifier of the input catalog is unknown: " + found.group());
            };
            found.appendReplacement(out, java.util.regex.Matcher.quoteReplacement(written));
        }
        found.appendTail(out);
        return out.toString();
    }

    /**
     * The body of a case of the input catalog with its placeholders filled: a string value {@code "{name}"} becomes the number of
     * the value. The literal numbers of the catalog stay as written, so {@code 1.0} is sent as 1.0.
     */
    static JsonNode body(JsonNode body, Map<String, String> values) {
        JsonNode copy = body.deepCopy();
        return replace(copy, values);
    }

    private static JsonNode replace(JsonNode node, Map<String, String> values) {
        if (node.isString()) {
            String text = node.asString();
            for (Map.Entry<String, String> entry : values.entrySet()) {
                if (text.equals("{" + entry.getKey() + "}") && entry.getValue().matches("-?[0-9]+")) {
                    return JSON.getNodeFactory().numberNode(Long.parseLong(entry.getValue()));
                }
            }
            return node;
        }
        if (node instanceof ObjectNode object) {
            Map<String, JsonNode> changed = new LinkedHashMap<>();
            object.properties().forEach(property -> changed.put(property.getKey(), replace(property.getValue(), values)));
            changed.forEach(object::set);
            return object;
        }
        if (node instanceof ArrayNode array) {
            for (int at = 0; at < array.size(); at++) {
                array.set(at, replace(array.get(at), values));
            }
        }
        return node;
    }

    /** A text of the catalog: a string, or {@code around} + {@code times} times {@code repeat} + {@code around}. */
    static String spec(JsonNode text) {
        if (text.isString()) {
            return text.asString();
        }
        String around = text.has("around") ? text.get("around").asString() : "";
        return around + text.get("repeat").asString().repeat(text.get("times").asInt()) + around;
    }

    /** The status and code of an answer next to what the case expects, and its violations when the case names them; null when they agree. */
    static String disagreement(String name, JsonNode expected, int status, String code, List<String> violations, String body) {
        int wantedStatus = expected.get("status").asInt();
        String wantedCode = expected.get("code").isNull() ? null : expected.get("code").asString();
        String actual = status >= 400 ? code : null;
        if (status == wantedStatus && Objects.equals(wantedCode, actual)) {
            JsonNode named = expected.get("violations");
            if (named != null) {
                List<String> wanted = new ArrayList<>();
                named.forEach(v -> wanted.add(v.asString()));
                if (!wanted.equals(violations)) {
                    return name + ": violations " + violations + " instead of " + wanted;
                }
            }
            return null;
        }
        return name + ": " + status + " " + actual + " instead of " + wantedStatus + " " + wantedCode + " (" + body + ")";
    }

    /** What a route answered to a case of the input catalog. */
    record Answer(int status, String code, List<String> violations, String body) {
    }

    /** The answer of a route read leniently: a body that is no JSON, or has no code, has none (a refusal of the server before the application). */
    static Answer answer(int status, String body) {
        String code = null;
        List<String> violations = new ArrayList<>();
        try {
            JsonNode json = JSON.readTree(body);
            if (json.has("code") && json.get("code").isString()) {
                code = json.get("code").asString();
            }
            if (json.has("violations") && json.get("violations").isArray()) {
                json.get("violations").forEach(v -> violations.add(v.asString()));
            }
        } catch (RuntimeException e) {
            code = null;
        }
        return new Answer(status, code, violations, body);
    }

    /** Sends one case of the input catalog and returns the answer; it may wait for a started execution to end. */
    @FunctionalInterface
    interface Sender {
        Answer send(JsonNode expected) throws InterruptedException;
    }

    /**
     * Runs every case of one group of contracts/cases/assist-inputs.json and returns where the answer differs from the catalog. A
     * case without an expectation only records what the server answered, in target/assist-inputs-observed-GROUP.json, and counts
     * as a failure, so a new case gets its expectation from the answer of the server on purpose (TASK-149, F6).
     */
    static List<String> inputFailures(String group, Sender sender) throws InterruptedException {
        List<String> failures = new ArrayList<>();
        Map<String, Object> observed = new LinkedHashMap<>();
        int run = 0;
        for (JsonNode expected : inputs().get("cases")) {
            if (!expected.get("group").asString().equals(group)) {
                continue;
            }
            run++;
            String name = group + " " + expected.get("case").asString();
            Answer answer = sender.send(expected);
            if (!expected.has("status")) {
                Map<String, Object> seen = new LinkedHashMap<>();
                seen.put("status", answer.status());
                seen.put("code", answer.status() >= 400 ? answer.code() : null);
                if (!answer.violations().isEmpty()) {
                    seen.put("violations", answer.violations());
                }
                observed.put(expected.get("case").asString(), seen);
                continue;
            }
            String disagreement = disagreement(name, expected, answer.status(), answer.status() >= 400 ? answer.code() : null, answer.violations(), answer.body());
            if (disagreement != null) {
                failures.add(disagreement);
            }
        }
        if (!observed.isEmpty()) {
            try {
                Files.createDirectories(Path.of("target"));
                Files.writeString(Path.of("target", "assist-inputs-observed-" + group + ".json"), JSON.writeValueAsString(observed));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            failures.add(observed.size() + " cases of " + group + " have no expectation yet; the answers are in target/assist-inputs-observed-" + group + ".json");
        }
        if (run == 0) {
            failures.add("the input catalog has no case of the group " + group);
        }
        return failures;
    }

    /** What a route answered to a raw request: status, code, the sorted methods of the Allow header and whether a body came. */
    record RawAnswer(int status, String code, List<String> allow, boolean empty, String body, String media) {
        /** The media type of the answer without parameters, lower case, or null when the answer has none (TASK-155, F6). */
        static String mediaOf(String contentType) {
            if (contentType == null || contentType.isBlank()) {
                return null;
            }
            return contentType.split(";")[0].strip().toLowerCase(java.util.Locale.ROOT);
        }

        /** The number of entries of {@code runs} in a JSON answer, or -1 when the answer has no such list. */
        int runs() {
            try {
                JsonNode json = JSON.readTree(body);
                return json.has("runs") && json.get("runs").isArray() ? json.get("runs").size() : -1;
            } catch (RuntimeException e) {
                return -1;
            }
        }

        /**
         * Whether the {@code next} cursor of a JSON answer is exactly the start time and the identifier of the last run of the page,
         * joined by an underscore (TASK-157, F6): the position the next page continues from, not only that one is named.
         */
        boolean nextIsLast() {
            try {
                JsonNode json = JSON.readTree(body);
                if (!json.has("next") || json.get("next").isNull() || !json.has("runs") || json.get("runs").isEmpty()) {
                    return false;
                }
                JsonNode last = json.get("runs").get(json.get("runs").size() - 1);
                return json.get("next").asString().equals(last.get("startedAt").asString() + "_" + last.get("id").asString());
            } catch (RuntimeException e) {
                return false;
            }
        }

        /** Whether the first run of a JSON answer is the run with this identifier (TASK-158, F6); false without one. */
        boolean firstIs(String id) {
            try {
                JsonNode json = JSON.readTree(body);
                return id != null && json.has("runs") && json.get("runs").size() > 0 && json.get("runs").get(0).get("id").asString().equals(id);
            } catch (RuntimeException e) {
                return false;
            }
        }

        /** Whether a JSON answer with {@code runs} names a next page. */
        boolean more() {
            try {
                JsonNode json = JSON.readTree(body);
                return json.has("next") && !json.get("next").isNull();
            } catch (RuntimeException e) {
                return false;
            }
        }
    }

    /** Sends one raw case of the input catalog (method, header lines, body bytes) and returns the answer. */
    @FunctionalInterface
    interface RawSender {
        RawAnswer send(JsonNode expected) throws InterruptedException;
    }

    /** The bytes of the body of a raw case: {@code body} as UTF-8 text, {@code bodyBase64} as bytes, else none. */
    static byte[] rawBody(JsonNode expected) {
        if (expected.has("bodyBase64")) {
            return java.util.Base64.getDecoder().decode(expected.get("bodyBase64").asString());
        }
        return expected.has("body") ? expected.get("body").asString().getBytes(java.nio.charset.StandardCharsets.UTF_8) : null;
    }

    /** The sorted methods of an Allow header, or an empty list without one. */
    static List<String> allow(String header) {
        if (header == null || header.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(header.split(",")).map(String::strip).filter(m -> !m.isEmpty()).sorted().toList();
    }

    /** The highest identifier a cursor can carry, so that a row at the very instant of the cursor lies before it. */
    private static final String HIGHEST_ID = "ffffffff-ffff-4fff-bfff-ffffffffffff";

    /**
     * TASK-150 (F6): runs every raw case of one group ({@code raw} of contracts/cases/assist-inputs.json) and returns where the answer
     * differs from the catalog in status, code, Allow header or the presence of a body. A case without an expectation records what
     * the server answered in target/assist-raw-observed-GROUP.json and counts as a failure.
     */
    static List<String> rawFailures(String group, RawSender sender) throws InterruptedException {
        List<String> failures = new ArrayList<>();
        Map<String, Object> observed = new LinkedHashMap<>();
        int run = 0;
        for (JsonNode expected : inputs().get("raw")) {
            if (!expected.get("group").asString().equals(group)) {
                continue;
            }
            run++;
            String name = group + " raw " + expected.get("case").asString();
            // TASK-158, F6: a path may name the cursor of the newest run plus some nanoseconds, {newestPlusNns}; the newest run is read
            // through the same sender, so server and stand in compare a cursor with the row it was taken from. H6 of the separate
            // review: {newestMinusNns} is the instant of the newest run minus N nanoseconds with the highest identifier, so the newest
            // row itself lies before the cursor exactly when the instant rounds to its own microsecond or later.
            String newest = null;
            java.util.regex.Matcher cursor = java.util.regex.Pattern.compile("\\{newest(Plus|HighPlus|Minus)(\\d+)ns\\}").matcher(expected.get("path").asString());
            if (cursor.find()) {
                tools.jackson.databind.node.ObjectNode probe = JSON.createObjectNode();
                probe.put("method", "GET");
                probe.put("path", "/api/v1/ai/admin/runs?limit=1");
                JsonNode first = JSON.readTree(sender.send(probe).body()).get("runs").get(0);
                newest = first.get("id").asString();
                boolean minus = cursor.group(1).equals("Minus");
                // {newestHighPlusNns}: after the newest run with the highest identifier, a position whose identifier is larger than the
                // row's (TASK-159, H3 of the separate review: the row stays for every position from 500 ns before it on).
                boolean high = !cursor.group(1).equals("Plus");
                long nanos = Long.parseLong(cursor.group(2));
                expected = ((tools.jackson.databind.node.ObjectNode) expected.deepCopy()).put("path", expected.get("path").asString().replace(cursor.group(),
                    java.time.Instant.parse(first.get("startedAt").asString()).plusNanos(minus ? -nanos : nanos) + "_" + (high ? HIGHEST_ID : newest)));
            }
            RawAnswer answer = sender.send(expected);
            String code = answer.status() >= 400 ? answer.code() : null;
            if (!expected.has("status")) {
                Map<String, Object> seen = new LinkedHashMap<>();
                seen.put("status", answer.status());
                seen.put("code", code);
                seen.put("allow", answer.allow());
                seen.put("empty", answer.empty());
                seen.put("media", answer.media());
                seen.put("runs", answer.runs());
                seen.put("more", answer.more());
                seen.put("nextIsLast", answer.nextIsLast());
                seen.put("firstIsNewest", answer.firstIs(newest));
                observed.put(expected.get("case").asString(), seen);
                continue;
            }
            List<String> wantedAllow = new ArrayList<>();
            expected.get("allow").forEach(v -> wantedAllow.add(v.asString()));
            String wantedCode = expected.get("code").isNull() ? null : expected.get("code").asString();
            // TASK-155, F6: a case may also name the media type of the answer, the number of runs of a page and whether a next page follows.
            boolean differs = expected.has("media") && !Objects.equals(answer.media(), expected.get("media").isNull() ? null : expected.get("media").asString())
                || expected.has("runs") && answer.runs() != expected.get("runs").asInt()
                || expected.has("more") && answer.more() != expected.get("more").asBoolean()
                || expected.has("nextIsLast") && answer.nextIsLast() != expected.get("nextIsLast").asBoolean()
                || expected.has("firstIsNewest") && answer.firstIs(newest) != expected.get("firstIsNewest").asBoolean();
            if (differs || answer.status() != expected.get("status").asInt() || !Objects.equals(code, wantedCode) || !wantedAllow.equals(answer.allow())
                || answer.empty() != expected.get("empty").asBoolean()) {
                failures.add(name + ": " + answer.status() + " " + code + " allow " + answer.allow() + " empty " + answer.empty() + " instead of "
                    + expected.get("status").asInt() + " " + wantedCode + " allow " + wantedAllow + " empty " + expected.get("empty").asBoolean()
                    + " media " + answer.media() + " (wanted " + (expected.has("media") ? expected.get("media") : "any") + ") runs " + answer.runs() + " (wanted "
                    + (expected.has("runs") ? expected.get("runs") : "any") + ") next is the last run " + answer.nextIsLast() + " (wanted "
                    + (expected.has("nextIsLast") ? expected.get("nextIsLast") : "any") + ") first run is the newest " + answer.firstIs(newest) + " (wanted "
                    + (expected.has("firstIsNewest") ? expected.get("firstIsNewest") : "any") + ") more " + answer.more() + " (wanted " + (expected.has("more") ? expected.get("more") : "any")
                    + ") (" + answer.body() + ")");
            }
        }
        if (!observed.isEmpty()) {
            try {
                Files.createDirectories(Path.of("target"));
                Files.writeString(Path.of("target", "assist-raw-observed-" + group + ".json"), JSON.writeValueAsString(observed));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
            failures.add(observed.size() + " raw cases of " + group + " have no expectation yet; the answers are in target/assist-raw-observed-" + group + ".json");
        }
        if (run == 0) {
            failures.add("the input catalog has no raw case of the group " + group);
        }
        return failures;
    }
}
