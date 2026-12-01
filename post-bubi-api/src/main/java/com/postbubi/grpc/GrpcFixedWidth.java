package com.postbubi.grpc;

import java.util.List;

public record GrpcFixedWidth(Boolean enabled, String name, List<Field> fields) {
    public record Field(String key, String label, String type, Integer length, Integer decimal, String value) {
        public Field withValue(String value) {
            return new Field(key, label, type, length, decimal, value);
        }
    }
}
