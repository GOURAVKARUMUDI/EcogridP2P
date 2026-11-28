package com.ecogrid.prosumer.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable pagination envelope replacing raw Spring Data {@code PageImpl} serialization.
 * Keeps top-level {@code number}, {@code size}, {@code totalElements}, and {@code totalPages}
 * for full compatibility with existing frontend clients.
 */
public record PageResponse<T>(
        List<T> content,
        int number,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last
) {
    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast()
        );
    }
}
