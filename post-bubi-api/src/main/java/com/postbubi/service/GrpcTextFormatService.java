package com.postbubi.service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.postbubi.domain.GrpcTextFormatEntity;
import com.postbubi.grpc.GrpcFixedWidth;
import com.postbubi.grpc.GrpcFixedWidthCodec;
import com.postbubi.repository.GrpcTextFormatRepository;
import com.postbubi.web.dto.GrpcTextFormatField;
import com.postbubi.web.dto.GrpcTextFormatResponse;
import com.postbubi.web.dto.GrpcTextFormatWriteRequest;
import com.postbubi.web.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GrpcTextFormatService {
    private final GrpcTextFormatRepository repository;
    private final ObjectMapper mapper;
    private final GrpcFixedWidthCodec codec;

    public GrpcTextFormatService(GrpcTextFormatRepository repository, ObjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
        this.codec = new GrpcFixedWidthCodec(mapper);
    }

    @Transactional(readOnly = true)
    public List<GrpcTextFormatResponse> list() { return repository.findAllByOrderByNameAsc().stream().map(this::response).toList(); }

    @Transactional(readOnly = true)
    public GrpcTextFormatResponse get(Long id) { return response(find(id)); }

    @Transactional
    public GrpcTextFormatResponse importFormat(GrpcTextFormatWriteRequest request) {
        String base = name(request.name());
        String candidate = base;
        int sequence = 1;
        while (repository.existsByNameIgnoreCase(candidate)) {
            String suffix = " 匯入 " + sequence++;
            int end = Math.min(base.length(), 200 - suffix.length());
            if (end > 0 && Character.isHighSurrogate(base.charAt(end - 1))) end--;
            candidate = base.substring(0, end) + suffix;
        }
        return create(new GrpcTextFormatWriteRequest(candidate, request.description(), null, request.fields()));
    }

    @Transactional
    public GrpcTextFormatResponse create(GrpcTextFormatWriteRequest request) {
        String name = name(request.name());
        if (repository.existsByNameIgnoreCase(name)) throw error(HttpStatus.CONFLICT, "TEXT_FORMAT_NAME_DUPLICATE", "Text 格式名稱已存在。");
        GrpcTextFormatEntity entity = new GrpcTextFormatEntity();
        updateFields(entity, request, name);
        return response(repository.saveAndFlush(entity));
    }

    @Transactional
    public GrpcTextFormatResponse update(Long id, GrpcTextFormatWriteRequest request) {
        GrpcTextFormatEntity entity = find(id);
        if (!Objects.equals(request.version(), entity.getVersion())) throw error(HttpStatus.CONFLICT, "TEXT_FORMAT_VERSION_CONFLICT", "格式已被更新，請重新載入後再編輯。");
        String name = name(request.name());
        if (repository.existsByNameIgnoreCaseAndIdNot(name, id)) throw error(HttpStatus.CONFLICT, "TEXT_FORMAT_NAME_DUPLICATE", "Text 格式名稱已存在。");
        updateFields(entity, request, name);
        return response(repository.saveAndFlush(entity));
    }

    @Transactional
    public void delete(Long id) { repository.delete(find(id)); }

    private void updateFields(GrpcTextFormatEntity entity, GrpcTextFormatWriteRequest request, String name) {
        if (request.fields() == null || request.fields().isEmpty() || request.fields().size() > 200 || request.fields().stream().anyMatch(Objects::isNull)) {
            throw error(HttpStatus.BAD_REQUEST, "TEXT_FORMAT_FIELDS_INVALID", "Text 格式必須包含 1 至 200 欄。");
        }
        if (request.description() != null && request.description().length() > 1000) throw error(HttpStatus.BAD_REQUEST, "TEXT_FORMAT_DESCRIPTION_INVALID", "說明不可超過 1000 字。");
        var fields = request.fields().stream().map(field -> new GrpcTextFormatField(field.key() == null ? "" : field.key().trim(),
                field.label() == null ? "" : field.label().trim(), field.type(), field.length(), field.decimal() == null ? 0 : field.decimal())).toList();
        var combined = new ArrayList<>(codec.fixedLabel().fields());
        combined.addAll(fields.stream().map(GrpcTextFormatField::emptyValue).toList());
        codec.validateConfig(new GrpcFixedWidth(true, name, combined, GrpcFixedWidthCodec.LABEL_TEXT_LAYOUT, null, null));
        try { entity.setFieldsJson(mapper.writeValueAsString(fields)); }
        catch (IOException exception) { throw new IllegalStateException("無法保存 Text 格式。", exception); }
        entity.setName(name);
        entity.setDescription(request.description() == null ? "" : request.description().trim());
    }

    private GrpcTextFormatResponse response(GrpcTextFormatEntity entity) {
        try {
            List<GrpcTextFormatField> fields = mapper.readerForListOf(GrpcTextFormatField.class).readValue(entity.getFieldsJson());
            return new GrpcTextFormatResponse(entity.getId(), entity.getName(), entity.getDescription(), entity.getVersion(), entity.getUpdatedAt(), fields);
        } catch (IOException exception) { throw new IllegalStateException("無法讀取 Text 格式。", exception); }
    }

    private GrpcTextFormatEntity find(Long id) {
        return repository.findById(id).orElseThrow(() -> error(HttpStatus.NOT_FOUND, "TEXT_FORMAT_NOT_FOUND", "Text 格式不存在。"));
    }

    private String name(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 200) throw error(HttpStatus.BAD_REQUEST, "TEXT_FORMAT_NAME_INVALID", "請填寫 1 至 200 字的格式名稱。");
        return value.trim();
    }

    private ApiException error(HttpStatus status, String code, String message) { return new ApiException(status, code, message); }
}
