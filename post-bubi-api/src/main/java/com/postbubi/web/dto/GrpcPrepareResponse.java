package com.postbubi.web.dto;

import com.postbubi.grpc.GrpcFixedWidth;

public record GrpcPrepareResponse(String body, GrpcFixedWidth fixedWidth) {}
