package io.github.cofreeman.settlement.auth.internal;

import io.github.cofreeman.settlement.common.error.ErrorCode;

/**
 * auth 모듈 에러 코드 (ADR-0003).
 */
enum AuthErrorCode implements ErrorCode {

    EMAIL_DUPLICATED(409, "이미 가입된 이메일입니다."),
    /** 이메일이 없는지 비밀번호가 틀렸는지 알려 주지 않는다. 가입된 이메일을 알아내는 데 쓰일 수 있어서다. */
    INVALID_CREDENTIALS(401, "이메일 또는 비밀번호가 올바르지 않습니다.");

    private final int httpStatus;
    private final String defaultMessage;

    AuthErrorCode(int httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    @Override
    public String code() {
        return "AUTH_" + name();
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }

    @Override
    public String defaultMessage() {
        return defaultMessage;
    }
}
