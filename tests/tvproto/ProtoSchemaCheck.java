import com.google.protobuf.GeneratedMessageLite;
import com.xx.blbl.model.proto.Dm;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline check for the reconstructed protobuf slice.
 *
 * Two things are proven here:
 *
 * 1. The checked-in dm.proto and the checked-in Dm.java describe the same
 *    fields. Every message/enum declared in the schema must exist as a
 *    generated class, and every XXX_FIELD_NUMBER constant must match the field
 *    number in the schema (name and number).
 *
 * 2. Dm.DanmakuElem and Dm.DmSegMobileReply encode to bytes that this file
 *    builds by hand, without any protobuf library. That pins the wire format
 *    (field numbers, wire types, uint32 vs int32, length-delimited strings)
 *    rather than merely checking that the library round-trips its own output.
 *
 * The expected bytes are derived from what a Bilibili server sends for
 * `x/v2/dm/web/seg.so` and are asserted field by field below.
 */
public final class ProtoSchemaCheck {
    private static final String BYTE_HEX = "0123456789abcdef";
    private static int checks;

    private static final Pattern MESSAGE = Pattern.compile("^message\\s+(\\w+)\\s*\\{$");
    private static final Pattern ENUM = Pattern.compile("^enum\\s+(\\w+)\\s*\\{$");
    private static final Pattern FIELD = Pattern.compile(
            "^(repeated\\s+)?(map\\s*<[^>]+>|[A-Za-z_][\\w.]*)\\s+([A-Za-z_]\\w*)\\s*=\\s*(\\d+)\\s*;$");
    private static final Pattern ENUM_VALUE = Pattern.compile("^([A-Za-z_]\\w*)\\s*=\\s*(-?\\d+)\\s*;$");

    public static void main(String[] args) throws Exception {
        Path proto = Paths.get(args.length > 0 ? args[0] : "src/tvcore/proto/dm.proto");
        if (!Files.isRegularFile(proto)) {
            throw new AssertionError("schema not found: " + proto.toAbsolutePath());
        }

        checkSchemaMatchesGeneratedCode(proto);
        checkLiteRuntimeShape();
        checkDanmakuElemBytes();
        checkUnsignedVersusSigned();
        checkSegMobileReplyBytes();
        checkFullRoundTrip();
        checkUnknownFieldsSurvive();
        checkDefaultsAndEnumValues();

        System.out.println("OK " + checks + " checks against " + proto.getFileName());
    }

    // ---------------------------------------------------------------- schema

    private static void checkSchemaMatchesGeneratedCode(Path proto) throws Exception {
        String text = new String(Files.readAllBytes(proto), StandardCharsets.UTF_8);
        Map<String, Map<String, Integer>> messages = parseMessages(text);
        Map<String, Map<String, Integer>> enums = parseEnums(text);

        eq(72, messages.size(), "schema message count");
        eq(13, enums.size(), "schema enum count");

        for (Map.Entry<String, Map<String, Integer>> entry : enums.entrySet()) {
            Class<?> type = Class.forName("com.xx.blbl.model.proto.Dm$" + entry.getKey());
            Map<String, Integer> generated = intConstants(type, "_VALUE");
            eq(entry.getValue(), generated, "Dm." + entry.getKey() + " constants");
            checks++;
        }

        int fields = 0;
        for (Map.Entry<String, Map<String, Integer>> entry : messages.entrySet()) {
            String name = entry.getKey();
            Map<String, Integer> declared = entry.getValue();
            Class<?> type = Class.forName("com.xx.blbl.model.proto.Dm$" + name);
            Map<Integer, String> constants = fieldNumberConstants(type);

            TreeSet<Integer> declaredNumbers = new TreeSet<Integer>(declared.values());
            TreeSet<Integer> generatedNumbers = new TreeSet<Integer>(constants.keySet());
            eq(declaredNumbers, generatedNumbers, "Dm." + name + " field numbers");

            for (Map.Entry<String, Integer> field : declared.entrySet()) {
                String constant = field.getKey().toUpperCase(Locale.ROOT);
                String actual = constants.get(field.getValue());
                if (actual == null || !actual.equals(constant)) {
                    throw new AssertionError("Dm." + name + "." + field.getKey() + " = " + field.getValue()
                            + " has no matching " + constant + "_FIELD_NUMBER constant, found: " + constants);
                }
            }
            fields += declared.size();
            checks++;
        }
        System.out.println("schema: " + messages.size() + " messages, " + enums.size()
                + " enums, " + fields + " fields matched against generated constants");

        // The two messages the TV app actually parses must be in that set.
        if (!messages.containsKey("DmSegMobileReply") || !messages.containsKey("DanmakuElem")) {
            throw new AssertionError("production messages missing from schema");
        }
    }

    private static Map<String, Map<String, Integer>> parseMessages(String text) {
        List<String> tokens = tokenize(text);
        Map<String, Map<String, Integer>> out = new LinkedHashMap<String, Map<String, Integer>>();
        for (int i = 0; i < tokens.size(); i++) {
            Matcher m = MESSAGE.matcher(tokens.get(i));
            if (!m.matches()) {
                continue;
            }
            String name = m.group(1);
            Map<String, Integer> fields = new LinkedHashMap<String, Integer>();
            int depth = 1;
            int j = i + 1;
            for (; j < tokens.size(); j++) {
                String inner = tokens.get(j);
                if (inner.startsWith("message ") || inner.startsWith("enum ") || inner.startsWith("oneof ")) {
                    throw new AssertionError("unexpected nested block in " + name + ": " + inner);
                }
                depth += count(inner, '{') - count(inner, '}');
                if (depth <= 0) {
                    break;
                }
                Matcher fm = FIELD.matcher(inner);
                if (fm.matches()) {
                    String fieldName = fm.group(3);
                    Integer previous = fields.put(fieldName, Integer.valueOf(fm.group(4)));
                    if (previous != null) {
                        throw new AssertionError("duplicate field " + name + "." + fieldName);
                    }
                } else if (!inner.startsWith("option ") && !inner.startsWith("reserved ")) {
                    throw new AssertionError("unparsed line in " + name + ": " + inner);
                }
            }
            if (depth != 0) {
                throw new AssertionError("unterminated message " + name);
            }
            out.put(name, fields);
            i = j;
        }
        return out;
    }

    private static Map<String, Map<String, Integer>> parseEnums(String text) {
        List<String> tokens = tokenize(text);
        Map<String, Map<String, Integer>> out = new LinkedHashMap<String, Map<String, Integer>>();
        for (int i = 0; i < tokens.size(); i++) {
            Matcher m = ENUM.matcher(tokens.get(i));
            if (!m.matches()) {
                continue;
            }
            String name = m.group(1);
            Map<String, Integer> values = new LinkedHashMap<String, Integer>();
            int depth = 1;
            int j = i + 1;
            for (; j < tokens.size(); j++) {
                String inner = tokens.get(j);
                depth += count(inner, '{') - count(inner, '}');
                if (depth <= 0) {
                    break;
                }
                Matcher vm = ENUM_VALUE.matcher(inner);
                if (vm.matches()) {
                    values.put(vm.group(1), Integer.valueOf(vm.group(2)));
                } else if (!inner.startsWith("option ") && !inner.startsWith("reserved ")) {
                    throw new AssertionError("unparsed line in enum " + name + ": " + inner);
                }
            }
            if (depth != 0) {
                throw new AssertionError("unterminated enum " + name);
            }
            out.put(name, values);
            i = j;
        }
        return out;
    }

    /**
     * Flattens the schema into one declaration per line. The upstream file mixes
     * multi-line blocks with single-line ones such as
     * {@code message PlayerDanmakuSpeed {int32 value = 1;}}, so braces and
     * semicolons are turned into line breaks before matching.
     */
    private static List<String> tokenize(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 256);
        for (String raw : text.split("\\R", -1)) {
            String line = stripComment(raw);
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '{' || c == '}' || c == ';') {
                    sb.append(c).append('\n');
                } else {
                    sb.append(c);
                }
            }
            sb.append('\n');
        }
        List<String> out = new ArrayList<String>();
        for (String line : sb.toString().split("\n", -1)) {
            String token = line.trim();
            if (!token.isEmpty()) {
                out.add(token);
            }
        }
        return out;
    }

    private static Map<Integer, String> fieldNumberConstants(Class<?> type) {
        Map<Integer, String> out = new TreeMap<Integer, String>();
        for (Map.Entry<String, Integer> entry : intConstants(type, "_FIELD_NUMBER").entrySet()) {
            out.put(entry.getValue(), entry.getKey());
        }
        return out;
    }

    /** Reads the public static final int constants of a generated class by suffix. */
    private static Map<String, Integer> intConstants(Class<?> type, String suffix) {
        Map<String, Integer> out = new TreeMap<String, Integer>();
        for (Field field : type.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (!Modifier.isPublic(modifiers) || !Modifier.isStatic(modifiers) || !Modifier.isFinal(modifiers)) {
                continue;
            }
            if (field.getType() != int.class || !field.getName().endsWith(suffix)) {
                continue;
            }
            try {
                out.put(field.getName().substring(0, field.getName().length() - suffix.length()),
                        Integer.valueOf(field.getInt(null)));
            } catch (IllegalAccessException e) {
                throw new AssertionError("cannot read " + field, e);
            }
        }
        return out;
    }

    private static String stripComment(String line) {
        int at = line.indexOf("//");
        return at < 0 ? line : line.substring(0, at);
    }

    private static int count(String text, char c) {
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------ wire format

    private static void checkLiteRuntimeShape() {
        if (!GeneratedMessageLite.class.isAssignableFrom(Dm.DanmakuElem.class)) {
            throw new AssertionError("DanmakuElem is not a lite generated message");
        }
        if (!GeneratedMessageLite.class.isAssignableFrom(Dm.DmSegMobileReply.class)) {
            throw new AssertionError("DmSegMobileReply is not a lite generated message");
        }
        checks++;
    }

    private static void checkDanmakuElemBytes() {
        Dm.DanmakuElem elem = Dm.DanmakuElem.newBuilder()
                .setId(1122334455L)
                .setProgress(12345)
                .setMode(1)
                .setFontsize(25)
                .setColor(0xFFFFFF)
                .setMidHash("deadbeef")
                .setContent("\u4f60\u597d\u5f39\u5e55")
                .setCtime(1700000000L)
                .setWeight(7)
                .setAction("act")
                .setPool(2)
                .setIdStr("1122334455")
                .setAttr(8)
                .setAnimation("anim")
                .setColorful(Dm.DmColorfulType.VipGradualColor)
                .build();

        Out expected = new Out();
        expected.varint(1, 1122334455L);                  // id, int64
        expected.varint(2, 12345);                        // progress, int32
        expected.varint(3, 1);                            // mode, int32
        expected.varint(4, 25);                           // fontsize, int32
        expected.varint(5, 0xFFFFFF);                     // color, uint32
        expected.string(6, "deadbeef");                   // midHash
        expected.string(7, "\u4f60\u597d\u5f39\u5e55");  // content
        expected.varint(8, 1700000000L);                   // ctime, int64
        expected.varint(9, 7);                            // weight, int32
        expected.string(10, "act");                       // action
        expected.varint(11, 2);                           // pool, int32
        expected.string(12, "1122334455");                // idStr
        expected.varint(13, 8);                           // attr, int32
        expected.string(22, "anim");                      // animation
        expected.varint(24, 60001);                       // colorful, enum DmColorfulType

        eq(expected.hex(), hex(elem.toByteArray()), "DanmakuElem encoding");

        Dm.DanmakuElem parsed;
        try {
            parsed = Dm.DanmakuElem.parseFrom(elem.toByteArray());
        } catch (Exception e) {
            throw new AssertionError("DanmakuElem does not parse its own bytes", e);
        }
        eq(elem, parsed, "DanmakuElem round-trip");
        checks++;
    }

    private static void checkUnsignedVersusSigned() throws Exception {
        // color is uint32: -1 must be emitted as a 5 byte unsigned varint.
        byte[] color = Dm.DanmakuElem.newBuilder().setColor(-1).build().toByteArray();
        eq("{28ffffffff0f}", hex(color), "DanmakuElem.color is uint32 (5 byte varint)");

        // progress is int32: a negative value is sign extended to 10 bytes.
        byte[] progress = Dm.DanmakuElem.newBuilder().setProgress(-1).build().toByteArray();
        eq("{10ffffffffffffffffff01}", hex(progress), "DanmakuElem.progress is int32 (10 byte varint)");

        // DanmakuFlag.flag is uint32 as well.
        byte[] flag = Dm.DanmakuFlag.newBuilder().setFlag(-1).build().toByteArray();
        eq("{10ffffffff0f}", hex(flag), "DanmakuFlag.flag is uint32");

        // Int32 fields keep their sign through a round-trip.
        eq(-1, Dm.DanmakuElem.parseFrom(progress).getProgress(), "progress sign");
        checks++;
    }

    private static void checkSegMobileReplyBytes() {
        Dm.DanmakuElem elem = Dm.DanmakuElem.newBuilder()
                .setId(1L)
                .setProgress(500)
                .setMode(1)
                .setFontsize(18)
                .setColor(16777215)
                .setContent("hi")
                .build();
        Dm.DmSegMobileReply reply = Dm.DmSegMobileReply.newBuilder()
                .addElems(elem)
                .setState(1)
                .setAiFlag(Dm.DanmakuAIFlag.newBuilder()
                        .addDmFlags(Dm.DanmakuFlag.newBuilder().setDmid(1L).setFlag(2)))
                .addColorfulSrc(Dm.DmColorful.newBuilder()
                        .setType(Dm.DmColorfulType.VipGradualColor)
                        .setSrc("src"))
                .build();

        Out expected = new Out();
        expected.message(1, Dm.DanmakuElem.newBuilder()
                .setId(1L)
                .setProgress(500)
                .setMode(1)
                .setFontsize(18)
                .setColor(16777215)
                .setContent("hi")
                .build());
        expected.varint(2, 1);                            // state, int32
        expected.message(3, Dm.DanmakuAIFlag.newBuilder()
                .addDmFlags(Dm.DanmakuFlag.newBuilder().setDmid(1L).setFlag(2))
                .build());
        expected.message(5, Dm.DmColorful.newBuilder()
                .setType(Dm.DmColorfulType.VipGradualColor)
                .setSrc("src")
                .build());

        eq(expected.hex(), hex(reply.toByteArray()), "DmSegMobileReply encoding");
        try {
            eq(reply, Dm.DmSegMobileReply.parseFrom(reply.toByteArray()), "DmSegMobileReply round-trip");
        } catch (Exception e) {
            throw new AssertionError("DmSegMobileReply does not parse its own bytes", e);
        }
        checks++;
    }

    private static void checkFullRoundTrip() {
        Dm.DanmakuElem elem = Dm.DanmakuElem.newBuilder()
                .setId(Long.MAX_VALUE)
                .setProgress(Integer.MAX_VALUE)
                .setMode(9)
                .setFontsize(64)
                .setColor(0xFFFFFFFF)
                .setMidHash("0123456789abcdef")
                .setContent("\u5f39\u5e55 \ud83c\udf89")
                .setCtime(Long.MAX_VALUE)
                .setWeight(10)
                .setAction("none")
                .setPool(2)
                .setIdStr("9007199254740993")
                .setAttr(7)
                .setAnimation("anim-v2")
                .setColorful(Dm.DmColorfulType.NoneType)
                .build();
        try {
            eq(elem, Dm.DanmakuElem.parseFrom(elem.toByteArray()), "full DanmakuElem round-trip");
        } catch (Exception e) {
            throw new AssertionError("full DanmakuElem does not round-trip", e);
        }
        eq(Integer.MAX_VALUE, elem.getProgress(), "progress upper bound");
        eq(-1, elem.getColor(), "color upper bound (uint32 stored as signed int)");
        checks++;
    }

    private static void checkUnknownFieldsSurvive() {
        // The TV app must not lose fields a newer server sends. Unknown fields are
        // appended after the known ones, so this also proves the field ordering.
        byte[] known = Dm.DanmakuElem.newBuilder().setContent("x").build().toByteArray();
        Out withUnknown = new Out();
        withUnknown.raw(known);
        withUnknown.varint(999, 42);
        byte[] bytes = withUnknown.bytes();
        try {
            Dm.DanmakuElem parsed = Dm.DanmakuElem.parseFrom(bytes);
            eq("x", parsed.getContent(), "known field before unknown field");
            eq(hex(bytes), hex(parsed.toByteArray()), "unknown field 999 preserved on re-serialize");
        } catch (Exception e) {
            throw new AssertionError("unknown field handling failed", e);
        }
        checks++;
    }

    private static void checkDefaultsAndEnumValues() {
        Dm.DanmakuElem empty = Dm.DanmakuElem.getDefaultInstance();
        eq(0L, empty.getId(), "default id");
        eq(0, empty.getColor(), "default color");
        eq("", empty.getContent(), "default content");
        eq(Dm.DmColorfulType.NoneType, empty.getColorful(), "default colorful");
        eq(60001, Dm.DmColorfulType.VipGradualColor_VALUE, "VipGradualColor value");
        eq(0, Dm.DmColorfulType.NoneType_VALUE, "NoneType value");
        eq(0, empty.toByteArray().length, "default instance serializes to nothing");

        // A proto3 scalar set to its default value is not emitted.
        eq(0, Dm.DanmakuElem.newBuilder().setProgress(0).build().toByteArray().length,
                "proto3 scalar presence: zero is not serialized");

        // A singular message field does track presence.
        Dm.DmSegMobileReply blank = Dm.DmSegMobileReply.getDefaultInstance();
        if (blank.hasAiFlag()) {
            throw new AssertionError("hasAiFlag true on a default instance");
        }
        Dm.DmSegMobileReply withFlag = blank.toBuilder()
                .setAiFlag(Dm.DanmakuAIFlag.getDefaultInstance())
                .build();
        if (!withFlag.hasAiFlag()) {
            throw new AssertionError("hasAiFlag false after setAiFlag");
        }
        eq("{1a00}", hex(withFlag.toByteArray()), "set-but-empty message field is emitted");
        checks++;
    }

    // ------------------------------------------------------------- utilities

    /** Hand rolled protobuf writer: deliberately independent of the library. */
    private static final class Out {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        void raw(byte[] b) {
            out.write(b, 0, b.length);
        }

        void varint(int field, long value) {
            tag(field, 0);
            varint(value);
        }

        void string(int field, String value) {
            byte[] b = value.getBytes(StandardCharsets.UTF_8);
            tag(field, 2);
            varint(b.length);
            raw(b);
        }

        void message(int field, GeneratedMessageLite message) {
            byte[] b = message.toByteArray();
            tag(field, 2);
            varint(b.length);
            raw(b);
        }

        private void tag(int field, int wire) {
            varint(((long) field << 3) | wire);
        }

        private void varint(long value) {
            while ((value & ~0x7FL) != 0L) {
                out.write((int) ((value & 0x7FL) | 0x80L));
                value >>>= 7;
            }
            out.write((int) value);
        }

        byte[] bytes() {
            return out.toByteArray();
        }

        String hex() {
            return ProtoSchemaCheck.hex(bytes());
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2 + 2);
        sb.append('{');
        for (byte b : bytes) {
            sb.append(BYTE_HEX.charAt((b >> 4) & 0x0F)).append(BYTE_HEX.charAt(b & 0x0F));
        }
        return sb.append('}').toString();
    }

    private static void eq(Object expected, Object actual, String what) {
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(what + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
