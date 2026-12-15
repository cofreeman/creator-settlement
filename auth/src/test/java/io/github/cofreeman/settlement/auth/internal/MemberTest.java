package io.github.cofreeman.settlement.auth.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MemberTest {

    private static final Instant NOW = Instant.parse("2026-12-17T00:00:00Z");

    @Test
    void 가입하면_독자_역할이고_이메일은_소문자로_정리된다() {
        Member member = Member.signUpAsReader("  Reader@Example.COM ", "{bcrypt}hash", "독자", NOW);

        assertThat(member.getRole()).isEqualTo(Role.READER);
        assertThat(member.getEmail()).isEqualTo("reader@example.com");
        assertThat(member.getCreatedAt()).isEqualTo(NOW);
    }
}
