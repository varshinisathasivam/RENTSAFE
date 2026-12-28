package com.rentsafe.common.api;

import java.util.List;

/**
 * Standard pagination envelope wrapped inside {@link ApiResponse}.
 */
public record PagedResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        String sortBy,
        String sortDir
) {
}
