package com.example.requestservice.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Inbound payload accepted by request-service.
 * All four string fields are required (non-blank).
 */
public record RequestDto(

        @NotBlank(message = "field1 must not be blank")
        String field1,

        @NotBlank(message = "field2 must not be blank")
        String field2,

        @NotBlank(message = "field3 must not be blank")
        String field3,

        @NotBlank(message = "field4 must not be blank")
        String field4
) {}
