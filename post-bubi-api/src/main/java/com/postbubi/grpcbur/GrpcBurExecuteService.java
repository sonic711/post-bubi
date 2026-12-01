package com.postbubi.grpcbur;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.postbubi.execution.ExecutionCancellationService.ExecutionHandle;
import com.postbubi.fieldrule.RequestFieldRuleService;
import com.postbubi.grpc.GrpcExecuteService;
import com.postbubi.proto.ProtoStorageService;
import com.postbubi.web.dto.GrpcBurExecuteRequest;
import com.postbubi.web.dto.GrpcBurExecuteResponse;
import com.postbubi.web.dto.GrpcExecuteRequest;
import com.postbubi.web.dto.GrpcExecuteResponse;
import com.postbubi.web.dto.HttpNameValue;
import com.postbubi.web.dto.ProtoInspectResponse;
import com.postbubi.web.dto.ProtoRpcDefinition;
import com.postbubi.web.dto.ProtoServiceDefinition;
import com.postbubi.web.error.ApiException;

@Service
public class GrpcBurExecuteService {

    private static final String DEFAULT_SERVICE_NAME = "com.bot.fsap.model.grpc.common.Service";
    private static final String DEFAULT_METHOD_NAME = "rpcPeriphery";
    private static final String DEFAULT_TCPIP_HEADER_HEX = "0F 0F 0F 00 02 65 01 F0 F0 F0 0B 0F";
    private static final int DEFAULT_MCS_HEADER_LENGTH = 72;
    private static final int DEFAULT_BASIC_LABEL_LENGTH = 158;
    private static final String DEFAULT_TOTA_BOX_HEX = "00 00 00 00 00 00";
    private static final int DEFAULT_TIMEOUT_MILLIS = 30000;
    private static final int MIN_TIMEOUT_MILLIS = 1;
    private static final int MAX_TIMEOUT_MILLIS = 300000;
    private static final int BASIC_LABEL_SEQUENCE_START = 7;
    private static final int BASIC_LABEL_SEQUENCE_END = 14;
    private static final int BASIC_LABEL_DAY_START = 87;
    private static final int BASIC_LABEL_DAY_END = 89;
    private static final ZoneId TAIPEI_ZONE_ID = ZoneId.of("Asia/Taipei");
    private static final DateTimeFormatter DAY_OF_MONTH_FORMATTER = DateTimeFormatter.ofPattern("dd");

    private final BurCodecService burCodecService;
    private final GrpcExecuteService grpcExecuteService;
    private final ProtoStorageService protoStorageService;
    private final ObjectMapper objectMapper;
    private final RequestFieldRuleService fieldRuleService;

    public GrpcBurExecuteService(
            BurCodecService burCodecService,
            GrpcExecuteService grpcExecuteService,
            ProtoStorageService protoStorageService,
            ObjectMapper objectMapper,
            RequestFieldRuleService fieldRuleService
    ) {
        this.burCodecService = burCodecService;
        this.grpcExecuteService = grpcExecuteService;
        this.protoStorageService = protoStorageService;
        this.objectMapper = objectMapper;
        this.fieldRuleService = fieldRuleService;
    }

    public GrpcBurExecuteResponse execute(GrpcBurExecuteRequest request, ExecutionHandle execution) {
        ComposedPayload composedPayload = compose(request);
        GrpcExecuteRequest grpcRequest = new GrpcExecuteRequest(
                request.executionId(),
                request.host(),
                request.port(),
                request.plaintext() == null ? Boolean.TRUE : request.plaintext(),
                request.ignoreTlsVerification(),
                parseMetadata(request.metadataText()),
                resolveProtoId(request.protoId(), defaultText(request.serviceName(), DEFAULT_SERVICE_NAME), defaultText(request.methodName(), DEFAULT_METHOD_NAME)),
                defaultText(request.serviceName(), DEFAULT_SERVICE_NAME),
                defaultText(request.methodName(), DEFAULT_METHOD_NAME),
                requestBody(composedPayload.payload()),
                false,
                normalizeTimeout(request.timeoutMillis()),
                List.of(),
                null,
                null
        );
        GrpcExecuteResponse grpcResponse = grpcExecuteService.execute(grpcRequest, execution);
        return new GrpcBurExecuteResponse(
                grpcResponse.statusCode(),
                grpcResponse.statusDescription(),
                grpcResponse.durationMillis(),
                grpcResponse.metadata(),
                grpcResponse.body(),
                grpcResponse.errorMessage(),
                composedPayload.preview(),
                grpcResponse.decodedPayloads()
        );
    }

    public GrpcBurExecuteResponse.GrpcBurRequestPreview preview(GrpcBurExecuteRequest request) {
        return compose(request).preview();
    }

    private ComposedPayload compose(GrpcBurExecuteRequest request) {
        GrpcBurExecuteRequest.GrpcBurSettings settings = request.settings();
        String messageLayout = defaultText(settings == null ? null : settings.messageLayout(), "MCS")
                .toUpperCase(Locale.ROOT);
        if (!List.of("MCS", "TOTA_BOX").contains(messageLayout)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_LAYOUT_INVALID", "電文結構必須為 MCS 或 TOTA_BOX。");
        }
        int mcsHeaderLength = settings == null || settings.mcsHeaderLength() == null
                ? DEFAULT_MCS_HEADER_LENGTH
                : settings.mcsHeaderLength();
        int basicLabelLength = settings == null || settings.basicLabelLength() == null
                ? DEFAULT_BASIC_LABEL_LENGTH
                : settings.basicLabelLength();
        Integer textAreaLength = settings == null ? null : settings.textAreaLength();
        boolean padTextAreaRight = settings == null || !Boolean.FALSE.equals(settings.padTextAreaRight());

        byte[] tcpipHeader = decodeHex(defaultText(request.tcpipHeaderHex(), DEFAULT_TCPIP_HEADER_HEX), "TCPIP Header");
        String mcsHeader = "MCS".equals(messageLayout)
                ? normalizeFixedText(defaultText(request.mcsHeader(), ""), mcsHeaderLength, "MCS Header")
                : "";
        byte[] totaBoxBytes = "TOTA_BOX".equals(messageLayout)
                ? decodeHex(defaultText(settings.totaBoxHex(), DEFAULT_TOTA_BOX_HEX), "TOTA BOX")
                : new byte[0];
        if ("TOTA_BOX".equals(messageLayout) && totaBoxBytes.length != 6) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_TOTA_BOX_LENGTH_INVALID", "TOTA BOX 必須為 6 bytes（12 個 Hex 字元）。");
        }
        String basicLabel = normalizeFixedText(defaultText(request.basicLabel(), ""), basicLabelLength, "Basic Label");
        if (settings != null && settings.fieldRules() != null) {
            basicLabel = fieldRuleService.applyBurBasicLabelRules(
                    basicLabel,
                    settings.fieldRules(),
                    basicLabelSequenceIncrement(request, settings)
            );
        } else {
            basicLabel = applyBasicLabelAutomation(
                    basicLabel,
                    settings != null && Boolean.TRUE.equals(settings.incrementBasicLabelSequence()),
                    settings != null && Boolean.TRUE.equals(settings.fillBasicLabelDayOfMonth()),
                    basicLabelSequenceIncrement(request, settings)
            );
        }
        String textArea = normalizeTextArea(defaultText(request.textArea(), ""), textAreaLength, padTextAreaRight);

        byte[] mcsHeaderBytes = mcsHeader.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] basicLabelBytes = burCodecService.encode(basicLabel);
        byte[] textAreaBytes = burCodecService.encode(textArea);
        byte[] payload = concat(tcpipHeader, mcsHeaderBytes, totaBoxBytes, basicLabelBytes, textAreaBytes);
        if (settings != null && Boolean.TRUE.equals(settings.autoUpdateTcpipLength())) {
            updateTcpipLength(tcpipHeader, payload);
        }

        GrpcBurExecuteResponse.GrpcBurRequestPreview preview = new GrpcBurExecuteResponse.GrpcBurRequestPreview(
                burCodecService.codecName(),
                tcpipHeader.length,
                mcsHeaderBytes.length,
                basicLabelBytes.length,
                basicLabel,
                textAreaBytes.length,
                payload.length,
                encodeHex(payload),
                burCodecService.decode(payload),
                messageLayout,
                totaBoxBytes.length
        );
        return new ComposedPayload(payload, preview);
    }

    private void updateTcpipLength(byte[] header, byte[] payload) {
        if (header.length != 12 || header[0] != 0x0F || header[1] != 0x0F || header[2] != 0x0F
                || header[6] != 0x01 || header[11] != 0x0F) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_TCPIP_HEADER_INVALID",
                    "自動更新長度需要 12-byte TCPIP Header；前 3 bytes 為 0F 0F 0F、第 7 byte 為 01、第 12 byte 為 0F。");
        }
        if (payload.length > 999999) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_PAYLOAD_LENGTH_OVERFLOW", "自動更新長度的電文總長不可超過 999999 bytes。");
        }
        // The wire field stores six decimal digits as packed BCD, not a binary integer.
        byte[] lengthBytes = decodeHex(String.format(Locale.ROOT, "%06d", payload.length), "TCPIP Length");
        System.arraycopy(lengthBytes, 0, payload, 3, lengthBytes.length);
    }

    private int basicLabelSequenceIncrement(
            GrpcBurExecuteRequest request,
            GrpcBurExecuteRequest.GrpcBurSettings settings
    ) {
        if (settings == null) {
            return 0;
        }
        if (settings.fieldRules() == null && !Boolean.TRUE.equals(settings.incrementBasicLabelSequence())) {
            return 0;
        }
        int increment = request.basicLabelSequenceIncrement() == null ? 1 : request.basicLabelSequenceIncrement();
        if (increment <= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "GRPC_BUR_BASIC_LABEL_SEQUENCE_INCREMENT_INVALID",
                    "Basic Label 交易代號遞增值必須為正整數。"
            );
        }
        return increment;
    }

    private String applyBasicLabelAutomation(
            String basicLabel,
            boolean incrementSequence,
            boolean fillDayOfMonth,
            int increment
    ) {
        StringBuilder result = new StringBuilder(basicLabel);
        if (incrementSequence) {
            if (result.length() < BASIC_LABEL_SEQUENCE_END) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "GRPC_BUR_BASIC_LABEL_SEQUENCE_INVALID",
                        "啟用交易代號遞增時，Basic Label 第 8-14 碼必須為 7 碼數字。"
                );
            }
            String sequence = result.substring(BASIC_LABEL_SEQUENCE_START, BASIC_LABEL_SEQUENCE_END);
            if (!sequence.matches("\\d{7}")) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "GRPC_BUR_BASIC_LABEL_SEQUENCE_INVALID",
                        "啟用交易代號遞增時，Basic Label 第 8-14 碼必須為 7 碼數字。"
                );
            }
            long nextSequence = Long.parseLong(sequence) + increment;
            if (nextSequence > 9_999_999L) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "GRPC_BUR_BASIC_LABEL_SEQUENCE_OVERFLOW",
                        "Basic Label 第 8-14 碼遞增後超過 9999999。"
                );
            }
            result.replace(BASIC_LABEL_SEQUENCE_START, BASIC_LABEL_SEQUENCE_END, String.format(Locale.ROOT, "%07d", nextSequence));
        }
        if (fillDayOfMonth) {
            if (result.length() < BASIC_LABEL_DAY_END) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "GRPC_BUR_BASIC_LABEL_DAY_INVALID",
                        "啟用今日日期時，Basic Label 至少需要 89 碼。"
                );
            }
            result.replace(BASIC_LABEL_DAY_START, BASIC_LABEL_DAY_END, DAY_OF_MONTH_FORMATTER.format(LocalDate.now(TAIPEI_ZONE_ID)));
        }
        return result.toString();
    }

    private String requestBody(byte[] payload) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                    "payload", Map.of(
                            "charsets", "BUR",
                            "format", "TEXT",
                            "data", Base64.getEncoder().encodeToString(payload)
                    )
            ));
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "GRPC_BUR_REQUEST_BUILD_FAILED", "gRPC BUR request body 建立失敗。");
        }
    }

    private List<HttpNameValue> parseMetadata(String metadataText) {
        if (metadataText == null || metadataText.isBlank()) {
            return List.of();
        }
        List<HttpNameValue> result = new ArrayList<>();
        for (String line : metadataText.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int delimiter = trimmed.indexOf('=');
            if (delimiter < 0) {
                delimiter = trimmed.indexOf(':');
            }
            if (delimiter <= 0) {
                continue;
            }
            result.add(new HttpNameValue(trimmed.substring(0, delimiter).trim(), trimmed.substring(delimiter + 1).trim(), true));
        }
        return result;
    }

    private String resolveProtoId(String requestedProtoId, String serviceName, String methodName) {
        String normalized = blankToNull(requestedProtoId);
        if (normalized != null) {
            return normalized;
        }
        for (var proto : protoStorageService.list()) {
            try {
                ProtoInspectResponse inspect = protoStorageService.inspect(proto.protoId());
                String packageName = inspect.packageName() == null || inspect.packageName().isBlank() ? "" : inspect.packageName() + ".";
                for (ProtoServiceDefinition service : inspect.services()) {
                    String fullServiceName = packageName + service.name();
                    if (!serviceName.equals(fullServiceName)) {
                        continue;
                    }
                    for (ProtoRpcDefinition method : service.methods()) {
                        if (methodName.equals(method.name())) {
                            return proto.protoId();
                        }
                    }
                }
            } catch (Exception ignored) {
                // Ignore invalid proto candidates; execute will fall back to reflection if no match is found.
            }
        }
        return null;
    }

    private String normalizeFixedText(String value, int length, String label) {
        if (length <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_LENGTH_INVALID", label + " 長度設定必須大於 0。");
        }
        if (value.length() > length) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_TEXT_TOO_LONG", label + " 長度不可超過 " + length + " 字元。");
        }
        return value + " ".repeat(length - value.length());
    }

    private String normalizeTextArea(String value, Integer length, boolean padRight) {
        if (length == null || length <= 0) {
            return value;
        }
        if (value.length() > length) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_TEXT_TOO_LONG", "Text Area 長度不可超過 " + length + " 字元。");
        }
        return padRight ? value + " ".repeat(length - value.length()) : value;
    }

    private int normalizeTimeout(Integer timeoutMillis) {
        int timeout = timeoutMillis == null ? DEFAULT_TIMEOUT_MILLIS : timeoutMillis;
        if (timeout < MIN_TIMEOUT_MILLIS || timeout > MAX_TIMEOUT_MILLIS) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "GRPC_TIMEOUT_INVALID",
                    "Timeout 必須介於 1 至 300000 毫秒。"
            );
        }
        return timeout;
    }

    private byte[] decodeHex(String value, String label) {
        String normalized = value.replaceAll("\\s+", "");
        if (normalized.length() % 2 != 0 || !normalized.matches("[0-9A-Fa-f]*")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "GRPC_BUR_HEX_INVALID", label + " hex 格式錯誤。");
        }
        byte[] result = new byte[normalized.length() / 2];
        for (int index = 0; index < normalized.length(); index += 2) {
            result[index / 2] = (byte) Integer.parseInt(normalized.substring(index, index + 2), 16);
        }
        return result;
    }

    private String encodeHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder();
        for (byte value : bytes) {
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(String.format("%02X", value));
        }
        return builder.toString();
    }

    private byte[] concat(byte[]... parts) {
        int totalLength = 0;
        for (byte[] part : parts) {
            totalLength += part.length;
        }
        byte[] result = new byte[totalLength];
        int offset = 0;
        for (byte[] part : parts) {
            System.arraycopy(part, 0, result, offset, part.length);
            offset += part.length;
        }
        return result;
    }

    private String defaultText(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record ComposedPayload(byte[] payload, GrpcBurExecuteResponse.GrpcBurRequestPreview preview) {
    }
}
