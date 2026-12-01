package com.postbubi.web.dto;

import java.util.List;

public record GrpcTextFormatWriteRequest(String name, String description, Long version, List<GrpcTextFormatField> fields) {}
