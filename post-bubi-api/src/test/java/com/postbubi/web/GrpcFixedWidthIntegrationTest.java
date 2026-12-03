package com.postbubi.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.google.protobuf.ByteString;
import com.google.protobuf.DescriptorProtos;
import com.google.protobuf.Descriptors;
import com.google.protobuf.DynamicMessage;
import com.postbubi.cli.HeadlessGrpcCli;
import com.postbubi.grpc.GrpcFixedWidth;
import com.postbubi.grpc.GrpcFixedWidthCodec;
import com.postbubi.grpcbur.BurCodecService;
import io.grpc.MethodDescriptor;
import io.grpc.Server;
import io.grpc.ServerServiceDefinition;
import io.grpc.ServiceDescriptor;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.protobuf.ProtoFileDescriptorSupplier;
import io.grpc.protobuf.ProtoUtils;
import io.grpc.protobuf.services.ProtoReflectionService;
import io.grpc.stub.ServerCalls;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:fixed-width;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GrpcFixedWidthIntegrationTest {
    @Autowired private TestRestTemplate rest;
    @Autowired private ObjectMapper mapper;
    @Autowired private BurCodecService bur;
    private Server server;
    private final List<byte[]> received = new CopyOnWriteArrayList<>();

    @BeforeEach
    void startTarget() throws Exception {
        var payload = DescriptorProtos.DescriptorProto.newBuilder().setName("Payload")
                .addField(field("data", 1, DescriptorProtos.FieldDescriptorProto.Type.TYPE_BYTES, null))
                .addField(field("charsets", 2, DescriptorProtos.FieldDescriptorProto.Type.TYPE_STRING, null))
                .addField(field("format", 3, DescriptorProtos.FieldDescriptorProto.Type.TYPE_STRING, null));
        var request = DescriptorProtos.DescriptorProto.newBuilder().setName("Request")
                .addField(field("payload", 1, DescriptorProtos.FieldDescriptorProto.Type.TYPE_MESSAGE, ".fixed.Payload"));
        var response = DescriptorProtos.DescriptorProto.newBuilder().setName("Response")
                .addField(field("data", 1, DescriptorProtos.FieldDescriptorProto.Type.TYPE_BYTES, null));
        var file = Descriptors.FileDescriptor.buildFrom(DescriptorProtos.FileDescriptorProto.newBuilder()
                .setName("fixed.proto").setPackage("fixed").setSyntax("proto3").addMessageType(payload).addMessageType(request).addMessageType(response)
                .addService(DescriptorProtos.ServiceDescriptorProto.newBuilder().setName("Service").addMethod(
                        DescriptorProtos.MethodDescriptorProto.newBuilder().setName("Echo").setInputType(".fixed.Request").setOutputType(".fixed.Response"))).build(), new Descriptors.FileDescriptor[0]);
        var method = file.findServiceByName("Service").findMethodByName("Echo");
        var grpc = MethodDescriptor.<DynamicMessage, DynamicMessage>newBuilder().setType(MethodDescriptor.MethodType.UNARY)
                .setFullMethodName("fixed.Service/Echo")
                .setRequestMarshaller(ProtoUtils.marshaller(DynamicMessage.getDefaultInstance(method.getInputType())))
                .setResponseMarshaller(ProtoUtils.marshaller(DynamicMessage.getDefaultInstance(method.getOutputType()))).build();
        var service = ServiceDescriptor.newBuilder("fixed.Service").setSchemaDescriptor((ProtoFileDescriptorSupplier) () -> file).addMethod(grpc).build();
        server = NettyServerBuilder.forPort(0).addService(ServerServiceDefinition.builder(service).addMethod(grpc,
                ServerCalls.asyncUnaryCall((incoming, observer) -> {
                    var incomingPayload = (DynamicMessage) incoming.getField(method.getInputType().findFieldByName("payload"));
                    ByteString bytes = (ByteString) incomingPayload.getField(incomingPayload.getDescriptorForType().findFieldByName("data"));
                    received.add(bytes.toByteArray());
                    observer.onNext(DynamicMessage.newBuilder(method.getOutputType()).setField(method.getOutputType().findFieldByName("data"), bytes).build());
                    observer.onCompleted();
                })).build()).addService(ProtoReflectionService.newInstance()).build().start();
    }

    @AfterEach
    void stopTarget() throws Exception { server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS); }

    @Test
    void importsBurTextByOriginalByteBoundariesWithoutChangingUtf8Execution() throws Exception {
        byte[] name = bur.encode("測試戶名");
        assertThat(name).hasSize(10);
        var bytes = new java.io.ByteArrayOutputStream();
        bytes.write(bur.encode("0".repeat(168)));
        bytes.write(name);
        bytes.write(bur.encode(" ".repeat(70)));
        bytes.write(bur.encode(" ".repeat(14)));
        assertThat(bytes.size()).isEqualTo(262);
        String source = bur.decode(bytes.toByteArray());
        assertThat(bur.encode(source)).isEqualTo(bytes.toByteArray());
        var fields = new ArrayList<>(new GrpcFixedWidthCodec(mapper).fixedLabel().fields());
        fields.add(new GrpcFixedWidth.Field("NAME", "名稱", "CHAR", 80, 0, "old"));
        fields.add(new GrpcFixedWidth.Field("BCSSNO", "帳號", "CHAR", 14, 0, "old"));
        var config = new GrpcFixedWidth(true, "BUR fixture", fields, GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT, null, null);
        var request = request(config);
        request.put("body", mapper.writeValueAsString(mapper.createObjectNode().set("payload", mapper.createObjectNode()
                .put("charsets", "UTF8").put("format", "TEXT").put("data", source))));
        assertThat(postError("/api/grpc/fixed-width/import-body", request).path("message").asText()).contains("預期 262 bytes，實際 264 bytes");
        var imported = post("/api/grpc/fixed-width/import-body?sourceEncoding=BUR", request);
        assertThat(imported.path("fields").get(44).path("value").asText()).isEqualTo("測試戶名");
        assertThat(imported.path("fields").get(45).path("value").asText()).isEmpty();
        assertThat(imported.path("layout").asText()).isEqualTo(GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT);
        assertThat(request.path("fixedWidth").path("fields").get(44).path("value").asText()).isEqualTo("old");
        assertThat(received).isEmpty();
        ((ObjectNode) request.path("fixedWidth").path("fields").get(45)).put("type", "NUMBER");
        assertThat(postError("/api/grpc/fixed-width/import-body?sourceEncoding=BUR", request).path("message").asText()).contains("BCSSNO", "NUMBER");
        ((ObjectNode) request.path("fixedWidth").path("fields").get(45)).put("type", "CHAR");
        ((ObjectNode) request.path("fixedWidth").path("fields").get(44)).put("length", 1);
        ((ObjectNode) request.path("fixedWidth").path("fields").get(45)).put("length", 93);
        assertThat(postError("/api/grpc/fixed-width/import-body?sourceEncoding=BUR", request).path("message").asText()).contains("NAME", "BUR");
        assertThat(postError("/api/grpc/fixed-width/import-body?sourceEncoding=BIG5", request).path("code").asText()).isEqualTo("GRPC_FIXED_WIDTH_SOURCE_ENCODING_INVALID");
    }

    @Test
    void z2401PreviewImportAndSingleExecutionDeliverRawUtf8Bytes() throws Exception {
        GrpcFixedWidth preset;
        try (var stream = getClass().getResourceAsStream("/grpc/fixed-width-z2401.json")) {
            preset = mapper.readValue(stream, GrpcFixedWidth.class);
        }
        var config = new GrpcFixedWidth(true, preset.name(), preset.fields().stream().map(field -> field.withValue(switch (field.key()) {
            case "NAME" -> "測試零壹";
            case "BRNO" -> "27";
            case "COUPON" -> "1.25";
            case "BTYPE" -> "B";
            default -> "";
        })).toList());
        var request = request(config);
        var preview = post("/api/grpc/fixed-width/preview", request);
        assertThat(preview.path("byteLength").asInt()).isEqualTo(676);
        assertThat(received).isEmpty();
        var invalid = request.deepCopy().put("body", mapper.writeValueAsString(mapper.readTree(preview.path("body").asText()).deepCopy()));
        ObjectNode body = (ObjectNode) mapper.readTree(invalid.path("body").asText());
        ((ObjectNode) body.path("payload")).put("data", "  " + preview.path("data").asText());
        invalid.put("body", body.toString());
        var rejected = postError("/api/grpc/fixed-width/import-body", invalid);
        assertThat(rejected.path("message").asText()).contains("676 bytes，實際 678 bytes");
        request.put("body", preview.path("body").asText());
        assertThat(post("/api/grpc/fixed-width/import-body", request).path("fields")).hasSize(39);
        var result = post("/api/grpc/execute", request);
        assertThat(result.path("statusCode").asText()).isEqualTo("OK");
        byte[] bytes = received.get(0);
        assertThat(bytes).hasSize(676);
        assertThat(new String(bytes, 175, 12, StandardCharsets.UTF_8)).isEqualTo("測試零壹");
        assertThat(new String(bytes, 269, 3, StandardCharsets.UTF_8)).isEqualTo("027");
        assertThat(new String(bytes, 423, 6, StandardCharsets.UTF_8)).isEqualTo("012500");
        assertThat(bytes[663]).isEqualTo((byte) 'B');
    }

    @Test
    void prepareAndEveryBatchModeUseTheSameCompositionAndSingleIncrement() throws Exception {
        var request = request(smallConfig());
        rule(request);
        var prepared = post("/api/grpc/prepare", request);
        assertThat(mapper.readTree(prepared.path("body").asText()).path("payload").path("data").asText()).isEqualTo("測試零壹0010");
        var execution = request.deepCopy().put("body", prepared.path("body").asText());
        execution.remove("fixedWidth");
        ((ObjectNode) execution.path("fieldRules").get(0)).put("action", "NONE");
        post("/api/grpc/execute", execution);
        assertThat(new String(received.get(0), StandardCharsets.UTF_8)).isEqualTo("測試零壹0010");
        received.clear();
        for (String mode : List.of("CONCURRENCY", "RESPONSE_INTERVAL", "DEADLINE")) {
            ObjectNode batch = mapper.createObjectNode().put("mode", mode).put("totalCount", 2)
                    .put("maxConcurrency", 1).put("intervalMillis", 0).put("deadlineMillis", 10000);
            batch.set("grpcRequest", request);
            long run = post("/api/grpc/batch-runs", batch).path("id").asLong();
            awaitRun(run);
        }
        assertThat(received).hasSize(6);
        assertThat(received.stream().map(bytes -> new String(bytes, StandardCharsets.UTF_8)).toList())
                .containsExactly("測試零壹0010", "測試零壹0011", "測試零壹0010", "測試零壹0011", "測試零壹0010", "測試零壹0011");
        request.putArray("fieldRules");
        var batch = mapper.createObjectNode().put("mode", "CONCURRENCY").put("totalCount", 1).put("maxConcurrency", 1);
        batch.set("grpcRequest", request);
        awaitRun(post("/api/grpc/batch-runs", batch).path("id").asLong());
        assertThat(new String(received.get(6), StandardCharsets.UTF_8)).isEqualTo("測試零壹0009");
    }

    @Test
    void invalidFixedWidthRejectsBeforeNetworkAndBatchScheduling() throws Exception {
        var request = request(new GrpcFixedWidth(true, "invalid", List.of(new GrpcFixedWidth.Field("NAME", "名稱", "CHAR", 2, 0, "中文"))));
        assertThat(postError("/api/grpc/execute", request).path("code").asText()).isEqualTo("GRPC_FIXED_WIDTH_INVALID");
        var batch = mapper.createObjectNode().put("mode", "CONCURRENCY").put("totalCount", 2).put("maxConcurrency", 1);
        batch.set("grpcRequest", request);
        assertThat(postError("/api/grpc/batch-runs", batch).path("code").asText()).isEqualTo("GRPC_FIXED_WIDTH_INVALID");
        assertThat(received).isEmpty();
    }

    @Test
    void cliReadsExportedConfigAndEnvironmentWithoutEncodingTwice() throws Exception {
        var codec = new GrpcFixedWidthCodec(mapper);
        var fields = new ArrayList<>(codec.fixedLabel().fields());
        fields.addAll(smallConfig().fields());
        var config = new GrpcFixedWidth(true, "exported snapshot", fields, GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT, 999999L, 42L);
        var request = request(config);
        var payload = mapper.createObjectNode().put("requestType", "GRPC").put("grpcHost", "127.0.0.1")
                .put("grpcPort", server.getPort()).put("grpcPlaintext", true).put("grpcServiceName", "fixed.Service")
                .put("grpcMethodName", "Echo").put("grpcBody", request.path("body").asText()).put("grpcEncodePayloadDataBase64", true);
        payload.set("grpcFixedWidth", mapper.valueToTree(config));
        for (JsonNode field : payload.path("grpcFixedWidth").path("fields")) {
            if (field.path("key").asText().equals("NAME")) ((ObjectNode) field).put("value", "{{name}}");
        }
        var root = mapper.createObjectNode().put("schemaVersion", 3).put("archiveType", "REQUEST");
        root.putArray("collections").addObject().put("id", 1).put("name", "Fixed Test");
        root.putArray("requests").addObject().put("collectionId", 1).put("name", "Fixed CLI").put("type", "GRPC").put("payloadJson", payload.toString());
        var archive = Files.createTempFile("fixed-cli-", ".zip");
        var output = Files.createTempFile("fixed-cli-", ".json");
        try {
            try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                zip.putNextEntry(new ZipEntry("collection.json")); zip.write(mapper.writeValueAsBytes(root)); zip.closeEntry();
            }
            int exit = new HeadlessGrpcCli().run(new String[]{"run-grpc", "--archive", archive.toString(), "--request", "Fixed CLI", "--var", "name=測試零壹", "--output", output.toString()});
            assertThat(exit).isZero();
            assertThat(received.get(0)).hasSize(184);
            assertThat(new String(received.get(0), 168, 16, StandardCharsets.UTF_8)).isEqualTo("測試零壹0009");
            String data = mapper.readTree(mapper.readTree(Files.readString(output)).path("body").asText()).path("data").asText();
            assertThat(Base64.getDecoder().decode(data)).isEqualTo(received.get(0));
        } finally { Files.deleteIfExists(archive); Files.deleteIfExists(output); }
    }

    private GrpcFixedWidth smallConfig() {
        return new GrpcFixedWidth(true, "fixture", List.of(
                new GrpcFixedWidth.Field("NAME", "名稱", "CHAR", 12, 0, "測試零壹"),
                new GrpcFixedWidth.Field("SEQ", "序號", "NUMBER", 4, 0, "9")));
    }

    private ObjectNode request(GrpcFixedWidth config) {
        var request = mapper.createObjectNode().put("host", "127.0.0.1").put("port", server.getPort()).put("plaintext", true)
                .put("serviceName", "fixed.Service").put("methodName", "Echo").put("encodePayloadDataBase64", true).put("timeoutMillis", 30000)
                .put("body", "{\"payload\":{\"charsets\":\"UTF8\",\"format\":\"TEXT\",\"data\":\"not used\"}}");
        request.set("fixedWidth", mapper.valueToTree(config));
        return request;
    }

    private void rule(ObjectNode request) {
        request.putArray("fieldRules").addObject().put("id", "seq").put("name", "序號").put("color", "#AB005F").put("enabled", true)
                .put("action", "INCREMENT").put("targetType", "GRPC_PAYLOAD_DATA_RANGE").put("start", 13).put("end", 16);
    }

    private void awaitRun(long id) throws Exception {
        for (int i = 0; i < 100; i++) {
            JsonNode run = rest.getForObject("/api/grpc/batch-runs/" + id, JsonNode.class);
            if (!run.path("status").asText().equals("RUNNING")) {
                assertThat(run.path("status").asText()).isEqualTo("COMPLETED");
                assertThat(run.path("failedCount").asInt()).isZero();
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Batch did not complete");
    }

    private JsonNode post(String path, Object value) throws Exception {
        var headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
        var response = rest.postForEntity(path, new HttpEntity<>(mapper.writeValueAsString(value), headers), String.class);
        assertThat(response.getStatusCode().is2xxSuccessful()).as(response.getBody()).isTrue();
        return mapper.readTree(response.getBody());
    }

    private JsonNode postError(String path, Object value) throws Exception {
        var headers = new HttpHeaders(); headers.setContentType(MediaType.APPLICATION_JSON);
        var response = rest.postForEntity(path, new HttpEntity<>(mapper.writeValueAsString(value), headers), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        return mapper.readTree(response.getBody());
    }

    private DescriptorProtos.FieldDescriptorProto field(String name, int number, DescriptorProtos.FieldDescriptorProto.Type type, String typeName) {
        var field = DescriptorProtos.FieldDescriptorProto.newBuilder().setName(name).setNumber(number).setType(type);
        if (typeName != null) field.setTypeName(typeName);
        return field.build();
    }
}
