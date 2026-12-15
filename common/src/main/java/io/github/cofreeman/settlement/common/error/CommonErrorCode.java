package io.github.cofreeman.settlement.common.error;

/**
 * 특정 모듈에 속하지 않는 공통 에러 코드 (ADR-0003).
 */
public enum CommonErrorCode implements ErrorCode {

    INVALID_REQUEST(400, "요청 값이 올바르지 않습니다."),
    UNAUTHORIZED(401, "인증이 필요합니다."),
    FORBIDDEN(403, "권한이 없습니다."),
    NOT_FOUND(404, "요청한 주소를 찾을 수 없습니다."),
    INTERNAL_ERROR(500, "서버 오류가 발생했습니다.");

    private final int httpStatus;
    private final String defaultMessage;

    CommonErrorCode(int httpStatus, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.defaultMessage = defaultMessage;
    }

    @Override
    public String code() {
        return "COMMON_" + name();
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
