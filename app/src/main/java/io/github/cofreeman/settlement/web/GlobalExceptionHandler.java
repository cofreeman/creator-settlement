package io.github.cofreeman.settlement.web;

import io.github.cofreeman.settlement.common.error.BusinessException;
import io.github.cofreeman.settlement.common.error.CommonErrorCode;
import io.github.cofreeman.settlement.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 모든 에러를 RFC 9457 Problem Details + {@code code} 확장 필드로 응답한다 (ADR-0003).
 *
 * <ul>
 *   <li>{@link BusinessException}: 예외에 담긴 {@link ErrorCode}의 상태와 코드로 응답한다.</li>
 *   <li>Spring MVC 기본 예외(잘못된 JSON, 없는 주소, 지원하지 않는 메서드 등): 부모 클래스가 만든 응답에
 *       상태별 공통 코드를 붙인다. 검증 실패는 {@code errors}에 필드별 이유를 더한다.</li>
 *   <li>예상하지 못한 예외: 500. 예외 메시지(SQL, 내부 정보)는 응답에 넣지 않고 로그에만 남긴다.</li>
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String CODE = "code";
    static final String ERRORS = "errors";

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ProblemDetail> handleBusinessException(BusinessException e, HttpServletRequest request) {
        ErrorCode errorCode = e.errorCode();
        if (errorCode.httpStatus() >= 500) {
            log.error("업무 예외 {}", errorCode.code(), e);
        } else {
            log.debug("업무 예외 {}: {}", errorCode.code(), e.getMessage());
        }
        return problem(errorCode, e.getMessage(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpectedException(Exception e, HttpServletRequest request) {
        log.error("처리하지 못한 예외", e);
        return problem(CommonErrorCode.INTERNAL_ERROR, CommonErrorCode.INTERNAL_ERROR.defaultMessage(), request);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ex.getBody();
        body.setDetail(CommonErrorCode.INVALID_REQUEST.defaultMessage());
        body.setProperty(ERRORS, fieldErrors(ex.getBindingResult().getFieldErrors()));
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    /** Spring MVC 기본 예외가 모두 거쳐 가는 곳. 부모가 만든 Problem Details에 공통 코드와 요청 경로를 더한다. */
    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(
            Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problemDetail) {
            Map<String, Object> properties = problemDetail.getProperties();
            if (properties == null || !properties.containsKey(CODE)) {
                problemDetail.setProperty(CODE, commonCodeOf(statusCode).code());
            }
            if (problemDetail.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
                problemDetail.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
            }
        }
        return response;
    }

    private static ResponseEntity<ProblemDetail> problem(ErrorCode errorCode, String detail, HttpServletRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(errorCode.httpStatus()), detail);
        body.setInstance(URI.create(request.getRequestURI()));
        body.setProperty(CODE, errorCode.code());
        return ResponseEntity.status(errorCode.httpStatus()).body(body);
    }

    /** Spring 기본 예외의 상태를 공통 코드로 바꾼다. 404 외의 4xx는 모두 요청 문제로 본다. */
    private static CommonErrorCode commonCodeOf(HttpStatusCode status) {
        if (status.value() == 404) {
            return CommonErrorCode.NOT_FOUND;
        }
        if (status.is4xxClientError()) {
            return CommonErrorCode.INVALID_REQUEST;
        }
        return CommonErrorCode.INTERNAL_ERROR;
    }

    private static List<Map<String, String>> fieldErrors(List<FieldError> errors) {
        return errors.stream()
                .map(error -> Map.of(
                        "field", error.getField(),
                        "reason", error.getDefaultMessage() == null ? "올바르지 않은 값입니다." : error.getDefaultMessage()))
                .toList();
    }
}
