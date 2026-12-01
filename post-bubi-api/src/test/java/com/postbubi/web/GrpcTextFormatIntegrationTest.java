package com.postbubi.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.postbubi.grpc.GrpcFixedWidth;
import com.postbubi.grpc.GrpcFixedWidthCodec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:text-format-library;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GrpcTextFormatIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ObjectMapper mapper;

    @Test
    void crudRejectsStaleEditsAndDoesNotStoreRequestValues() throws Exception {
        var body = draft("Format CRUD");
        ((ObjectNode) body.path("fields").get(0)).put("value", "DO_NOT_SAVE_THIS_VALUE");
        var created = exchange("/api/grpc/text-formats", body, HttpMethod.POST, 201);
        long id = created.path("id").asLong();
        assertThat(created.toString()).doesNotContain("DO_NOT_SAVE_THIS_VALUE").doesNotContain("\"value\"");
        var changed = draft("Format renamed").put("version", created.path("version").asLong());
        var updated = exchange("/api/grpc/text-formats/" + id, changed, HttpMethod.PUT, 200);
        assertThat(updated.path("version").asLong()).isGreaterThan(created.path("version").asLong());
        assertThat(exchange("/api/grpc/text-formats/" + id, changed, HttpMethod.PUT, 409).path("code").asText()).isEqualTo("TEXT_FORMAT_VERSION_CONFLICT");
        assertThat(exchange("/api/grpc/text-formats", draft("FORMAT RENAMED"), HttpMethod.POST, 409).path("code").asText()).isEqualTo("TEXT_FORMAT_NAME_DUPLICATE");
        exchange("/api/grpc/text-formats/" + id, null, HttpMethod.DELETE, 204);
        assertThat(rest.getForObject("/api/grpc/text-formats", String.class)).doesNotContain("Format renamed");
    }

    @Test
    void validatesFieldsAndReservesFixedLabelNamespace() throws Exception {
        var empty = draft("invalid"); empty.putArray("fields");
        exchange("/api/grpc/text-formats", empty, HttpMethod.POST, 400);
        var invalid = draft("invalid"); ((ObjectNode) invalid.path("fields").get(0)).put("key", "LABEL.KINBR");
        exchange("/api/grpc/text-formats", invalid, HttpMethod.POST, 400);
        invalid = draft("invalid"); ((ObjectNode) invalid.path("fields").get(0)).put("length", 0);
        exchange("/api/grpc/text-formats", invalid, HttpMethod.POST, 400);
        var label = rest.getForObject("/api/grpc/fixed-width/label", GrpcFixedWidth.class);
        assertThat(label.fields()).hasSize(44);
        assertThat(label.fields().stream().mapToInt(field -> field.length() + field.decimal()).sum()).isEqualTo(168);
        assertThat(label.fields().stream().filter(field -> field.key().equals("LABEL.TXAMT")).findFirst().orElseThrow().decimal()).isEqualTo(2);
    }

    @Test
    void templateUpdateAndDeletionNeverChangeRequestSnapshotsAndLabelCannotBeAltered() throws Exception {
        var created = exchange("/api/grpc/text-formats", draft("Snapshot format"), HttpMethod.POST, 201);
        long id = created.path("id").asLong();
        var fields = new ArrayList<>(new GrpcFixedWidthCodec(mapper).fixedLabel().fields());
        fields.add(new GrpcFixedWidth.Field("NAME", "名稱", "CHAR", 80, 0, "測試零壹"));
        var snapshot = new GrpcFixedWidth(true, "Snapshot format", fields, GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT, id, created.path("version").asLong());
        var request = mapper.createObjectNode().put("encodePayloadDataBase64", true).put("body", "{\"payload\":{\"charsets\":\"UTF8\",\"format\":\"TEXT\"}}");
        request.set("fixedWidth", mapper.valueToTree(snapshot));
        var before = exchange("/api/grpc/fixed-width/preview", request, HttpMethod.POST, 200);
        assertThat(before.path("byteLength").asInt()).isEqualTo(248);
        var changed = draft("Changed library format").put("version", created.path("version").asLong());
        ((ObjectNode) changed.path("fields").get(0)).put("length", 40);
        exchange("/api/grpc/text-formats/" + id, changed, HttpMethod.PUT, 200);
        exchange("/api/grpc/text-formats/" + id, null, HttpMethod.DELETE, 204);
        assertThat(exchange("/api/grpc/fixed-width/preview", request, HttpMethod.POST, 200).path("data").asText()).isEqualTo(before.path("data").asText());
        ((ObjectNode) request.path("fixedWidth").path("fields").get(0)).put("length", 4);
        assertThat(exchange("/api/grpc/fixed-width/preview", request, HttpMethod.POST, 400).path("message").asText()).contains("固定 Label");
    }

    private ObjectNode draft(String name) {
        var node = mapper.createObjectNode().put("name", name).put("description", "fixture");
        node.putArray("fields").addObject().put("key", "NAME").put("label", "名稱").put("type", "CHAR").put("length", 80).put("decimal", 0);
        return node;
    }

    private JsonNode exchange(String path, ObjectNode value, HttpMethod method, int status) throws Exception {
        var headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
        var response = rest.exchange(path, method, new HttpEntity<>(value == null ? null : value.toString(), headers), String.class);
        assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(status);
        return status == 204 ? null : mapper.readTree(response.getBody());
    }
}
