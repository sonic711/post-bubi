package com.postbubi.web;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.postbubi.execution.ExecutionCancellationService;
import com.postbubi.execution.ExecutionCancellationService.ExecutionHandle;
import com.postbubi.grpc.GrpcExecuteService;
import com.postbubi.web.dto.GrpcExecuteRequest;
import com.postbubi.web.dto.GrpcPrepareResponse;
import com.postbubi.grpc.GrpcFixedWidth;
import com.postbubi.grpc.GrpcFixedWidthPreview;
import com.postbubi.web.dto.GrpcExecuteResponse;

@RestController
@RequestMapping("/api/grpc")
public class GrpcExecuteController {

    private final GrpcExecuteService grpcExecuteService;
    private final ExecutionCancellationService executionCancellationService;

    public GrpcExecuteController(
            GrpcExecuteService grpcExecuteService,
            ExecutionCancellationService executionCancellationService
    ) {
        this.grpcExecuteService = grpcExecuteService;
        this.executionCancellationService = executionCancellationService;
    }

    @PostMapping("/prepare")
    public GrpcPrepareResponse prepare(@RequestBody GrpcExecuteRequest request) {
        return grpcExecuteService.prepare(request);
    }

    @GetMapping("/fixed-width/label")
    public GrpcFixedWidth fixedLabel() {
        return grpcExecuteService.fixedLabel();
    }

    @PostMapping("/fixed-width/migrate-label")
    public GrpcFixedWidth migrateLabel(@RequestBody GrpcFixedWidth config) {
        return grpcExecuteService.migrateLabel(config);
    }

    @PostMapping("/fixed-width/preview")
    public GrpcFixedWidthPreview previewFixedWidth(@RequestBody GrpcExecuteRequest request) {
        return grpcExecuteService.previewFixedWidth(request);
    }

    @PostMapping("/fixed-width/import-body")
    public GrpcFixedWidth importFixedWidth(@RequestBody GrpcExecuteRequest request) {
        return grpcExecuteService.importFixedWidth(request);
    }

    @PostMapping("/execute")
    public GrpcExecuteResponse execute(@RequestBody GrpcExecuteRequest request) {
        ExecutionHandle execution = executionCancellationService.start(request.executionId());
        try {
            return grpcExecuteService.execute(request, execution);
        } finally {
            executionCancellationService.finish(execution);
        }
    }
}
