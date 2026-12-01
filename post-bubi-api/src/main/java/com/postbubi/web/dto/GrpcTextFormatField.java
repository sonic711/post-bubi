package com.postbubi.web.dto;

import com.postbubi.grpc.GrpcFixedWidth;

public record GrpcTextFormatField(String key, String label, String type, Integer length, Integer decimal) {
    public GrpcFixedWidth.Field emptyValue() { return new GrpcFixedWidth.Field(key, label, type, length, decimal, ""); }
}
