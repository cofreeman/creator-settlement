package io.github.cofreeman.settlement.auth.internal;

import io.github.cofreeman.settlement.common.error.BusinessException;
import io.github.cofreeman.settlement.common.error.CommonErrorCode;
import java.time.Clock;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtIssuer jwtIssuer;
    private final Clock clock;
    /** 없는 이메일로 로그인할 때도 해시 비교를 한 번 해서 응답 시간 차이로 가입 여부가 드러나지 않게 한다. */
    private final String dummyPasswordHash;

    AuthService(MemberRepository memberRepository, PasswordEncoder passwordEncoder, JwtIssuer jwtIssuer, Clock clock) {
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtIssuer = jwtIssuer;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /**
     * 독자로 가입한다.
     *
     * <p>중복 이메일은 먼저 조회해서 막는다. 두 요청이 동시에 조회를 통과하면 DB 유니크 제약(uk_member_email)이
     * 막고, 그 위반을 같은 에러 코드로 바꾼다.
     */
    @Transactional
    Member signUp(String email, String rawPassword, String name) {
        Member member = Member.signUpAsReader(email, passwordEncoder.encode(rawPassword), name, clock.instant());
        if (memberRepository.existsByEmail(member.getEmail())) {
            throw new BusinessException(AuthErrorCode.EMAIL_DUPLICATED);
        }
        try {
            return memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(AuthErrorCode.EMAIL_DUPLICATED);
        }
    }

    /** 이메일이 없을 때와 비밀번호가 틀릴 때 같은 에러로 응답한다. */
    @Transactional(readOnly = true)
    JwtIssuer.IssuedToken login(String email, String rawPassword) {
        Optional<Member> member = memberRepository.findByEmail(Member.normalizeEmail(email));
        String hash = member.map(Member::getPasswordHash).orElse(dummyPasswordHash);
        boolean matches = passwordEncoder.matches(rawPassword, hash);
        if (member.isEmpty() || !matches) {
            throw new BusinessException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        return jwtIssuer.issue(member.get());
    }

    /** 토큰의 회원이 없으면(탈퇴 등) 인증 실패로 본다. */
    @Transactional(readOnly = true)
    Member getMember(long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.UNAUTHORIZED));
    }
}
