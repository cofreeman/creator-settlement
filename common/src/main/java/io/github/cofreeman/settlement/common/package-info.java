/**
 * 여러 도메인 모듈이 함께 쓰는 공통 코드. Spring 의존 없이 순수 자바로 둔다.
 *
 * <ul>
 *   <li>{@code error}: 에러 코드 인터페이스와 업무 예외 (ADR-0003)</li>
 *   <li>{@code money}: 원 단위 금액 타입</li>
 *   <li>{@code paging}: 오프셋 페이징 요청·응답 (ADR-0003)</li>
 * </ul>
 */
package io.github.cofreeman.settlement.common;
