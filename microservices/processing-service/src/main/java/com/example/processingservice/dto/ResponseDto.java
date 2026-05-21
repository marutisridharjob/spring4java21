package com.example.processingservice.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResponseDto(
        String status,
        String message,
        String processedBy,
        Object data
) {
    public static ResponseDto ok(String message, String service, Object data) {
        return new ResponseDto("SUCCESS", message, service, data);
    }

    public static ResponseDto error(String message) {
        return new ResponseDto("ERROR", message, null, null);
    }
}
