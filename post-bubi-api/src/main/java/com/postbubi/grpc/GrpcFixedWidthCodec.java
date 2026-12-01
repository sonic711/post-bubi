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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.postbubi.fieldrule.FieldRule;
import com.postbubi.web.dto.GrpcExecuteRequest;
import com.postbubi.web.error.ApiException;
import org.springframework.http.HttpStatus;

public final class GrpcFixedWidthCodec {
    private final ObjectMapper mapper;

    public GrpcFixedWidthCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public static boolean enabled(GrpcFixedWidth config) {
        return config != null && Boolean.TRUE.equals(config.enabled());
    }

    public GrpcFixedWidth preset() {
        try (var stream = getClass().getResourceAsStream("/grpc/fixed-width-z2401.json")) {
            if (stream == null) throw new IOException("Missing built-in layout");
            return mapper.readValue(stream, GrpcFixedWidth.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Z2401 定長欄位配置無法載入。", exception);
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
        List<Range> ranges = layout(request.fixedWidth());
        ObjectNode root = envelope(withBody(request, body));
        if (!root.path("payload").path("data").isTextual()) throw invalid("data", "Body 必須包含明碼字串 payload.data。");
        byte[] bytes = utf8(root.path("payload").path("data").textValue(), "data");
        int expected = ranges.get(ranges.size() - 1).end();
        if (bytes.length != expected) throw invalid("data", "預期 " + expected + " bytes，實際 " + bytes.length + " bytes；不會自動修剪或補值。");
        List<GrpcFixedWidth.Field> fields = new ArrayList<>();
        for (Range range : ranges) {
            String value;
            try {
                value = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes, range.start(), range.width())).toString();
            } catch (CharacterCodingException exception) {
                throw invalid(range.field().key(), "欄位邊界切開 UTF-8 字元。");
            }
            if ("NUMBER".equals(range.field().type())) {
                if (!value.matches("[0-9]+")) throw invalid(range.field().key(), "NUMBER 欄位必須全部為 ASCII 數字。");
                int decimal = decimals(range.field());
                value = new BigDecimal(value).movePointLeft(decimal).toPlainString();
            } else {
                if (value.codePoints().anyMatch(Character::isISOControl)) throw invalid(range.field().key(), "文字不可包含控制字元或換行。");
                value = value.replaceFirst(" +$", "");
            }
            fields.add(range.field().withValue(value));
        }
        return new GrpcFixedWidth(true, request.fixedWidth().name(), fields);
    }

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
