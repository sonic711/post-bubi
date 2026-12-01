package com.postbubi.grpc;

import java.util.List;

public record GrpcFixedWidthPreview(String body, String data, int byteLength, List<FieldPreview> fields, GrpcFixedWidth fixedWidth) {
    public record FieldPreview(String key, String label, int start, int end, int length, int usedBytes, int paddingBytes, String value) {}
}
