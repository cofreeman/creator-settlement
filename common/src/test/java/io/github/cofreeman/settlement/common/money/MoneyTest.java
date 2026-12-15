package io.github.cofreeman.settlement.common.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void 원_미만_금액은_만들_수_없다() {
        assertThatThrownBy(() -> new Money(new BigDecimal("100.5")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 소수점_아래가_0이면_같은_금액으로_본다() {
        assertThat(new Money(new BigDecimal("1000.00"))).isEqualTo(Money.won(1000));
        assertThat(new Money(new BigDecimal("1E+3"))).isEqualTo(Money.won(1000));
    }

    @Test
    void 더하고_뺀다() {
        assertThat(Money.won(1000).plus(Money.won(500))).isEqualTo(Money.won(1500));
        assertThat(Money.won(1000).minus(Money.won(1500))).isEqualTo(Money.won(-500));
        assertThat(Money.won(300).negate()).isEqualTo(Money.won(-300));
    }

    @Test
    void 비율을_곱하면_원_미만은_버린다() {
        // 12,345 × 0.3 = 3,703.5 → 3,703
        assertThat(Money.won(12_345).multiplyAndTruncate(new BigDecimal("0.3000"))).isEqualTo(Money.won(3_703));
    }

    @Test
    void 수수료와_작가_몫을_더하면_순매출과_같다() {
        Money netSales = Money.won(12_345);
        Money commission = netSales.multiplyAndTruncate(new BigDecimal("0.3000"));
        Money authorShare = netSales.minus(commission);

        assertThat(authorShare).isEqualTo(Money.won(8_642));
        assertThat(commission.plus(authorShare)).isEqualTo(netSales);
    }

    @Test
    void 크기를_비교한다() {
        assertThat(Money.won(1000).isGreaterThanOrEqualTo(Money.won(1000))).isTrue();
        assertThat(Money.won(999).isLessThan(Money.won(1000))).isTrue();
        assertThat(Money.won(-1).isNegative()).isTrue();
        assertThat(Money.ZERO.isNegative()).isFalse();
    }
}
