package io.github.cofreeman.settlement.common.paging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class PageQueryTest {

    @Test
    void 값이_없으면_0페이지_20개다() {
        PageQuery query = PageQuery.of(null, null);

        assertThat(query.page()).isZero();
        assertThat(query.size()).isEqualTo(20);
    }

    @Test
    void size가_100을_넘으면_100으로_맞춘다() {
        assertThat(PageQuery.of(0, 500).size()).isEqualTo(100);
    }

    @Test
    void 음수_page나_0_이하_size는_거부한다() {
        assertThatThrownBy(() -> PageQuery.of(-1, 20)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PageQuery.of(0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void offset은_page_곱하기_size다() {
        assertThat(PageQuery.of(3, 20).offset()).isEqualTo(60);
    }

    @Test
    void 응답의_전체_페이지_수와_다음_페이지_여부를_계산한다() {
        PageResponse<String> middle = PageResponse.of(List.of("a"), PageQuery.of(5, 20), 135);
        PageResponse<String> last = PageResponse.of(List.of("a"), PageQuery.of(6, 20), 135);
        PageResponse<String> empty = PageResponse.of(List.of(), PageQuery.of(0, 20), 0);

        assertThat(middle.totalPages()).isEqualTo(7);
        assertThat(middle.hasNext()).isTrue();
        assertThat(last.hasNext()).isFalse();
        assertThat(empty.totalPages()).isZero();
        assertThat(empty.hasNext()).isFalse();
    }

    @Test
    void 내용만_다른_타입으로_바꾼다() {
        PageResponse<Integer> mapped = PageResponse.of(List.of("a", "bb"), PageQuery.of(0, 20), 2).map(String::length);

        assertThat(mapped.content()).containsExactly(1, 2);
        assertThat(mapped.totalElements()).isEqualTo(2);
    }
}
