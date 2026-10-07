# Upgrade Plan: demo (20260930020622)

- **Generated**: 2026-09-30 02:06:22
- **HEAD Branch**: main
- **HEAD Commit ID**: N/A (not exposed by the version-control status tool)

## Available Tools

**JDKs**
- JDK 21: not available (baseline will be skipped)
- JDK 25.0.4: `C:\Program Files\Java\jdk-25.0.4\bin` (target runtime)

**Build Tools**
- Maven Wrapper: 3.9.16 (`.mvn/wrapper/maven-wrapper.properties`)

## Guidelines

> Note: You can add any specific guidelines or constraints for the upgrade process here if needed, bullet points are preferred.

- Limit changes to the Java runtime target unless compatibility validation demonstrates another required change.

## Options

- Working branch: appmod/java-upgrade-20260930020622
- Run tests before and after the upgrade: true

## Upgrade Goals

- Java runtime: 25 (latest LTS)

## Technology Stack

| Technology/Dependency | Current | Min Compatible Version | Why Incompatible |
| --------------------- | ------- | ---------------------- | ---------------- |
| Java | 21 | 25 | User requested runtime upgrade |
| Spring Boot | 4.1.1 | 4.1.1 | No upgrade needed for the Java target |
| Maven Wrapper | 3.9.16 | 3.9.0 | Already meets recommended Maven version |
| maven-compiler-plugin | Spring Boot parent-managed | 3.11.0 recommended | Parent-managed; no separate upgrade indicated |

## Derived Upgrades

- No dependency or build-tool upgrades are currently required. The project uses Spring Boot 4.1.1 and Maven Wrapper 3.9.16; the target is set through `java.version`.

## Impact Analysis

### Dependency Changes

| File | Dependency | Current | Action | Target | Reason |
| ---- | ---------- | ------- | ------ | ------ | ------ |
| `pom.xml` | `spring-boot-starter-data-jpa` | Commented out | add/enable | Spring Boot-managed 4.1.1 | Existing production source imports JPA APIs; required for compilation. |
| `pom.xml` | `com.h2database:h2` | Absent | add | Spring Boot-managed version, test scope | Provides an embedded database for the Spring context test without requiring external MySQL. |

### Source Code Changes

No Java source changes were found necessary for the Java 25 target. The scanned source tree contains no matches for JDK-internal packages, reflective access via `setAccessible`, removed JAXB/activation APIs, or other searched JDK-removal patterns.

### Configuration Changes

| File | Property/Setting | Current | Required Change | Reason |
| ---- | ---------------- | ------- | --------------- | ------ |
| `pom.xml` | `java.version` | `21` | Set to `25` | User-requested Java runtime target |
| `src/test/resources/application.properties` | `spring.datasource.url` | Absent | Set to `jdbc:h2:mem:demo-test;DB_CLOSE_DELAY=-1` | Keep test database configuration isolated from production settings. |

### CI/CD Changes

No CI/CD files containing hardcoded Java versions were found under `.github/workflows`.

### Risks & Warnings

- **Baseline unavailable**: JDK 21 is not installed, so pre-upgrade compilation and test results cannot be captured. **Mitigation**: Run the full compilation and test suite using installed JDK 25 after the change.
- **Test database configuration missing**: The context-load test failed because JPA auto-configuration had no JDBC URL. **Mitigation**: Use H2 and a test-only JDBC URL; preserve the application's production datasource settings.
- **Runtime coverage**: Existing tests may not exercise all runtime paths. No Java 25-specific incompatibility patterns were found in the source scan. **Mitigation**: Run the complete test suite on JDK 25 and report any uncovered runtime uncertainty.

## Upgrade Steps

- Step 1: Setup Environment
  - **Rationale**: Confirm the target JDK and project build wrapper are available before changing the runtime target.
  - **Changes to Make**: No project-file changes; use installed JDK 25.0.4 and the Maven Wrapper at 3.9.16.
  - **Verification**: List installed JDKs; confirm wrapper version from `.mvn/wrapper/maven-wrapper.properties`. Expected: JDK 25 and Maven 3.9.16 are available.
- Step 2: Setup Baseline
  - **Rationale**: Capture pre-upgrade compilation and test results when the current JDK is available.
  - **Changes to Make**: None. Skip because JDK 21 is not installed.
  - **Verification**: Skipped; record baseline as unavailable.
- Step 3: Set Java Runtime Target to 25
  - **Rationale**: Apply the requested LTS runtime target with the smallest compatible build change.
  - **Changes to Make**: Apply the Java target and required existing-JPA dependency corrections in Impact Analysis > Dependency Changes and Configuration Changes.
  - **Verification**: With JDK 25, run `mvnw.cmd clean test-compile -q`. Expected: production and test sources compile.
- Step 4: Validate and Fix Dependency CVEs
  - **Rationale**: Check resolved direct dependencies for known vulnerabilities after the dependency graph is available; patch any findings without unnecessary version changes.
  - **Changes to Make**: Upgrade only dependencies reported with available fixes; if no CVEs are reported, record this step as skipped with the scan result.
  - **Verification**: Scan direct dependencies, compile after any fixes, then rescan. Expected: all fixable findings are resolved.
- Step 5: Final Validation
  - **Rationale**: Confirm the requested runtime target and establish the final compilation and test result under JDK 25.
  - **Changes to Make**: Apply the test-only H2 datasource configuration from Impact Analysis if needed; resolve any remaining compatibility or test failures.
  - **Verification**: With JDK 25, run `mvnw.cmd clean test-compile -q` and `mvnw.cmd clean test -q`. Expected: compilation succeeds and all tests pass.
