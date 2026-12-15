package io.github.cofreeman.settlement.common.paging;

/**
 * 오프셋 페이징 요청 (ADR-0003). {@code ?page=0&size=20}
 *
 * <p>page는 0부터 시작한다. size는 기본 20, 최대 100이고 100을 넘으면 100으로 맞춘다.
 * 정렬은 API마다 서버가 정하므로 여기에 두지 않는다.
 */
public record PageQuery(int page, int size) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public PageQuery {
        if (page < 0) {
            throw new IllegalArgumentException("page는 0 이상이어야 합니다: " + page);
        }
        if (size < 1) {
            throw new IllegalArgumentException("size는 1 이상이어야 합니다: " + size);
        }
        size = Math.min(size, MAX_SIZE);
    }

    /** 요청에 page·size가 없으면 null로 받아 기본값을 쓴다. */
    public static PageQuery of(Integer page, Integer size) {
        return new PageQuery(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size);
    }

    /** SQL의 OFFSET 값 */
    public long offset() {
        return (long) page * size;
    }
}
