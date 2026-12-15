package io.github.cofreeman.settlement.auth.internal;

/**
 * 회원 역할. 가입하면 항상 READER이고, 작가와 관리자는 관리자가 등록한다 (docs/requirements.md 2).
 */
public enum Role {
    READER,
    AUTHOR,
    ADMIN
}
