package io.github.cofreeman.settlement.common.paging;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * 오프셋 페이징 응답 (ADR-0003).
 *
 * <p>Spring Data의 {@code Page}를 그대로 직렬화하지 않고 이 타입으로 바꿔 내보낸다.
 * 라이브러리 내부 구조가 바뀌어도 API 모양은 그대로 유지된다.
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext) {

    public PageResponse {
        content = List.copyOf(Objects.requireNonNull(content, "content"));
    }

    public static <T> PageResponse<T> of(List<T> content, PageQuery query, long totalElements) {
        int totalPages = (int) ((totalElements + query.size() - 1) / query.size());
        boolean hasNext = query.page() + 1 < totalPages;
        return new PageResponse<>(content, query.page(), query.size(), totalElements, totalPages, hasNext);
    }

    /** 내용만 다른 타입으로 바꾼다. 예: 엔티티 목록 → 응답 DTO 목록 */
    public <R> PageResponse<R> map(Function<? super T, ? extends R> mapper) {
        List<R> mapped = content.stream().<R>map(mapper).toList();
        return new PageResponse<>(mapped, page, size, totalElements, totalPages, hasNext);
    }
}
