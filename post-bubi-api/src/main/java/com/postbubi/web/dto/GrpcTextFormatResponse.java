package com.postbubi.web.dto;

import java.time.Instant;
import java.util.List;

public record GrpcTextFormatResponse(Long id, String name, String description, Long version, Instant updatedAt, List<GrpcTextFormatField> fields) {}
