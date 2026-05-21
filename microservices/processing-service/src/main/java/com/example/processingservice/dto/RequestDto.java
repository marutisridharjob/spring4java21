package com.example.processingservice.dto;

import jakarta.validation.constraints.NotBlank;

public record RequestDto(
        @NotBlank String field1,
        @NotBlank String field2,
        @NotBlank String field3,
        @NotBlank String field4
) {}
