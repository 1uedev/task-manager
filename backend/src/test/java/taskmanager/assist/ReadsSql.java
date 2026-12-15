package taskmanager.assist;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TASK-158, F2.3 (Codex report on TASK-157): the tables a statement reads and writes, found by reading the SQL as a language and not
 * as text. The text is cut into tokens first (words folded to lower case, quoted names kept as written, string literals including
 * dollar quoting and nested comments dropped), then read by structure: every {@code from} list with its joins and comma separated
 * references, a table reference with schema, alias, column list and sampling, subqueries at any depth wherever they stand, the
 * {@code with} clause with the scope of its names (a name defined by {@code with} hides a table of that name only where it is
 * visible, and never a qualified name), and the targets of {@code insert}, {@code update}, {@code delete}, {@code merge} and
 * {@code select into}. A form the reading cannot classify completely is no silent gap: it throws {@link UnknownForm}, which the
 * report turns into a failure naming the statement.
 *
 * <p>{@link ReadsReportFormsTest} proves the reading against PostgreSQL: every form in every spelling of its table names must give
 * the relations of the plan the server makes for it.
 */
final class ReadsSql {
    private ReadsSql() {
    }

    /** A statement the reading cannot classify completely. */
    static final class UnknownForm extends RuntimeException {
        UnknownForm(String message) {
            super(message);
        }
    }

    enum Kind { QUERY, DML, NEUTRAL, UTILITY }

    /**
     * What a statement does. {@code reads} are the tables read in any part of it, {@code targets} the tables an insert, update,
     * delete or merge changes, {@code created} the table a {@code select into} makes; {@code writes} says that the statement
     * changes something anywhere in its text. {@code calls} are the names (folded to lower case) written right before a parenthesis
     * anywhere in the statement: every function the text can call, plus words that only look like one ({@code in (}, {@code values (}),
     * so a check that looks them up finds at most too many, never too few. {@code unknown} is set (and nothing else) by
     * {@link #safely} for a form not known.
     */
    record Analysis(Kind kind, Set<String> reads, Set<String> targets, Set<String> created, Set<String> calls, boolean writes, boolean setLocal,
            String unknown) {
        /** Every existing table the statement names, read or changed: the relations of the plan of the server. */
        Set<String> tables() {
            Set<String> all = new TreeSet<>(reads);
            all.addAll(targets);
            return all;
        }
    }

    private static final ConcurrentHashMap<String, Analysis> CACHE = new ConcurrentHashMap<>();

    /** The analysis of the statement, or an {@link Analysis} with {@code unknown} set when the form is not known. Cached. */
    static Analysis safely(String sql) {
        Analysis known = CACHE.get(sql);
        if (known != null) {
            return known;
        }
        try {
            return analyze(sql);
        } catch (UnknownForm unknown) {
            Analysis failed = new Analysis(Kind.UTILITY, Set.of(), Set.of(), Set.of(), Set.of(), true, false, unknown.getMessage());
            CACHE.put(sql, failed);
            return failed;
        }
    }

    /** The analysis of the statement; throws {@link UnknownForm} when it cannot be read completely. */
    static Analysis analyze(String sql) {
        Analysis known = CACHE.get(sql);
        if (known != null) {
            if (known.unknown() != null) {
                throw new UnknownForm(known.unknown());
            }
            return known;
        }
        Analysis result = new Reader(tokenize(sql)).analysis();
        CACHE.put(sql, result);
        return result;
    }

    // ------------------------------------------------------------------------------------------------------------------ tokens

    private enum Type { WORD, QUOTED, STRING, NUMBER, PARAM, SYMBOL }

    private record Token(Type type, String text) {
        boolean word(String word) {
            return type == Type.WORD && text.equals(word);
        }

        boolean symbol(String symbol) {
            return type == Type.SYMBOL && text.equals(symbol);
        }

        boolean name() {
            return type == Type.WORD || type == Type.QUOTED;
        }
    }

    /** A line comment runs to the next line feed or carriage return: {@code non_newline [^\n\r]} in the scanner of the server (N2 of the recheck). */
    private static boolean lineEnd(char c) {
        return c == '\n' || c == '\r';
    }

    /**
     * TASK-159, separate review H2: the characters the way the scanner of the server classes them (scan.l): white space is exactly
     * {@code space, tab, newline, carriage return, form feed, vertical tab}; a digit is {@code 0} to {@code 9}; an identifier starts
     * with an ASCII letter, an underscore or <em>any byte from 128 on</em>, so every non ASCII character, also one that Java calls
     * white space ({@code U+3000}) or a digit ({@code U+0660}), is part of a name and never separates two tokens or starts a number.
     */
    private static boolean space(char c) {
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '\f' || c == '\u000b';
    }

    private static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean identifierStart(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_' || c >= 0x80;
    }

    private static boolean identifierPart(char c) {
        return identifierStart(c) || digit(c) || c == '$';
    }

    private static String fold(String word) {
        StringBuilder out = new StringBuilder(word.length());
        for (char c : word.toCharArray()) {
            out.append(c >= 'A' && c <= 'Z' ? (char) (c + 32) : c);
        }
        return out.toString();
    }

    private static List<Token> tokenize(String sql) {
        List<Token> out = new ArrayList<>();
        int n = sql.length();
        int i = 0;
        while (i < n) {
            char c = sql.charAt(i);
            if (space(c)) {
                i++;
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && !lineEnd(sql.charAt(i))) {
                    i++;
                }
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int depth = 1;
                i += 2;
                while (i < n && depth > 0) {
                    if (sql.startsWith("/*", i)) {
                        depth++;
                        i += 2;
                    } else if (sql.startsWith("*/", i)) {
                        depth--;
                        i += 2;
                    } else {
                        i++;
                    }
                }
                if (depth > 0) {
                    throw new UnknownForm("a comment that is not closed");
                }
            } else if (c == '\'') {
                i = string(sql, i, false, true);
                out.add(new Token(Type.STRING, ""));
            } else if (c == '"') {
                StringBuilder name = new StringBuilder();
                i++;
                while (true) {
                    if (i >= n) {
                        throw new UnknownForm("a quoted name that is not closed");
                    }
                    if (sql.charAt(i) == '"') {
                        if (i + 1 < n && sql.charAt(i + 1) == '"') {
                            name.append('"');
                            i += 2;
                            continue;
                        }
                        i++;
                        break;
                    }
                    name.append(sql.charAt(i++));
                }
                out.add(new Token(Type.QUOTED, limit(name.toString())));
            } else if (c == '$') {
                int j = i + 1;
                if (j < n && digit(sql.charAt(j))) {
                    while (j < n && digit(sql.charAt(j))) {
                        j++;
                    }
                    out.add(new Token(Type.PARAM, sql.substring(i, j)));
                    i = j;
                    continue;
                }
                if (j < n && identifierStart(sql.charAt(j))) {
                    while (j < n && (identifierPart(sql.charAt(j)) && sql.charAt(j) != '$')) {
                        j++;
                    }
                }
                if (j < n && sql.charAt(j) == '$') {
                    String tag = sql.substring(i, j + 1);
                    int close = sql.indexOf(tag, j + 1);
                    if (close < 0) {
                        throw new UnknownForm("a dollar quoted string that is not closed");
                    }
                    out.add(new Token(Type.STRING, ""));
                    i = close + tag.length();
                } else {
                    out.add(new Token(Type.SYMBOL, "$"));
                    i++;
                }
            } else if (c == '?') {
                out.add(new Token(Type.PARAM, "?"));
                i++;
            } else if (digit(c)) {
                int j = i;
                while (j < n && (identifierPart(sql.charAt(j)) && sql.charAt(j) != '$' || sql.charAt(j) == '.')) {
                    j++;
                }
                out.add(new Token(Type.NUMBER, sql.substring(i, j)));
                i = j;
            } else if (identifierStart(c)) {
                int j = i;
                while (j < n && identifierPart(sql.charAt(j))) {
                    j++;
                }
                String word = fold(sql.substring(i, j));
                if (j < n && sql.charAt(j) == '\'' && (word.equals("e") || word.equals("b") || word.equals("x") || word.equals("n"))) {
                    // a quote is doubled in a plain, an E and a U& string, and in none of a B and an X string, where the first quote ends
                    // the literal (xb and xh of the scanner have no xqdouble; the next quote then starts a literal of its own)
                    i = string(sql, j, word.equals("e"), !word.equals("b") && !word.equals("x"));
                    out.add(new Token(Type.STRING, ""));
                } else if (j + 1 < n && sql.charAt(j) == '&' && sql.charAt(j + 1) == '\'' && word.equals("u")) {
                    // TASK-159, F3: a backslash has no lexical meaning in a U& string (it is the escape of the second stage), so the
                    // string ends at the next quote that is not doubled; the old reading skipped the character behind a backslash and
                    // could swallow the text that follows a string such as U&'\'.
                    i = string(sql, j + 1, false, true);
                    out.add(new Token(Type.STRING, ""));
                } else if (j + 1 < n && sql.charAt(j) == '&' && sql.charAt(j + 1) == '"' && word.equals("u")) {
                    i = unicodeName(sql, j + 1, out);
                } else {
                    out.add(new Token(Type.WORD, limit(word)));
                    i = j;
                }
            } else if (c == ':' && i + 1 < n && sql.charAt(i + 1) == ':') {
                out.add(new Token(Type.SYMBOL, "::"));
                i += 2;
            } else {
                out.add(new Token(Type.SYMBOL, String.valueOf(c)));
                i++;
            }
        }
        return out;
    }

    /**
     * The index behind the string literal that starts with a quote at {@code from}; a backslash escapes only in an {@code E} string,
     * and a doubled quote stands for one quote in every kind of string but {@code B} and {@code X}.
     * The literal ends at the first quote that is neither doubled nor followed by a continuation ({@link #continuation}): two pieces
     * of the text are one literal for the server when only white space with a line break and comments between them stand there
     * (TASK-160, F2).
     */
    private static int string(String sql, int from, boolean backslash, boolean doubled) {
        return scan(sql, from, backslash, doubled, null);
    }

    /**
     * The one reader of a string literal, for the end of the literal and for its value ({@code value} is {@code null} when only the
     * end matters): every piece of a continued literal is read by this loop, so the end and the value cannot differ, and a rule of
     * the scanner (the doubled quote, the backslash of an {@code E} string, the continuation) is written once.
     */
    private static int scan(String sql, int from, boolean backslash, boolean doubled, StringBuilder value) {
        int n = sql.length();
        int i = from + 1;
        while (i < n) {
            char c = sql.charAt(i);
            if (backslash && c == '\\') {
                if (value != null) {
                    value.append(c);
                    if (i + 1 < n) {
                        value.append(sql.charAt(i + 1));
                    }
                }
                i += 2;
                continue;
            }
            if (c == '\'') {
                if (doubled && i + 1 < n && sql.charAt(i + 1) == '\'') {
                    if (value != null) {
                        value.append('\'');
                    }
                    i += 2;
                    continue;
                }
                int next = continuation(sql, i + 1);
                if (next < 0) {
                    return i + 1;
                }
                i = next;
                continue;
            }
            if (value != null) {
                value.append(c);
            }
            i++;
        }
        throw new UnknownForm("a string that is not closed");
    }

    /**
     * TASK-160, F2: the continuation of a string literal the way the scanner of the server reads it ({@code quotecontinue} in
     * scan.l of PostgreSQL 18, the version of the tests). Behind the closing quote, at {@code from}: any number of blanks (space,
     * tab, form feed, vertical tab) and line comments, then <strong>one line break</strong> (line feed or carriage return), then any
     * number of white space characters (the six of {@link #space}) and line comments that each end in a line break, then a quote. The text between is dropped and the literal
     * goes on behind that quote. Without a line break between (or with a block comment, or any other character) there is no
     * continuation, and two literals stand side by side. A comment that runs to the end of the text without a line break is no
     * continuation either. Returns the index behind the opening quote of the next piece, or {@code -1}. Linear: every character is
     * looked at once, and a failed attempt costs what the white space behind the quote costs.
     *
     * <p>{@code non_newline_space [ \t\f\v]}, {@code newline [\n\r]}, {@code comment --[^\n\r]*},
     * {@code quotecontinue ((non_newline_space | comment)* newline (space+ | comment newline)* ')}. <strong>Named difference:</strong>
     * PostgreSQL 16 takes no vertical tab as white space at all (its {@code space} is {@code [ \t\n\r\f]}); the reading follows 18,
     * and {@code ReadsContinuedLiteralsTest} asks the server it runs on and leaves the shapes with a vertical tab out where the
     * server is older.
     */
    static int continuation(String sql, int from) {
        int n = sql.length();
        int i = from;
        // before the line break: blanks and comments (a comment ends at the line break it runs into)
        while (i < n) {
            char c = sql.charAt(i);
            if (c == ' ' || c == '\t' || c == '\f' || c == '\u000b') {
                i++;
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                i += 2;
                while (i < n && !lineEnd(sql.charAt(i))) {
                    i++;
                }
            } else {
                break;
            }
        }
        if (i >= n || !lineEnd(sql.charAt(i))) {
            return -1;
        }
        i++;
        // behind the line break: any white space, and comments that end in a line break
        while (i < n) {
            char c = sql.charAt(i);
            if (space(c)) {
                i++;
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                int end = i + 2;
                while (end < n && !lineEnd(sql.charAt(end))) {
                    end++;
                }
                if (end >= n) {
                    return -1;
                }
                i = end + 1;
            } else {
                break;
            }
        }
        return i < n && sql.charAt(i) == '\'' ? i + 1 : -1;
    }

    /** The number of string literals the reading finds in the text: the scanner rules (doubled quote, continuation) are tested through it. */
    static long literals(String sql) {
        return tokenize(sql).stream().filter(token -> token.type() == Type.STRING).count();
    }

    /**
     * TASK-159, F3: a name as the server keeps it. PostgreSQL cuts every identifier to 63 bytes of the server encoding (UTF-8 here)
     * at the end of a character, so a call or a table written with a longer name is the one with the cut name.
     */
    static String limit(String name) {
        if (name.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 63) {
            return name;
        }
        StringBuilder cut = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < name.length(); ) {
            int point = name.codePointAt(i);
            int size = new String(Character.toChars(point)).getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            if (bytes + size > 63) {
                break;
            }
            cut.appendCodePoint(point);
            bytes += size;
            i += Character.charCount(point);
        }
        return cut.toString();
    }

    /** The index behind whitespace and comments (also nested ones) from {@code i}. */
    private static int blank(String sql, int i) {
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (space(c)) {
                i++;
            } else if (c == '-' && i + 1 < n && sql.charAt(i + 1) == '-') {
                while (i < n && !lineEnd(sql.charAt(i))) {
                    i++;
                }
            } else if (c == '/' && i + 1 < n && sql.charAt(i + 1) == '*') {
                int depth = 1;
                i += 2;
                while (i < n && depth > 0) {
                    if (sql.startsWith("/*", i)) {
                        depth++;
                        i += 2;
                    } else if (sql.startsWith("*/", i)) {
                        depth--;
                        i += 2;
                    } else {
                        i++;
                    }
                }
                if (depth > 0) {
                    throw new UnknownForm("a comment that is not closed");
                }
            } else {
                return i;
            }
        }
        return i;
    }

    /**
     * TASK-159, F3: a quoted name with Unicode escapes, {@code U&"..."} with an optional {@code UESCAPE 'c'} behind it (whitespace and
     * comments may stand between), read the way the server reads it: {@code ""} is one quote, the escape character followed by
     * four hex digits or by {@code +} and six hex digits is a character, the escape character twice is itself, a UTF-16 surrogate
     * pair is one character, and the name is cut like every identifier. Whatever the server refuses (an escape that is not complete,
     * a lone surrogate, the character zero, a name with no characters, an escape character that is a hex digit, {@code +}, a quote
     * or white space, or one that is not exactly one character) is no name: {@link UnknownForm}, so the statement is refused
     * visibly and never read as a different name. <strong>A named limit</strong> (separate review H1): a {@code UESCAPE} that is
     * followed by an {@code E'...'} string or a dollar quoted string, which the server accepts as the escape character, is not
     * parsed here and refused visibly the same way (the second stage of those strings has rules of its own). Returns the index behind
     * the token(s).
     */
    private static int unicodeName(String sql, int quote, List<Token> out) {
        int n = sql.length();
        StringBuilder raw = new StringBuilder();
        int i = quote + 1;
        while (true) {
            if (i >= n) {
                throw new UnknownForm("a quoted name that is not closed");
            }
            if (sql.charAt(i) == '"') {
                if (i + 1 < n && sql.charAt(i + 1) == '"') {
                    raw.append('"');
                    i += 2;
                    continue;
                }
                i++;
                break;
            }
            raw.append(sql.charAt(i++));
        }
        char escape = '\\';
        int next = blank(sql, i);
        if (sql.regionMatches(true, next, "uescape", 0, 7) && (next + 7 >= n || !identifierPart(sql.charAt(next + 7)))) {
            int open = blank(sql, next + 7);
            if (open >= n || sql.charAt(open) != '\'') {
                throw new UnknownForm("UESCAPE without the character that follows");
            }
            // TASK-160, F2: the value of the literal is that of all its pieces (a continued literal is one literal for the server)
            StringBuilder value = new StringBuilder();
            int close = scan(sql, open, false, true, value);
            String given = value.toString();
            if (given.length() != 1 || given.charAt(0) > 0x7f || Character.digit(given.charAt(0), 16) >= 0 || "+'\"".indexOf(given.charAt(0)) >= 0
                || space(given.charAt(0))) {
                throw new UnknownForm("an invalid Unicode escape character");
            }
            escape = given.charAt(0);
            i = close;
        }
        String name = unescape(raw.toString(), escape);
        if (name.isEmpty()) {
            throw new UnknownForm("a quoted name with no characters");
        }
        out.add(new Token(Type.QUOTED, limit(name)));
        return i;
    }

    /**
     * The second stage of a {@code U&} name, as {@code str_udeescape} of the server does it: the escape character twice is itself;
     * {@code \XXXX} or {@code \+XXXXXX} is a code point; a first UTF-16 half (U+D800 to U+DBFF) must be followed directly by a
     * second half (U+DC00 to U+DFFF), <em>written in either form</em> (a four digit half and a six digit half combine), and a
     * second half without a first one, a first one without a second and anything else between them is invalid; zero and values
     * above U+10FFFF are invalid.
     */
    private static String unescape(String text, char escape) {
        StringBuilder out = new StringBuilder();
        int firstHalf = 0;
        int n = text.length();
        for (int i = 0; i < n; ) {
            char c = text.charAt(i);
            if (c != escape) {
                if (firstHalf != 0) {
                    throw new UnknownForm("a Unicode surrogate pair that is not complete");
                }
                out.append(c);
                i++;
                continue;
            }
            if (i + 1 < n && text.charAt(i + 1) == escape) {
                if (firstHalf != 0) {
                    throw new UnknownForm("a Unicode surrogate pair that is not complete");
                }
                out.append(escape);
                i += 2;
                continue;
            }
            int code;
            int length;
            if (hex(text, i + 1, 4)) {
                code = Integer.parseInt(text.substring(i + 1, i + 5), 16);
                length = 5;
            } else if (i + 1 < n && text.charAt(i + 1) == '+' && hex(text, i + 2, 6)) {
                code = Integer.parseInt(text.substring(i + 2, i + 8), 16);
                length = 8;
            } else {
                throw new UnknownForm("an invalid Unicode escape");
            }
            if (code == 0 || code > 0x10ffff) {
                throw new UnknownForm("an invalid Unicode escape value");
            }
            boolean second = code >= 0xdc00 && code <= 0xdfff;
            if (firstHalf != 0) {
                if (!second) {
                    throw new UnknownForm("an invalid Unicode surrogate pair");
                }
                code = 0x10000 + ((firstHalf & 0x3ff) << 10) + (code & 0x3ff);
                firstHalf = 0;
            } else if (second) {
                throw new UnknownForm("an invalid Unicode surrogate pair");
            }
            if (code >= 0xd800 && code <= 0xdbff) {
                firstHalf = code;
            } else {
                out.appendCodePoint(code);
            }
            i += length;
        }
        if (firstHalf != 0) {
            throw new UnknownForm("a Unicode surrogate pair that is not complete");
        }
        return out.toString();
    }

    private static boolean hex(String text, int from, int count) {
        if (from + count > text.length()) {
            return false;
        }
        for (int i = from; i < from + count; i++) {
            if (Character.digit(text.charAt(i), 16) < 0 || text.charAt(i) > 0x7f) {
                return false;
            }
        }
        return true;
    }

    /**
     * TASK-159, F3: the names written right before a parenthesis in a piece of text that is not a statement, such as the deparsed
     * expressions of a plan; read with the same tokens as a statement, so a name in any spelling is the name the server holds.
     */
    static Set<String> callNames(String text) {
        List<Token> tokens = tokenize(text);
        Set<String> names = new TreeSet<>();
        for (int i = 0; i + 1 < tokens.size(); i++) {
            if (tokens.get(i).name() && tokens.get(i + 1).symbol("(")) {
                names.add(tokens.get(i).text());
            }
        }
        return names;
    }

    // ------------------------------------------------------------------------------------------------------------------ reading

    /** The names a {@code with} clause defines and that are visible at a place; a qualified name is never one of them. */
    private record Scope(String name, Scope parent) {
        static final Scope EMPTY = new Scope(null, null);

        boolean defines(String candidate) {
            for (Scope scope = this; scope != null && scope.name != null; scope = scope.parent) {
                if (scope.name.equals(candidate)) {
                    return true;
                }
            }
            return false;
        }

        Scope with(String added) {
            return new Scope(added, this);
        }
    }

    /** Words that start a statement and neither read nor write a table. */
    private static final Set<String> NEUTRAL = Set.of("set", "show", "reset", "begin", "start", "commit", "end", "rollback", "abort",
        "savepoint", "release");

    /** Words that start a statement that changes the database or its settings, whatever else it does. */
    private static final Set<String> UTILITY = Set.of("call", "copy", "truncate", "create", "alter", "drop", "grant", "revoke", "do", "refresh",
        "reindex", "cluster", "vacuum", "analyze", "comment", "lock", "notify", "listen", "unlisten", "discard", "load", "security", "import",
        "prepare", "execute", "deallocate", "declare", "fetch", "move", "close", "checkpoint", "reassign");

    /** Words that cannot be the alias of a table, so a name after a reference that is one of them belongs to the clause behind it. */
    private static final Set<String> NOT_AN_ALIAS = Set.of("where", "join", "inner", "left", "right", "full", "cross", "natural", "on", "using",
        "group", "order", "limit", "offset", "union", "intersect", "except", "for", "having", "window", "returning", "set", "values",
        "select", "fetch", "with", "lateral", "only", "tablesample", "when", "then", "else", "end", "and", "or", "into", "from", "default",
        "overriding", "as", "not", "is", "in", "like", "between", "all", "any", "distinct");

    /** Words that end the condition of a join. */
    private static final Set<String> CONDITION_END = Set.of("where", "group", "order", "having", "window", "union", "intersect", "except",
        "limit", "offset", "fetch", "for", "returning");

    /** Functions that write although they are called in a read. */
    private static final Set<String> SIDE_EFFECTS = Set.of("nextval", "setval", "pg_notify", "lo_create", "lo_creat", "lo_import", "lo_unlink",
        "lowrite", "lo_put", "lo_from_bytea", "lo_truncate", "lo_truncate64");

    private static final class Reader {
        private final List<Token> t;
        private final Set<String> reads = new TreeSet<>();
        private final Set<String> targets = new TreeSet<>();
        private final Set<String> created = new TreeSet<>();
        private boolean writes;
        private boolean setLocal;

        Reader(List<Token> tokens) {
            this.t = tokens;
        }

        Analysis analysis() {
            Kind first = null;
            int start = 0;
            for (int i = 0; i <= t.size(); i++) {
                boolean end = i == t.size() || t.get(i).symbol(";");
                if (!end && t.get(i).symbol("(")) {
                    i = matching(i);
                    continue;
                }
                if (end) {
                    if (i > start) {
                        Kind kind = statement(start, i);
                        if (first == null) {
                            first = kind;
                        }
                    }
                    start = i + 1;
                }
            }
            if (first == null) {
                throw new UnknownForm("an empty statement");
            }
            Set<String> calls = new TreeSet<>();
            for (int i = 0; i + 1 < t.size(); i++) {
                if (t.get(i).name() && t.get(i + 1).symbol("(")) {
                    calls.add(t.get(i).text());
                }
            }
            // TASK-158, F2.3 (separate review C2): a function with a side effect writes wherever the text puts it, also as an entry of
            // the from list (`from nextval('s')`), which no plan shows as a change of rows.
            boolean sideEffect = !java.util.Collections.disjoint(calls, SIDE_EFFECTS);
            return new Analysis(first, Set.copyOf(reads), Set.copyOf(targets), Set.copyOf(created), Set.copyOf(calls), writes || sideEffect, setLocal, null);
        }

        private Kind statement(int s, int e) {
            Token first = t.get(s);
            String verb = first.type() == Type.WORD ? first.text() : first.symbol("(") ? "(" : null;
            if (verb == null) {
                throw new UnknownForm("a statement that does not start with a word: " + describe(first));
            }
            switch (verb) {
                case "select", "with", "values", "table", "(" -> {
                    scanQuery(s, e, Scope.EMPTY);
                    return Kind.QUERY;
                }
                case "insert", "update", "delete", "merge" -> {
                    scan(s, e, Scope.EMPTY, true, s);
                    return Kind.DML;
                }
                default -> {
                }
            }
            if (NEUTRAL.contains(verb)) {
                if (verb.equals("set") && s + 1 < e && t.get(s + 1).word("local")) {
                    setLocal = true;
                }
                return Kind.NEUTRAL;
            }
            if (UTILITY.contains(verb)) {
                writes = true;
                utility(s + 1, e);
                return Kind.UTILITY;
            }
            throw new UnknownForm("a statement that starts with " + describe(first));
        }

        /** The queries inside a statement that changes the database: {@code create table as select}, {@code copy (select ...)}, a cursor. */
        private void utility(int i, int e) {
            while (i < e) {
                Token k = t.get(i);
                if (k.symbol("(")) {
                    i = group(i, e, Scope.EMPTY);
                    continue;
                }
                if ((k.word("as") || k.word("for")) && i + 1 < e && queryStart(i + 1)) {
                    scanQuery(i + 1, e, Scope.EMPTY);
                    return;
                }
                i++;
            }
        }

        private static String describe(Token token) {
            return token.type() == Type.WORD || token.type() == Type.SYMBOL ? "'" + token.text() + "'" : token.type().name().toLowerCase(java.util.Locale.ROOT);
        }

        // ------------------------------------------------------------------------------------------------------ structure

        /** The index of the parenthesis that closes the one at {@code open}. */
        private int matching(int open) {
            int depth = 0;
            for (int i = open; i < t.size(); i++) {
                if (t.get(i).symbol("(")) {
                    depth++;
                } else if (t.get(i).symbol(")") && --depth == 0) {
                    return i;
                }
            }
            throw new UnknownForm("a parenthesis that is not closed");
        }

        private boolean word(int i, int e, String word) {
            return i < e && t.get(i).word(word);
        }

        private boolean queryStart(int i) {
            if (i >= t.size()) {
                return false;
            }
            Token k = t.get(i);
            return k.word("select") || k.word("with") || k.word("values") || k.word("table") || k.symbol("(") && queryStart(i + 1);
        }

        /** Reads the group that opens at {@code i}: a subquery is read as a query, anything else for the subqueries inside it. Returns the index behind it. */
        private int group(int i, int e, Scope scope) {
            int close = matching(i);
            if (close >= e) {
                throw new UnknownForm("a parenthesis that closes outside of its clause");
            }
            if (queryStart(i + 1)) {
                scanQuery(i + 1, close, scope);
            } else {
                scan(i + 1, close, scope, false, i + 1);
            }
            return close + 1;
        }

        /** A query, possibly with a {@code with} clause in front, in the range. */
        private void scanQuery(int s, int e, Scope scope) {
            int i = s;
            Scope visible = scope;
            if (word(i, e, "with")) {
                i++;
                boolean recursive = false;
                if (word(i, e, "recursive")) {
                    recursive = true;
                    i++;
                }
                List<String> names = new ArrayList<>();
                List<int[]> bodies = new ArrayList<>();
                while (true) {
                    if (i >= e || !t.get(i).name()) {
                        throw new UnknownForm("a name expected in the with clause");
                    }
                    names.add(name(t.get(i)));
                    i++;
                    if (i < e && t.get(i).symbol("(")) {
                        i = matching(i) + 1;
                    }
                    if (!word(i, e, "as")) {
                        throw new UnknownForm("'as' expected in the with clause");
                    }
                    i++;
                    if (word(i, e, "not")) {
                        i++;
                    }
                    if (word(i, e, "materialized")) {
                        i++;
                    }
                    if (i >= e || !t.get(i).symbol("(")) {
                        throw new UnknownForm("a parenthesis expected in the with clause");
                    }
                    int close = matching(i);
                    if (close >= e) {
                        throw new UnknownForm("a parenthesis that closes outside of its clause");
                    }
                    bodies.add(new int[] { i + 1, close });
                    i = close + 1;
                    if (i < e && t.get(i).symbol(",")) {
                        i++;
                        continue;
                    }
                    break;
                }
                Scope all = scope;
                for (String defined : names) {
                    all = all.with(defined);
                }
                Scope before = scope;
                for (int n = 0; n < names.size(); n++) {
                    scanQuery(bodies.get(n)[0], bodies.get(n)[1], recursive ? all : before);
                    before = before.with(names.get(n));
                }
                visible = all;
            }
            scan(i, e, visible, true, i);
        }

        /**
         * Everything between {@code i} and {@code e}. At the level of a query ({@code queryLevel}) the words that name tables are
         * read; inside an expression or a function call only the groups are looked into, because {@code from} there is part of
         * the function ({@code extract(year from x)}) and not a list of tables.
         */
        private void scan(int i, int e, Scope scope, boolean queryLevel, int start) {
            while (i < e) {
                Token k = t.get(i);
                if (k.symbol("(")) {
                    i = group(i, e, scope);
                    continue;
                }
                if (k.type() != Type.WORD) {
                    i++;
                    continue;
                }
                if (i + 1 < e && t.get(i + 1).symbol("(") && SIDE_EFFECTS.contains(k.text())) {
                    writes = true;
                }
                if (!queryLevel) {
                    i++;
                    continue;
                }
                String previous = i > start ? t.get(i - 1).text() : "";
                boolean previousWord = i > start && t.get(i - 1).type() == Type.WORD;
                switch (k.text()) {
                    case "from" -> i = previousWord && previous.equals("distinct") ? i + 1 : fromList(i + 1, e, scope);
                    case "using" -> i = fromList(i + 1, e, scope);
                    case "delete" -> i = word(i + 1, e, "from") ? target(i + 2, e) : i + 1;
                    case "insert" -> i = word(i + 1, e, "into") ? target(i + 2, e) : i + 1;
                    case "merge" -> i = word(i + 1, e, "into") ? target(i + 2, e) : i + 1;
                    case "update" -> i = !(previousWord && (previous.equals("for") || previous.equals("key"))) && !word(i + 1, e, "set")
                        ? target(i + 1, e) : i + 1;
                    case "into" -> i = selectInto(i + 1, e);
                    case "table" -> i = i == start || previousWord && Set.of("union", "intersect", "except", "all", "distinct").contains(previous)
                        ? tableCommand(i + 1, e, scope) : i + 1;
                    default -> i++;
                }
            }
        }

        // ------------------------------------------------------------------------------------------------------ tables

        private static String name(Token token) {
            return token.text();
        }

        /** The parts of a name written with dots, and the index behind it. */
        private int nameParts(int i, int e, List<String> parts) {
            if (i >= e || !t.get(i).name()) {
                throw new UnknownForm("a table name expected" + (i < e ? " at " + describe(t.get(i)) : " at the end of the statement"));
            }
            parts.add(name(t.get(i)));
            i++;
            while (i + 1 < e && t.get(i).symbol(".") && t.get(i + 1).name()) {
                parts.add(name(t.get(i + 1)));
                i += 2;
            }
            return i;
        }

        private int tableCommand(int i, int e, Scope scope) {
            List<String> parts = new ArrayList<>();
            int next = nameParts(i, e, parts);
            read(parts, scope);
            return next;
        }

        private void read(List<String> parts, Scope scope) {
            if (parts.size() == 1 && scope.defines(parts.getFirst())) {
                return;
            }
            reads.add(parts.getLast());
        }

        /** The table an insert, update, delete or merge changes, with its alias and column list. */
        private int target(int i, int e) {
            writes = true;
            if (word(i, e, "only")) {
                i++;
            }
            List<String> parts = new ArrayList<>();
            i = nameParts(i, e, parts);
            targets.add(parts.getLast());
            if (i < e && t.get(i).symbol("*")) {
                i++;
            }
            i = alias(i, e);
            if (i < e && t.get(i).symbol("(")) {
                i = matching(i) + 1;
            }
            return i;
        }

        /** The table a {@code select into} creates. */
        private int selectInto(int i, int e) {
            writes = true;
            while (i < e && t.get(i).type() == Type.WORD && Set.of("temporary", "temp", "unlogged", "local", "global", "table").contains(t.get(i).text())) {
                i++;
            }
            List<String> parts = new ArrayList<>();
            i = nameParts(i, e, parts);
            created.add(parts.getLast());
            return i;
        }

        /** An optional alias {@code [as] name}, and the index behind it. */
        private int alias(int i, int e) {
            if (word(i, e, "as") && i + 1 < e && t.get(i + 1).name()) {
                return i + 2;
            }
            if (i < e) {
                Token k = t.get(i);
                if (k.type() == Type.QUOTED || k.type() == Type.WORD && !NOT_AN_ALIAS.contains(k.text())) {
                    return i + 1;
                }
            }
            return i;
        }

        /** A {@code from} list: references separated by commas, each with its joins. Returns the index of the word that ends it. */
        private int fromList(int i, int e, Scope scope) {
            while (true) {
                i = joined(i, e, scope);
                if (i < e && t.get(i).symbol(",")) {
                    i++;
                    continue;
                }
                return i;
            }
        }

        private int joined(int i, int e, Scope scope) {
            i = primary(i, e, scope);
            int after;
            while ((after = joinEnd(i, e)) >= 0) {
                i = primary(after, e, scope);
                if (word(i, e, "on")) {
                    i = condition(i + 1, e, scope);
                } else if (word(i, e, "using") && i + 1 < e && t.get(i + 1).symbol("(")) {
                    i = matching(i + 1) + 1;
                }
            }
            return i;
        }

        /** The index behind the {@code join} that starts at {@code i} with its optional qualifiers, or -1 when none does. */
        private int joinEnd(int i, int e) {
            int j = i;
            if (word(j, e, "natural")) {
                j++;
            }
            if (word(j, e, "inner") || word(j, e, "cross")) {
                j++;
            } else if (word(j, e, "left") || word(j, e, "right") || word(j, e, "full")) {
                j++;
                if (word(j, e, "outer")) {
                    j++;
                }
            }
            return word(j, e, "join") ? j + 1 : -1;
        }

        /** The condition of a join: everything up to the comma or clause word at its own level. */
        private int condition(int i, int e, Scope scope) {
            while (i < e) {
                Token k = t.get(i);
                if (k.symbol("(")) {
                    i = group(i, e, scope);
                    continue;
                }
                if (k.symbol(",") || k.symbol(";")) {
                    return i;
                }
                if (k.type() == Type.WORD) {
                    if (CONDITION_END.contains(k.text()) || joinEnd(i, e) >= 0 || k.text().equals("on") && word(i + 1, e, "conflict")) {
                        return i;
                    }
                    if (i + 1 < e && t.get(i + 1).symbol("(") && SIDE_EFFECTS.contains(k.text())) {
                        writes = true;
                    }
                }
                i++;
            }
            return i;
        }

        /** One reference of a from list: a table, a function, a subquery or a parenthesized join, with its alias. */
        private int primary(int i, int e, Scope scope) {
            if (word(i, e, "lateral")) {
                i++;
            }
            if (i >= e) {
                throw new UnknownForm("a table reference expected at the end of the statement");
            }
            Token k = t.get(i);
            if (k.symbol("(")) {
                int close = matching(i);
                if (close >= e) {
                    throw new UnknownForm("a parenthesis that closes outside of its clause");
                }
                if (queryStart(i + 1)) {
                    scanQuery(i + 1, close, scope);
                } else {
                    int end = fromList(i + 1, close, scope);
                    if (end != close) {
                        throw new UnknownForm("something unexpected in a parenthesized join at " + describe(t.get(end)));
                    }
                }
                i = alias(close + 1, e);
            } else {
                if (word(i, e, "only")) {
                    i++;
                }
                List<String> parts = new ArrayList<>();
                int next = nameParts(i, e, parts);
                boolean function = false;
                if (parts.equals(List.of("rows")) && word(next, e, "from") && next + 1 < e && t.get(next + 1).symbol("(")) {
                    next++;
                    function = true;
                }
                if (next < e && t.get(next).symbol("(")) {
                    int close = matching(next);
                    if (close >= e) {
                        throw new UnknownForm("a parenthesis that closes outside of its clause");
                    }
                    scan(next + 1, close, scope, false, next + 1);
                    next = close + 1;
                    if (word(next, e, "with") && word(next + 1, e, "ordinality")) {
                        next += 2;
                    }
                    function = true;
                }
                if (!function) {
                    read(parts, scope);
                    if (next < e && t.get(next).symbol("*")) {
                        next++;
                    }
                }
                i = alias(next, e);
            }
            if (i < e && t.get(i).symbol("(")) {
                i = matching(i) + 1;
            }
            if (word(i, e, "tablesample")) {
                i++;
                List<String> method = new ArrayList<>();
                i = nameParts(i, e, method);
                if (i < e && t.get(i).symbol("(")) {
                    i = matching(i) + 1;
                }
                if (word(i, e, "repeatable") && i + 1 < e && t.get(i + 1).symbol("(")) {
                    i = matching(i + 1) + 1;
                }
            }
            return i;
        }
    }
}
