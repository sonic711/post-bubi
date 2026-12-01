package com.postbubi.workspace;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.postbubi.service.GrpcTextFormatService;
import com.postbubi.web.dto.GrpcTextFormatField;
import com.postbubi.web.dto.GrpcTextFormatResponse;
import com.postbubi.web.dto.GrpcTextFormatWriteRequest;
import com.postbubi.web.error.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class GrpcTextFormatArchiveService {
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final String JSON_FILE = "text-format.json";
    private final GrpcTextFormatService formats;
    private final ObjectMapper mapper;

    public GrpcTextFormatArchiveService(GrpcTextFormatService formats, ObjectMapper mapper) {
        this.formats = formats;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public byte[] exportFormat(Long id) {
        var source = formats.get(id);
        var archive = new Archive(1, "TEXT_FORMAT", Instant.now().toString(),
                new StoredFormat(source.name(), source.description(), source.fields()));
        try (var output = new ByteArrayOutputStream(); var zip = new ZipOutputStream(output)) {
            byte[] json = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(archive);
            if (json.length > MAX_BYTES) throw new ApiException(HttpStatus.BAD_REQUEST, "TEXT_FORMAT_EXPORT_TOO_LARGE", "Text 格式超過 2 MiB 匯出上限。");
            zip.putNextEntry(new ZipEntry(JSON_FILE));
            zip.write(json);
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        } catch (IOException exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "TEXT_FORMAT_EXPORT_FAILED", "Text 格式匯出失敗。");
        }
    }

    @Transactional
    public GrpcTextFormatResponse importFormat(MultipartFile file) {
        if (file == null || file.isEmpty()) throw invalid("FILE_REQUIRED", "請選擇 Text 格式 ZIP。");
        if (file.getSize() > MAX_BYTES) throw invalid("TOO_LARGE", "ZIP 檔不可超過 2 MiB。");
        byte[] json = readJson(file);
        Archive archive;
        try {
            archive = mapper.readerFor(Archive.class).with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                    .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).readValue(json);
        } catch (IOException exception) { throw invalid("JSON_INVALID", "text-format.json 格式錯誤。"); }
        if (archive == null || !Integer.valueOf(1).equals(archive.schemaVersion())
                || !"TEXT_FORMAT".equals(archive.archiveType()) || archive.format() == null) {
            throw invalid("SCHEMA_NOT_SUPPORTED", "不支援的 Text 格式封存版本或類型。");
        }
        var source = archive.format();
        return formats.importFormat(new GrpcTextFormatWriteRequest(source.name(), source.description(), null, source.fields()));
    }

    private byte[] readJson(MultipartFile file) {
        byte[] json = null;
        try (var zip = new ZipInputStream(file.getInputStream())) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory() || !JSON_FILE.equals(entry.getName()) || json != null) {
                    throw invalid("ENTRY_INVALID", "ZIP 僅可包含一個根目錄 text-format.json。");
                }
                if (entry.getSize() > MAX_BYTES) throw invalid("TOO_LARGE", "解壓後 JSON 不可超過 2 MiB。");
                json = zip.readNBytes(MAX_BYTES + 1);
                if (json.length > MAX_BYTES) throw invalid("TOO_LARGE", "解壓後 JSON 不可超過 2 MiB。");
            }
        } catch (IOException | IllegalArgumentException exception) { throw invalid("ZIP_INVALID", "ZIP 檔讀取失敗。"); }
        if (json == null) throw invalid("JSON_REQUIRED", "ZIP 必須包含 text-format.json。");
        return json;
    }

    private ApiException invalid(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "TEXT_FORMAT_IMPORT_" + code, message);
    }

    private record Archive(Integer schemaVersion, String archiveType, String exportedAt, StoredFormat format) {}
    private record StoredFormat(String name, String description, List<GrpcTextFormatField> fields) {}
}
