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
 * <p>도메인 모듈에 아직 클래스가 없어서, ArchUnit 기본값대로면 internal 규칙이 "검사할 대상 없음"으로 실패한다.
 * 그래서 internal 규칙에만 allowEmptyShould(true)를 켜 두었다. 모듈마다 클래스가 생기면 지운다.
 * 순환 의존 규칙은 common·web·config에 클래스가 생겨서 이 옵션을 뺐다.
 */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "io.github.cofreeman.settlement";

    @ArchTest
    static final ArchRule auth_internal은_auth만_쓴다 = internalOnlyUsedByItsModule("auth");

    @ArchTest
    static final ArchRule content_internal은_content만_쓴다 = internalOnlyUsedByItsModule("content");

    @ArchTest
    static final ArchRule wallet_internal은_wallet만_쓴다 = internalOnlyUsedByItsModule("wallet");

    @ArchTest
    static final ArchRule settlement_internal은_settlement만_쓴다 = internalOnlyUsedByItsModule("settlement");

    @ArchTest
    static final ArchRule 모듈_사이에_순환_의존이_없다 = slices()
            .matching(ROOT + ".(*)..")
            .should().beFreeOfCycles();

    private static ArchRule internalOnlyUsedByItsModule(String module) {
        String modulePackage = ROOT + "." + module;
        return classes()
                .that().resideInAPackage(modulePackage + ".internal..")
                .should().onlyBeAccessed().byAnyPackage(modulePackage + "..")
                .allowEmptyShould(true);
    }
}
