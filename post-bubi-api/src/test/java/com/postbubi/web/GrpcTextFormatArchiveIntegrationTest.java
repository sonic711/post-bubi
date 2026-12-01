package com.postbubi.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.postbubi.repository.GrpcTextFormatRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:text-format-archive;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GrpcTextFormatArchiveIntegrationTest {
    private static final String API = "/api/grpc/text-formats";
    @Autowired private TestRestTemplate rest;
    @Autowired private ObjectMapper mapper;
    @Autowired private GrpcTextFormatRepository repository;

    @AfterEach void clear() { repository.deleteAll(); }

    @Test
    void zipRoundTripExportsOnlySchemaAndCreatesDistinctRenamedCopies() throws Exception {
        var source = create("Text 分享");
        var response = rest.getForEntity(API + "/" + source.path("id").asLong() + "/export", byte[].class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.parseMediaType("application/zip"));
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment").contains(".zip");
        JsonNode archive;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(response.getBody()))) {
            assertThat(zip.getNextEntry().getName()).isEqualTo("text-format.json");
            archive = mapper.readTree(zip.readAllBytes());
            assertThat(zip.getNextEntry()).isNull();
        }
        assertThat(archive.path("schemaVersion").asInt()).isEqualTo(1);
        assertThat(archive.path("archiveType").asText()).isEqualTo("TEXT_FORMAT");
        assertThat(archive.path("exportedAt").asText()).isNotBlank();
        assertThat(archive.path("format").properties().stream().map(java.util.Map.Entry::getKey))
                .containsExactlyInAnyOrder("name", "description", "fields");
        assertThat(archive.toString()).doesNotContain("\"value\"", "\"version\"", "\"id\"", "LABEL.");
        var first = upload(response.getBody(), 201);
        var second = upload(response.getBody(), 201);
        assertThat(first.path("name").asText()).isEqualTo("Text 分享 匯入 1");
        assertThat(second.path("name").asText()).isEqualTo("Text 分享 匯入 2");
        assertThat(first.path("id").asLong()).isNotEqualTo(source.path("id").asLong());
        assertThat(first.path("fields")).isEqualTo(source.path("fields"));
        assertThat(first.path("description")).isEqualTo(source.path("description"));
        assertThat(first.path("version").asLong()).isZero();
        assertThat(rest.getForEntity(API + "/999999/export", String.class).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void independentArchiveImportsWithoutSourceAndCaseInsensitiveLongNamesStayValid() throws Exception {
        var archive = archive("standalone");
        assertThat(upload(zip("text-format.json", mapper.writeValueAsBytes(archive)), 201).path("name").asText()).isEqualTo("standalone");
        ((ObjectNode) archive.path("format")).put("name", "STANDALONE");
        assertThat(upload(zip("text-format.json", mapper.writeValueAsBytes(archive)), 201).path("name").asText()).isEqualTo("STANDALONE 匯入 1");
        String longName = "x".repeat(194) + "😀" + "xxxx";
        create(longName);
        ((ObjectNode) archive.path("format")).put("name", longName);
        var result = upload(zip("text-format.json", mapper.writeValueAsBytes(archive)), 201);
        assertThat(result.path("name").asText()).isEqualTo("x".repeat(194) + " 匯入 1").hasSizeLessThanOrEqualTo(200);
    }

    @Test
    void invalidVersionTypeAndFieldDefinitionsNeverCreatePartialRecords() throws Exception {
        var version = archive("invalid").put("schemaVersion", 2);
        var fractionalVersion = archive("invalid").put("schemaVersion", 1.5);
        var type = archive("invalid").put("archiveType", "REQUEST");
        var missing = archive("invalid"); missing.remove("format");
        var empty = archive("invalid"); ((ObjectNode) empty.path("format")).putArray("fields");
        var reserved = archive("invalid"); ((ObjectNode) reserved.path("format").path("fields").get(0)).put("key", "LABEL.X");
        var duplicate = archive("invalid"); ((ObjectNode) duplicate.path("format").path("fields").get(1)).put("key", "NAME");
        var width = archive("invalid"); ((ObjectNode) width.path("format").path("fields").get(0)).put("length", 0);
        for (var invalid : List.of(version, fractionalVersion, type, missing, empty, reserved, duplicate, width)) {
            upload(zip("text-format.json", mapper.writeValueAsBytes(invalid)), 400);
            assertThat(repository.count()).isZero();
        }
        for (String json : List.of("null", "{", archive("invalid") + " {}",
                "{\"schemaVersion\":1,\"schemaVersion\":1,\"archiveType\":\"TEXT_FORMAT\"}")) {
            upload(zip("text-format.json", json.getBytes(StandardCharsets.UTF_8)), 400);
            assertThat(repository.count()).isZero();
        }
    }

    @Test
    void malformedArchivesPathsAndUnexpectedEntriesAreRejectedAtomically() throws Exception {
        byte[] json = mapper.writeValueAsBytes(archive("invalid"));
        for (String name : List.of("../text-format.json", "/text-format.json", "dir/text-format.json", "C:\\text-format.json", "environment.json")) {
            assertThat(upload(zip(name, json), 400).path("code").asText()).isEqualTo("TEXT_FORMAT_IMPORT_ENTRY_INVALID");
        }
        assertThat(upload(zip("text-format.json", json, true), 400).path("code").asText()).isEqualTo("TEXT_FORMAT_IMPORT_ENTRY_INVALID");
        upload("not a ZIP".getBytes(StandardCharsets.UTF_8), 400);
        upload(new byte[0], 400);
        assertThat(repository.count()).isZero();
    }

    @Test
    void compressedAndExpandedFileSizeAreBothBounded() throws Exception {
        assertThat(upload(new byte[2 * 1024 * 1024 + 1], 400).path("code").asText()).isEqualTo("TEXT_FORMAT_IMPORT_TOO_LARGE");
        byte[] expanded = " ".repeat(2 * 1024 * 1024 + 1).getBytes(StandardCharsets.UTF_8);
        byte[] compressed = zip("text-format.json", expanded);
        assertThat(compressed.length).isLessThan(10000);
        assertThat(upload(compressed, 400).path("code").asText()).isEqualTo("TEXT_FORMAT_IMPORT_TOO_LARGE");
        assertThat(repository.count()).isZero();
    }

    @Test
    void sourceIdentifiersAndInjectedRequestValuesAreNeverPersisted() throws Exception {
        var archive = archive("injected");
        var format = (ObjectNode) archive.path("format");
        format.put("id", 999999).put("version", 88).put("requestBody", "DO_NOT_IMPORT");
        ((ObjectNode) format.path("fields").get(0)).put("value", "{{DO_NOT_IMPORT}}");
        var imported = upload(zip("text-format.json", mapper.writeValueAsBytes(archive)), 201);
        assertThat(imported.path("id").asLong()).isNotEqualTo(999999);
        assertThat(imported.path("version").asLong()).isZero();
        assertThat(imported.toString()).doesNotContain("DO_NOT_IMPORT", "\"value\"", "requestBody");
        assertThat(rest.getForObject(API, String.class)).doesNotContain("DO_NOT_IMPORT");
    }

    private JsonNode create(String name) throws Exception {
        var response = rest.postForEntity(API, new HttpEntity<>(draft(name).toString(), jsonHeaders()), String.class);
        assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(201);
        return mapper.readTree(response.getBody());
    }

    private ObjectNode draft(String name) {
        var node = mapper.createObjectNode().put("name", name).put("description", "分享測試");
        node.putArray("fields").addObject().put("key", "NAME").put("label", "名稱").put("type", "CHAR").put("length", 12).put("decimal", 0);
        node.withArray("fields").addObject().put("key", "RATE").put("label", "利率").put("type", "NUMBER").put("length", 2).put("decimal", 4);
        return node;
    }

    private ObjectNode archive(String name) {
        var archive = mapper.createObjectNode().put("schemaVersion", 1).put("archiveType", "TEXT_FORMAT");
        archive.set("format", draft(name));
        return archive;
    }

    private byte[] zip(String name, byte[] json) throws Exception { return zip(name, json, false); }
    private byte[] zip(String name, byte[] json, boolean extra) throws Exception {
        try (var output = new ByteArrayOutputStream(); var zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name)); zip.write(json); zip.closeEntry();
            if (extra) { zip.putNextEntry(new ZipEntry("extra.json")); zip.write(json); zip.closeEntry(); }
            zip.finish(); return output.toByteArray();
        }
    }

    private JsonNode upload(byte[] bytes, int status) throws Exception {
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("file", new ByteArrayResource(bytes) { @Override public String getFilename() { return "text.zip"; } });
        var headers = new HttpHeaders(); headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        var response = rest.postForEntity(API + "/import", new HttpEntity<>(form, headers), String.class);
        assertThat(response.getStatusCode().value()).as(response.getBody()).isEqualTo(status);
        return mapper.readTree(response.getBody());
    }

    private HttpHeaders jsonHeaders() { var headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON); return headers; }
}
