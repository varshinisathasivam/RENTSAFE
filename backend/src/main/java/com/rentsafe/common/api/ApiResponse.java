package com.rentsafe.common.api;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard response envelope aligned with the web frontend contract
 * ({@code web/src/types/index.ts} — {@code ApiResponse<T>}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        T data,
        String message
) {
    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, data, null);
    }

    public static <T> ApiResponse<T> ok(T data, String message) {
        return new ApiResponse<>(true, data, message);
    }

    public static <T> ApiResponse<T> fail(String message) {
        return new ApiResponse<>(false, null, message);
    }

    public static <T> ApiResponse<T> fail(String message, T data) {
        return new ApiResponse<>(false, data, message);
    }
}
