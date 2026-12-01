package com.postbubi.web;

import java.util.List;
import com.postbubi.service.GrpcTextFormatService;
import com.postbubi.web.dto.GrpcTextFormatResponse;
import com.postbubi.web.dto.GrpcTextFormatWriteRequest;
import com.postbubi.workspace.GrpcTextFormatArchiveService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/grpc/text-formats")
public class GrpcTextFormatController {
    private final GrpcTextFormatService service;
    private final GrpcTextFormatArchiveService archive;
    public GrpcTextFormatController(GrpcTextFormatService service, GrpcTextFormatArchiveService archive) {
        this.service = service;
        this.archive = archive;
    }
    @GetMapping public List<GrpcTextFormatResponse> list() { return service.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public GrpcTextFormatResponse create(@RequestBody GrpcTextFormatWriteRequest request) { return service.create(request); }
    @PutMapping("/{id}")
    public GrpcTextFormatResponse update(@PathVariable Long id, @RequestBody GrpcTextFormatWriteRequest request) { return service.update(id, request); }
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("application/zip"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("post-bubi-text-format-" + id + ".zip").build().toString())
                .body(archive.exportFormat(id));
    }
    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public GrpcTextFormatResponse importFormat(@RequestParam("file") MultipartFile file) { return archive.importFormat(file); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
