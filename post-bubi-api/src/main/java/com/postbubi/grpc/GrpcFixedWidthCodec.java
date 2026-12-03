package com.postbubi.grpc;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Arrays;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.postbubi.fieldrule.FieldRule;
import com.postbubi.grpcbur.BurCodecService;
import com.postbubi.web.dto.GrpcExecuteRequest;
import com.postbubi.web.error.ApiException;
import org.springframework.http.HttpStatus;

public final class GrpcFixedWidthCodec {
    public static final String LABEL_TEXT_LAYOUT = "FSAP_LABEL_TEXT_V1";
    private final ObjectMapper mapper;

    public GrpcFixedWidthCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public static boolean enabled(GrpcFixedWidth config) {
        return config != null && Boolean.TRUE.equals(config.enabled());
    }

    public GrpcFixedWidth fixedLabel() {
        return resource("/grpc/fixed-label-fsap.json");
    }

    public void validateConfig(GrpcFixedWidth config) { layout(config); }

    private GrpcFixedWidth resource(String path) {
        try (var stream = getClass().getResourceAsStream(path)) {
            if (stream == null) throw new IOException("Missing built-in layout");
            return mapper.readValue(stream, GrpcFixedWidth.class);
        } catch (IOException exception) {
            throw new IllegalStateException("內建定長欄位配置無法載入。", exception);
        }
    }

    public GrpcFixedWidthPreview compose(GrpcExecuteRequest request) {
        GrpcFixedWidth config = request.fixedWidth();
        List<Range> ranges = layout(config);
        ObjectNode root = envelope(request);
        StringBuilder data = new StringBuilder();
        List<GrpcFixedWidthPreview.FieldPreview> previews = new ArrayList<>();
        for (Range range : ranges) {
            GrpcFixedWidth.Field field = range.field();
            String value = field.value() == null ? "" : field.value();
            String encoded;
            int used;
            if ("CHAR".equals(field.type())) {
                used = utf8(value, field.key()).length;
                if (value.codePoints().anyMatch(Character::isISOControl)) throw invalid(field.key(), "文字不可包含控制字元或換行。");
                if (used > range.width()) throw invalid(field.key(), "UTF-8 內容超過欄位 byte 長度。");
                encoded = value + " ".repeat(range.width() - used);
            } else if (labelRange(config, range) && rawLabelNumber(value, range.width())) {
                encoded = value;
                used = range.width();
            } else {
                encoded = number(value, field);
                used = encoded.length();
                encoded = "0".repeat(range.width() - used) + encoded;
            }
            data.append(encoded);
            previews.add(new GrpcFixedWidthPreview.FieldPreview(field.key(), field.label(), range.start() + 1,
                    range.end(), range.width(), used, range.width() - used, encoded));
        }
        ((ObjectNode) root.path("payload")).put("data", data.toString());
        return new GrpcFixedWidthPreview(write(root), data.toString(), ranges.get(ranges.size() - 1).end(), previews, config);
    }

    public GrpcFixedWidth inspect(GrpcExecuteRequest request, String body) {
        return inspect(request, body, null);
    }

    public GrpcFixedWidth inspect(GrpcExecuteRequest request, String body, BurCodecService bur) {
        List<Range> ranges = layout(request.fixedWidth());
        ObjectNode root = envelope(withBody(request, body));
        if (!root.path("payload").path("data").isTextual()) throw invalid("data", "Body 必須包含明碼字串 payload.data。");
        String source = root.path("payload").path("data").textValue();
        utf8(source, "data");
        byte[] bytes;
        if (bur == null) bytes = utf8(source, "data");
        else {
            try {
                bytes = bur.encode(source);
                if (!source.equals(bur.decode(bytes))) throw invalid("data", "文字無法無損往返 BUR 轉碼。");
            } catch (ApiException exception) {
                if ("GRPC_FIXED_WIDTH_INVALID".equals(exception.getCode())) throw exception;
                throw invalid("data", "無法無損轉成 BUR，請檢查字元與 CodeTable。");
            }
        }
        int expected = ranges.get(ranges.size() - 1).end();
        if (bytes.length != expected) throw invalid("data", "預期 " + expected + " bytes，實際 " + bytes.length + " bytes；不會自動修剪或補值。");
        List<GrpcFixedWidth.Field> fields = new ArrayList<>();
        for (Range range : ranges) {
            String value;
            try {
                if (bur != null) {
                    byte[] part = Arrays.copyOfRange(bytes, range.start(), range.end());
                    value = bur.decode(part);
                    if (!Arrays.equals(part, bur.encode(value))) throw invalid(range.field().key(), "BUR 欄位邊界或轉碼無法無損還原。");
                } else {
                value = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes, range.start(), range.width())).toString();
                }
            } catch (CharacterCodingException exception) {
                throw invalid(range.field().key(), "欄位邊界切開 UTF-8 字元。");
            } catch (ApiException exception) {
                if ("GRPC_FIXED_WIDTH_INVALID".equals(exception.getCode())) throw exception;
                throw invalid(range.field().key(), "BUR 欄位邊界或轉碼失敗。");
            }
            if ("NUMBER".equals(range.field().type())) {
                if (labelRange(request.fixedWidth(), range) && rawLabelNumber(value, range.width())) {
                    // Label's existing wire spaces and implicit decimals must survive migration unchanged.
                } else {
                    if (!value.matches("[0-9]+")) throw invalid(range.field().key(), "NUMBER 欄位必須全部為 ASCII 數字。");
                    int decimal = decimals(range.field());
                    value = new BigDecimal(value).movePointLeft(decimal).toPlainString();
                }
            } else {
                if (value.codePoints().anyMatch(Character::isISOControl)) throw invalid(range.field().key(), "文字不可包含控制字元或換行。");
                value = value.replaceFirst(" +$", "");
            }
            fields.add(range.field().withValue(value));
        }
        return request.fixedWidth().withFields(fields);
    }

    public GrpcFixedWidth migrateLabel(GrpcFixedWidth config) {
        if (LABEL_TEXT_LAYOUT.equals(config.layout())) { layout(config); return config; }
        layout(config);
        var original = config.fields().get(0);
        if (!"LABEL".equals(original.key()) || !"CHAR".equals(original.type()) || original.length() != 168 || decimals(original) != 0) {
            throw invalid("LABEL", "只有以 168-byte CHAR LABEL 開頭的舊配置可以拆分。");
        }
        String source = original.value() == null ? "" : original.value();
        if (source.contains("{{")) throw invalid("LABEL", "Label 尚有變數，請先從有效 Body 帶入，不會猜測欄位邊界。");
        int length = utf8(source, "LABEL").length;
        if (length > 168) throw invalid("LABEL", "長度超過 168 bytes。");
        source += " ".repeat(168 - length);
        List<GrpcFixedWidth.Field> fields = new ArrayList<>(fixedLabel().fields());
        fields.addAll(config.fields().subList(1, config.fields().size()));
        var grouped = new GrpcFixedWidth(config.enabled(), config.name(), fields, LABEL_TEXT_LAYOUT, config.textFormatId(), config.textFormatVersion());
        byte[] bytes = utf8(source, "LABEL");
        List<GrpcFixedWidth.Field> migrated = new ArrayList<>();
        int offset = 0;
        for (var field : fixedLabel().fields()) {
            int width = field.length() + decimals(field);
            String value;
            try {
                value = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes, offset, width)).toString();
            } catch (CharacterCodingException exception) { throw invalid(field.key(), "Label 邊界切開 UTF-8 字元。"); }
            if ("NUMBER".equals(field.type()) && !rawLabelNumber(value, width)) throw invalid(field.key(), "Label wire 值只能含數字或空白。");
            if (value.codePoints().anyMatch(Character::isISOControl)) throw invalid(field.key(), "Label 含控制字元。");
            migrated.add(field.withValue(value));
            offset += width;
        }
        migrated.addAll(config.fields().subList(1, config.fields().size()));
        grouped = grouped.withFields(migrated);
        layout(grouped);
        return grouped;
    }

    private boolean labelRange(GrpcFixedWidth config, Range range) {
        return LABEL_TEXT_LAYOUT.equals(config.layout()) && range.end() <= 168;
    }

    private boolean rawLabelNumber(String value, int width) { return value.length() == width && value.matches("[0-9 ]+"); }

    public void validateRules(GrpcFixedWidth config, List<FieldRule> rules) {
        List<Range> ranges = layout(config);
        if (rules == null) return;
        for (FieldRule rule : rules) {
            if (rule == null || !Boolean.TRUE.equals(rule.enabled()) || rule.start() == null || rule.end() == null) continue;
            if (ranges.stream().noneMatch(range -> rule.start() - 1 >= range.start() && rule.end() <= range.end())) {
                throw invalid("fieldRules", "啟用規則必須完整位於同一個定長欄位內。");
            }
        }
    }

    public static GrpcExecuteRequest withBody(GrpcExecuteRequest request, String body) {
        return new GrpcExecuteRequest(request.executionId(), request.host(), request.port(), request.plaintext(),
                request.ignoreTlsVerification(), request.metadata(), request.protoId(), request.serviceName(), request.methodName(),
                body, request.encodePayloadDataBase64(), request.timeoutMillis(), request.fieldRules(), request.fieldRuleIncrement(), request.fixedWidth());
    }

    private ObjectNode envelope(GrpcExecuteRequest request) {
        if (!Boolean.TRUE.equals(request.encodePayloadDataBase64())) throw invalid("Base64", "定長組包必須啟用 payload.data Base64 編碼。");
        try {
            var root = mapper.readTree(request.body());
            if (!(root instanceof ObjectNode object) || !root.path("payload").isObject()) throw invalid("Body", "必須包含 payload object。");
            if (!"UTF8".equals(root.path("payload").path("charsets").asText())
                    || !"TEXT".equals(root.path("payload").path("format").asText())) {
                throw invalid("payload", "第一階段僅支援 charsets=UTF8、format=TEXT。");
            }
            return object;
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw invalid("Body", "不是有效的 JSON。");
        }
    }

    private List<Range> layout(GrpcFixedWidth config) {
        if (!enabled(config) || config.fields() == null || config.fields().isEmpty() || config.fields().size() > 256) {
            throw invalid("fields", "請啟用配置，並設定 1 至 256 個欄位。");
        }
        if (config.layout() != null && !config.layout().isBlank()) {
            if (!LABEL_TEXT_LAYOUT.equals(config.layout())) throw invalid("layout", "不支援的 Label / Text 配置版本。");
            var label = fixedLabel().fields();
            if (config.fields().size() < label.size()) throw invalid("LABEL", "固定 Label 欄位不完整。");
            for (int index = 0; index < label.size(); index++) {
                var expected = label.get(index); var actual = config.fields().get(index);
                if (actual == null || !Objects.equals(actual.key(), expected.key()) || !Objects.equals(actual.label(), expected.label())
                        || !Objects.equals(actual.type(), expected.type()) || !Objects.equals(actual.length(), expected.length())
                        || decimals(actual) != decimals(expected)) throw invalid("LABEL", "固定 Label 定義不可修改或重新排序。");
            }
            if (config.fields().subList(label.size(), config.fields().size()).stream().anyMatch(field -> field != null && field.key() != null && field.key().startsWith("LABEL."))) {
                throw invalid("TEXT", "Text key 不可使用 LABEL. 前綴。");
            }
        }
        List<Range> ranges = new ArrayList<>();
        HashSet<String> keys = new HashSet<>();
        int offset = 0;
        for (GrpcFixedWidth.Field field : config.fields()) {
            if (field == null || field.key() == null || !field.key().matches("[A-Za-z_][A-Za-z0-9_.]{0,99}") || !keys.add(field.key())) {
                throw invalid("key", "欄位 key 必須唯一，並使用英數字、底線或句點。");
            }
            if (!"CHAR".equals(field.type()) && !"NUMBER".equals(field.type())) throw invalid(field.key(), "型態只支援 CHAR 或 NUMBER。");
            int decimal = decimals(field);
            if (field.length() == null || field.length() < 1 || field.length() > 65536 || decimal < 0 || decimal > 18
                    || ("CHAR".equals(field.type()) && decimal != 0) || field.length() + decimal > 65536) {
                throw invalid(field.key(), "長度必須為 1 至 65536，NUMBER 小數位為 0 至 18，CHAR 小數位只能為 0。");
            }
            int width = field.length() + decimal;
            if (offset + width > 1048576) throw invalid("fields", "總長不可超過 1 MiB。");
            ranges.add(new Range(field, offset, offset + width));
            offset += width;
        }
        return ranges;
    }

    private String number(String value, GrpcFixedWidth.Field field) {
        if (value.isEmpty()) value = "0";
        if (!value.matches("[0-9]+(?:\\.[0-9]+)?") || value.length() > 65555) throw invalid(field.key(), "數值只接受非負十進位字串。");
        try {
            String plain = new BigDecimal(value).setScale(decimals(field), RoundingMode.UNNECESSARY).toPlainString();
            String integer = plain.split("\\.", 2)[0];
            if (integer.length() > field.length()) throw invalid(field.key(), "數值超過整數位長度。");
            return plain.replace(".", "");
        } catch (ArithmeticException exception) {
            throw invalid(field.key(), "小數精度超出設定，不允許自動捨入。");
        }
    }

    private int decimals(GrpcFixedWidth.Field field) {
        return field.decimal() == null ? 0 : field.decimal();
    }

    private byte[] utf8(String value, String key) {
        try {
            ByteBuffer buffer = StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).encode(CharBuffer.wrap(value));
            byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            return bytes;
        } catch (CharacterCodingException exception) {
            throw invalid(key, "包含不完整的 Unicode 字元。");
        }
    }

    private String write(ObjectNode root) {
        try {
            return mapper.writeValueAsString(root);
        } catch (IOException exception) {
            throw invalid("Body", "無法產生 JSON。");
        }
    }

    private ApiException invalid(String key, String reason) {
        return new ApiException(HttpStatus.BAD_REQUEST, "GRPC_FIXED_WIDTH_INVALID", "定長欄位「" + key + "」：" + reason);
    }

    private record Range(GrpcFixedWidth.Field field, int start, int end) {
        int width() { return end - start; }
    }
}
