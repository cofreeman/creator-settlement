package io.github.cofreeman.settlement.common.error;

import java.util.Objects;

/**
 * 업무 규칙 위반을 알리는 예외. 전역 예외 처리기가 {@link ErrorCode}를 보고 Problem Details 응답으로 바꾼다.
 *
 * <p>메시지는 응답 {@code detail}로 그대로 나간다. 내부 정보(SQL, 다른 회원의 정보)를 넣지 않는다.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, Objects.requireNonNull(errorCode, "errorCode").defaultMessage());
    }

    public BusinessException(ErrorCode errorCode, String detail) {
        super(detail);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
