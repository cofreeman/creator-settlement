package io.github.cofreeman.settlement;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * 모듈 경계 규칙 (docs/modules.md).
 *
 * <p>모듈 사이 의존 자체는 Gradle이 막는다. 의존이 허용된 모듈이라도 남의 internal을 쓰는 것은
 * Gradle이 못 막으므로 여기서 검사한다.
 *
 * <p>클래스가 아직 없는 모듈은 ArchUnit 기본값대로면 "검사할 대상 없음"으로 실패한다.
 * 그래서 그런 모듈의 internal 규칙에만 allowEmptyShould(true)를 켜 둔다(content, wallet, settlement).
 * 모듈에 클래스가 생기면 그 모듈의 규칙을 internalOnlyUsedByItsModule(모듈, false)로 바꾼다.
 */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "io.github.cofreeman.settlement";

    @ArchTest
    static final ArchRule auth_internal은_auth만_쓴다 = internalOnlyUsedByItsModule("auth", false);

    @ArchTest
    static final ArchRule content_internal은_content만_쓴다 = internalOnlyUsedByItsModule("content", true);

    @ArchTest
    static final ArchRule wallet_internal은_wallet만_쓴다 = internalOnlyUsedByItsModule("wallet", true);

    @ArchTest
    static final ArchRule settlement_internal은_settlement만_쓴다 = internalOnlyUsedByItsModule("settlement", true);

    @ArchTest
    static final ArchRule 모듈_사이에_순환_의존이_없다 = slices()
            .matching(ROOT + ".(*)..")
            .should().beFreeOfCycles();

    private static ArchRule internalOnlyUsedByItsModule(String module, boolean allowEmpty) {
        String modulePackage = ROOT + "." + module;
        return classes()
                .that().resideInAPackage(modulePackage + ".internal..")
                .should().onlyBeAccessed().byAnyPackage(modulePackage + "..")
                .allowEmptyShould(allowEmpty);
    }
}
