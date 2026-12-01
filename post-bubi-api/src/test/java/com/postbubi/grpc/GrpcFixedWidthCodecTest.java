package com.postbubi.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.postbubi.fieldrule.FieldRule;
import com.postbubi.web.dto.GrpcExecuteRequest;
import com.postbubi.web.error.ApiException;
import org.junit.jupiter.api.Test;

class GrpcFixedWidthCodecTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final GrpcFixedWidthCodec codec = new GrpcFixedWidthCodec(mapper);

    @Test
    void z2401ChineseRoundtripKeepsExactBytePositionsAndDecimalWidths() throws Exception {
        var preset = z2401Fixture();
        var fields = preset.fields().stream().map(field -> field.withValue(switch (field.key()) {
            case "NAME" -> "測試零壹";
            case "BRNM" -> "國庫券";
            case "BRNO" -> "27";
            case "COUPON" -> "1.25";
            case "BTYPE" -> "B";
            default -> "";
        })).toList();
        var request = request(fields);
        var result = codec.compose(request);
        byte[] bytes = result.data().getBytes(StandardCharsets.UTF_8);
        assertThat(bytes).hasSize(676);
        assertThat(new String(bytes, 175, 80, StandardCharsets.UTF_8)).isEqualTo("測試零壹" + " ".repeat(68));
        assertThat(new String(bytes, 255, 14, StandardCharsets.UTF_8)).isEqualTo("國庫券     ");
        assertThat(new String(bytes, 269, 3, StandardCharsets.UTF_8)).isEqualTo("027");
        assertThat(new String(bytes, 423, 6, StandardCharsets.UTF_8)).isEqualTo("012500");
        assertThat(bytes[663]).isEqualTo((byte) 'B');
        assertThat(result.fields().stream().filter(field -> field.key().equals("NAME")).findFirst().orElseThrow().paddingBytes()).isEqualTo(68);
        var restored = codec.inspect(request, result.body());
        assertThat(codec.compose(request(restored.fields())).data()).isEqualTo(result.data());
        assertThat(preset.fields().stream().map(GrpcFixedWidth.Field::key).toList()).containsSubsequence("BONDNO", "NAME");
        assertThat(mapper.readTree(result.body()).path("untouched").asText()).isEqualTo("keep");
    }

    @Test
    void fixedLabelMigrationIsByteExactAndRetainsLegacyNumericSpaces() {
        var legacy = z2401Fixture();
        String label = "0".repeat(138) + "  " + "0".repeat(28);
        var fields = legacy.fields().stream().map(field -> field.key().equals("LABEL") ? field.withValue(label) : field).toList();
        var before = codec.compose(request(fields));
        var migrated = codec.migrateLabel(new GrpcFixedWidth(true, legacy.name(), fields));
        assertThat(migrated.layout()).isEqualTo(GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT);
        assertThat(migrated.fields()).hasSize(82);
        var groupedRequest = request(fields);
        groupedRequest = new GrpcExecuteRequest(null, groupedRequest.host(), groupedRequest.port(), true, false, List.of(), null,
                groupedRequest.serviceName(), groupedRequest.methodName(), groupedRequest.body(), true, 30000, List.of(), null, migrated);
        var after = codec.compose(groupedRequest);
        assertThat(after.data()).isEqualTo(before.data());
        assertThat(codec.compose(new GrpcExecuteRequest(null, groupedRequest.host(), groupedRequest.port(), true, false, List.of(), null,
                groupedRequest.serviceName(), groupedRequest.methodName(), after.body(), true, 30000, List.of(), null,
                codec.inspect(groupedRequest, after.body()))).data()).isEqualTo(before.data());
    }

    @Test
    void rejectsThe678ByteShapeWithoutChangingSourceOrGuessingPadding() {
        var request = request(z2401Fixture().fields());
        var composed = codec.compose(request);
        String invalid = composed.body().replace("\"data\":\"", "\"data\":\"  ");
        assertThatThrownBy(() -> codec.inspect(request, invalid)).isInstanceOf(ApiException.class).hasMessageContaining("676 bytes，實際 678 bytes");
        assertThat(composed.byteLength()).isEqualTo(676);
    }

    @Test
    void rejectsTextOverflowInvalidUnicodeAndSplitBoundaries() {
        for (String text : List.of("中文", "\n", "\uD800")) {
            assertThatThrownBy(() -> codec.compose(request(List.of(field("NAME", "CHAR", 3, 0, text))))).isInstanceOf(ApiException.class);
        }
        var req = request(List.of(field("A", "CHAR", 2, 0, ""), field("B", "CHAR", 2, 0, "")));
        assertThatThrownBy(() -> codec.inspect(req, "{\"payload\":{\"charsets\":\"UTF8\",\"format\":\"TEXT\",\"data\":\"繁x\"}}"))
                .hasMessageContaining("切開 UTF-8");
        assertThat(codec.compose(request(List.of(field("NAME", "CHAR", 4, 0, "𠮷")))).byteLength()).isEqualTo(4);
    }

    @Test
    void numericValuesUseExactDecimalArithmeticAndNeverRoundOrTruncate() {
        assertThat(codec.compose(request(List.of(field("RATE", "NUMBER", 2, 4, "1.25")))).data()).isEqualTo("012500");
        assertThat(codec.compose(request(List.of(field("AMOUNT", "NUMBER", 18, 0, "9007199254740993")))).data()).isEqualTo("009007199254740993");
        for (String text : List.of("100", "1.25001", "-1", "1e2", "1,000", "secret")) {
            assertThatThrownBy(() -> codec.compose(request(List.of(field("RATE", "NUMBER", 2, 4, text)))))
                    .isInstanceOf(ApiException.class).hasMessageNotContaining(text);
        }
    }

    @Test
    void validatesSchemaLimitsModesDuplicateKeysAndCrossFieldRules() {
        for (var fields : List.of(List.<GrpcFixedWidth.Field>of(), List.of(field("A", "CHAR", 0, 0, "")),
                List.of(field("A", "CHAR", 1, 0, ""), field("A", "CHAR", 1, 0, "")),
                List.of(field("A", "CHAR", 1, 2, "")), List.of(field("A", "NUMBER", 1, 19, "")))) {
            assertThatThrownBy(() -> codec.compose(request(fields))).isInstanceOf(ApiException.class);
        }
        var request = request(List.of(field("A", "CHAR", 4, 0, ""), field("B", "CHAR", 4, 0, "")));
        var cross = new FieldRule("rule", "rule", true, "#AB005F", "INCREMENT", "GRPC_PAYLOAD_DATA_RANGE", 4, 5, null);
        assertThatThrownBy(() -> codec.validateRules(request.fixedWidth(), List.of(cross))).hasMessageContaining("同一個定長欄位");
        assertThatThrownBy(() -> codec.compose(GrpcFixedWidthCodec.withBody(request, "{\"payload\":{\"charsets\":\"BUR\",\"format\":\"TEXT\"}}")))
                .hasMessageContaining("UTF8");
        assertThatThrownBy(() -> codec.compose(request(java.util.stream.IntStream.range(0, 257)
                .mapToObj(index -> field("F" + index, "CHAR", 1, 0, "")).toList()))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> codec.compose(request(java.util.stream.IntStream.range(0, 17)
                .mapToObj(index -> field("F" + index, "CHAR", 65536, 0, "")).toList()))).hasMessageContaining("1 MiB");
    }

    private GrpcFixedWidth z2401Fixture() {
        try (var stream = getClass().getResourceAsStream("/grpc/fixed-width-z2401.json")) {
            return mapper.readValue(stream, GrpcFixedWidth.class);
        } catch (java.io.IOException exception) { throw new IllegalStateException(exception); }
    }

    private GrpcFixedWidth.Field field(String key, String type, int length, int decimal, String value) {
        return new GrpcFixedWidth.Field(key, key, type, length, decimal, value);
    }

    private GrpcExecuteRequest request(List<GrpcFixedWidth.Field> fields) {
        return new GrpcExecuteRequest(null, "127.0.0.1", 1, true, false, List.of(), null, "test.Service", "Echo",
                "{\"untouched\":\"keep\",\"payload\":{\"charsets\":\"UTF8\",\"format\":\"TEXT\",\"data\":\"ignored\"}}",
                true, 30000, List.of(), null, new GrpcFixedWidth(true, "test", fields));
    }
}
