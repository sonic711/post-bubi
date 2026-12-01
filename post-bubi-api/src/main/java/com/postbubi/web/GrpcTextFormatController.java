package com.postbubi.web;

import java.util.List;
import com.postbubi.service.GrpcTextFormatService;
import com.postbubi.web.dto.GrpcTextFormatResponse;
import com.postbubi.web.dto.GrpcTextFormatWriteRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grpc/text-formats")
public class GrpcTextFormatController {
    private final GrpcTextFormatService service;
    public GrpcTextFormatController(GrpcTextFormatService service) { this.service = service; }
    @GetMapping public List<GrpcTextFormatResponse> list() { return service.list(); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public GrpcTextFormatResponse create(@RequestBody GrpcTextFormatWriteRequest request) { return service.create(request); }
    @PutMapping("/{id}")
    public GrpcTextFormatResponse update(@PathVariable Long id, @RequestBody GrpcTextFormatWriteRequest request) { return service.update(id, request); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }
}
