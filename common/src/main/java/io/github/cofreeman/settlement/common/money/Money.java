package io.github.cofreeman.settlement.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 원 단위 금액 (docs/requirements.md 3-5).
 *
 * <ul>
 *   <li>소수는 받지 않는다. 원 미만이 생기는 계산은 {@link #multiplyAndTruncate}처럼 버림 규칙을 이름에 드러낸다.</li>
 *   <li>scale을 0으로 맞춰 저장한다. {@code BigDecimal}은 10과 10.0을 equals에서 다르게 보기 때문이다.</li>
 *   <li>음수를 허용한다. 원장(cash_ledger, sales_record)의 금액은 +(적립·판매) / −(차감·환불)이다.
 *       0 이상이어야 하는 값(잔액, 가격)은 쓰는 쪽에서 검사하고, DB CHECK 제약이 마지막에 막는다.</li>
 * </ul>
 */
public record Money(BigDecimal amount) implements Comparable<Money> {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.stripTrailingZeros().scale() > 0) {
            throw new IllegalArgumentException("금액은 원 단위 정수여야 합니다: " + amount.toPlainString());
        }
        amount = amount.setScale(0, RoundingMode.UNNECESSARY);
    }

    public static Money won(long amount) {
        return new Money(BigDecimal.valueOf(amount));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }

    public Money minus(Money other) {
        return new Money(amount.subtract(other.amount));
    }

    public Money negate() {
        return new Money(amount.negate());
    }

    /**
     * 비율을 곱하고 원 미만을 버린다(0 쪽으로). 예: 수수료 = 순매출 × 수수료율.
     *
     * <p>수수료는 월 단위로 한 번만 계산하고, 작가 몫은 순매출에서 수수료를 빼서 구한다(requirements 3-5).
     * 둘 다 곱해서 버리면 수수료 + 작가 몫이 순매출과 1원 어긋날 수 있다.
     */
    public Money multiplyAndTruncate(BigDecimal rate) {
        Objects.requireNonNull(rate, "rate");
        return new Money(amount.multiply(rate).setScale(0, RoundingMode.DOWN));
    }

    public boolean isNegative() {
        return amount.signum() < 0;
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        return compareTo(other) >= 0;
    }

    public boolean isLessThan(Money other) {
        return compareTo(other) < 0;
    }

    @Override
    public int compareTo(Money other) {
        return amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return amount.toPlainString() + "원";
    }
}
