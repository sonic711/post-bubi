package com.postbubi.grpc;

import java.util.List;

public record GrpcFixedWidth(Boolean enabled, String name, List<Field> fields, String layout, Long textFormatId, Long textFormatVersion) {
    public GrpcFixedWidth(Boolean enabled, String name, List<Field> fields) {
        this(enabled, name, fields, null, null, null);
    }

    public GrpcFixedWidth withFields(List<Field> fields) {
        return new GrpcFixedWidth(enabled, name, fields, layout, textFormatId, textFormatVersion);
    }
    public record Field(String key, String label, String type, Integer length, Integer decimal, String value) {
        public Field withValue(String value) {
            return new Field(key, label, type, length, decimal, value);
        }
    }
}
