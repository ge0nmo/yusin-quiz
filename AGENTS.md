# AGENTS.md

## Project snapshot

- Java 21 / Spring Boot 3.3 API-only quiz backend.
- Root package: `com.cpa.yusin.quiz`.
- Mobile is public/stateless; only admin authentication remains.

## Hard invariants

- No server-rendered MVC or Thymeleaf runtime.
- Every JPA entity extends `BaseEntity`.
- Use Spring `@Transactional`.
- Use `ClockHolder` and `UuidHolder` for application time/UUID values.
- Public content APIs live under `/api/v2/qualification-exams/{code}/**`. The only remaining v1 paths are the installed-app force-update gate `/api/v1/qualification-exams/{code}/app-version-policy` and the health checks `/api/v1/hc`, `/api/v1/env`; keep them on v1 and do not add new v1 endpoints. Temporary exception (2026-12-13): `PublicContentV1CompatController` serves the four removed v1 content endpoints from v2 data for store builds that still run the old embedded JS on first launch; delete it with its service/DTO once the new store builds have rolled out.
- Admin APIs live under `/api/admin/**`.
- JSON blocks are the single problem/explanation content model; do not add HTML compatibility fields.
- Qualification exam codes are limited to `QualificationExamCode`; display names come from that enum.
- External contract changes update tests and docs together.

## Task router

- Ebook work: `docs/ebook/IMPLEMENTATION.md` (English agent handoff), `docs/ebook/USER_GUIDE.ko.md` (Korean setup/use), and `docs/frontend-api/admin-ebook.md`.

- `.agents/architecture.md`
- `.agents/api-contracts.md`
- `.agents/security-auth.md`
- `.agents/exam-content.md`
- `.agents/testing-and-docs.md`

## Verification

- `./gradlew test`
- `./gradlew test asciidoctor openapi3`
