package com.threedjava.json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal JSON value + parser + writer. No external deps. */
public sealed interface Json permits Json.Obj, Json.Arr, Json.Str, Json.Num, Json.Bool, Json.Null {

    record Obj(Map<String, Json> members) implements Json {
        public Json get(String k) { return members.get(k); }
        public String getString(String k, String def) { Json v = members.get(k); return v instanceof Str s ? s.value() : def; }
        public double getNumber(String k, double def) { Json v = members.get(k); return v instanceof Num n ? n.value() : def; }
        public boolean getBool(String k, boolean def) { Json v = members.get(k); return v instanceof Bool b ? b.value() : def; }
    }
    record Arr(List<Json> items) implements Json { }
    record Str(String value) implements Json { }
    record Num(double value) implements Json { }
    record Bool(boolean value) implements Json { }
    record Null() implements Json { }

    static String write(Json j) {
        StringBuilder sb = new StringBuilder(); write(sb, j); return sb.toString();
    }

    private static void write(StringBuilder sb, Json j) {
        if (j == null) { sb.append("null"); }
        else if (j instanceof Obj o) {
            sb.append('{'); boolean first = true;
            for (var e : o.members().entrySet()) {
                if (!first) sb.append(','); first = false;
                sb.append(quote(e.getKey())).append(':'); write(sb, e.getValue());
            }
            sb.append('}');
        }
        else if (j instanceof Arr a) { sb.append('['); for (int i = 0; i < a.items().size(); i++) { if (i > 0) sb.append(','); write(sb, a.items().get(i)); } sb.append(']'); }
        else if (j instanceof Str s) { sb.append(quote(s.value())); }
        else if (j instanceof Num n) { if (n.value() == Math.rint(n.value()) && !Double.isInfinite(n.value())) sb.append((long) n.value()); else sb.append(n.value()); }
        else if (j instanceof Bool b) { sb.append(b.value()); }
        else if (j instanceof Null) { sb.append("null"); }
    }

    static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\""); case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n"); case '\r' -> sb.append("\\r"); case '\t' -> sb.append("\\t");
                default -> { if (c < 0x20) sb.append(String.format("\\u%04x", (int) c)); else sb.append(c); }
            }
        }
        return sb.append('"').toString();
    }

    static Json parse(String s) { int[] pos = {0}; Json v = parseValue(s, pos); skipWs(s, pos); return v; }

    private static Json parseValue(String s, int[] pos) {
        skipWs(s, pos);
        if (pos[0] >= s.length()) throw new IllegalArgumentException("unexpected end");
        char c = s.charAt(pos[0]);
        return switch (c) {
            case '{' -> parseObj(s, pos);
            case '[' -> parseArr(s, pos);
            case '"' -> new Str(parseString(s, pos));
            case 't' -> { expect(s, pos, "true"); yield new Bool(true); }
            case 'f' -> { expect(s, pos, "false"); yield new Bool(false); }
            case 'n' -> { expect(s, pos, "null"); yield new Null(); }
            default -> parseNum(s, pos);
        };
    }

    private static Json parseObj(String s, int[] pos) {
        pos[0]++; Map<String, Json> m = new LinkedHashMap<>(); skipWs(s, pos);
        if (peek(s, pos) == '}') { pos[0]++; return new Obj(m); }
        while (true) {
            skipWs(s, pos); String key = parseString(s, pos); skipWs(s, pos); expectChar(s, pos, ':'); Json v = parseValue(s, pos); m.put(key, v); skipWs(s, pos);
            char c = next(s, pos); if (c == '}') break; if (c != ',') throw new IllegalArgumentException("expected , or }");
        }
        return new Obj(m);
    }

    private static Json parseArr(String s, int[] pos) {
        pos[0]++; List<Json> items = new ArrayList<>(); skipWs(s, pos);
        if (peek(s, pos) == ']') { pos[0]++; return new Arr(items); }
        while (true) {
            items.add(parseValue(s, pos)); skipWs(s, pos); char c = next(s, pos); if (c == ']') break; if (c != ',') throw new IllegalArgumentException("expected , or ]");
        }
        return new Arr(items);
    }

    private static String parseString(String s, int[] pos) {
        if (next(s, pos) != '"') throw new IllegalArgumentException("expected string"); StringBuilder sb = new StringBuilder();
        while (pos[0] < s.length()) {
            char c = s.charAt(pos[0]++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                char e = s.charAt(pos[0]++);
                switch (e) { case 'n'->sb.append('\n'); case 't'->sb.append('\t'); case 'r'->sb.append('\r'); case 'b'->sb.append('\b'); case 'f'->sb.append('\f'); case 'u'->{ sb.append((char) Integer.parseInt(s.substring(pos[0], pos[0]+4),16)); pos[0]+=4; } default->sb.append(e); }
            } else sb.append(c);
        }
        throw new IllegalArgumentException("unterminated string");
    }

    private static Json parseNum(String s, int[] pos) {
        int start = pos[0];
        while (pos[0] < s.length() && "-+0123456789.eE".indexOf(s.charAt(pos[0])) >= 0) pos[0]++;
        return new Num(Double.parseDouble(s.substring(start, pos[0])));
    }

    private static void skipWs(String s, int[] pos) { while (pos[0] < s.length() && Character.isWhitespace(s.charAt(pos[0]))) pos[0]++; }
    private static char peek(String s, int[] pos) { return pos[0] < s.length() ? s.charAt(pos[0]) : '\0'; }
    private static char next(String s, int[] pos) { return pos[0] < s.length() ? s.charAt(pos[0]++) : '\0'; }
    private static void expectChar(String s, int[] pos, char c) { skipWs(s, pos); if (next(s, pos) != c) throw new IllegalArgumentException("expected " + c); }
    private static void expect(String s, int[] pos, String word) { if (!s.startsWith(word, pos[0])) throw new IllegalArgumentException("expected " + word); pos[0] += word.length(); }
}
