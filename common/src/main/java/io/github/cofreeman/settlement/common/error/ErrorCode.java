package io.github.cofreeman.settlement.common.error;

/**
 * 에러 코드 (ADR-0003).
 *
 * <p>모듈마다 enum으로 구현한다. 코드 이름은 {@code {모듈}_{이유}} 대문자 스네이크이고,
 * 코드 하나가 HTTP 상태 하나를 정한다. 한 번 공개한 코드의 이름과 뜻은 바꾸지 않는다.
 *
 * <p>HTTP 상태를 Spring의 {@code HttpStatus}가 아니라 int로 두는 이유: common은 모든 모듈이 쓰는 곳이라
 * Spring 의존 없이 순수 자바로 유지한다.
 */
public interface ErrorCode {

    /** 클라이언트가 분기에 쓰는 코드. 예: {@code WALLET_INSUFFICIENT_BALANCE} */
    String code();

    /** HTTP 상태 코드. 예: 409 */
    int httpStatus();

    /** 응답 {@code detail}에 넣을 기본 설명 */
    String defaultMessage();
}
