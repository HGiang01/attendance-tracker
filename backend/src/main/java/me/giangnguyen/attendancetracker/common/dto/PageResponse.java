package me.giangnguyen.attendancetracker.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(List<T> items, long total, int pageSize) {
    public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> toItem) {
        return new PageResponse<>(page.getContent().stream().map(toItem).toList(),
                page.getTotalElements(), page.getSize());
    }
}
