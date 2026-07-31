# AGENTS.md — llm-client-kit

This project uses [kmm-agent-skills](https://github.com/ronjunevaldoz/kmm-agent-skills).
Skills are installed in `.claude/skills/`.

## Project overview

Kotlin Multiplatform client library for OpenAI and Anthropic, over each provider's
official REST API. Targets JVM, Android, iOS (arm64 + simulator arm64), JS, and WasmJs.
Group ID: `io.github.ronjunevaldoz`   Published to: Maven Central (SNAPSHOT + release channels)

## Skill routing

| Topic | Skill |
|---|---|
| Publishing to Maven Central | `kotlin-multiplatform-library-publishing` |
| API surface management | `kotlin-multiplatform-library-publishing` (apiCheck / apiDump) |
| iOS / SPM distribution | `kotlin-multiplatform-xcframework-spm` |
| Platform-specific implementations | `kotlin-multiplatform-expect-actual` |
| Unit / integration tests | `kotlin-multiplatform-unit-testing` |
| Code quality (detekt, ktlint) | `kotlin-multiplatform-code-quality` |
| CI automation | `kotlin-multiplatform-ci-github-actions` |
| Network layer patterns | `kotlin-multiplatform-network-layer` |
| Architecture audit | `kotlin-multiplatform-audit` |
| Harvest consumer lessons | `kotlin-multiplatform-audit` (`--harvest` mode via `/kmm-harvest-lessons`) |

## Published artifacts

| Artifact | Module |
|---|---|
| io.github.ronjunevaldoz:llm-client-kit-core | :llm-client-kit-core |
| io.github.ronjunevaldoz:llm-client-kit-network | :llm-client-kit-network |
| io.github.ronjunevaldoz:llm-client-kit-openai | :llm-client-kit-openai |
| io.github.ronjunevaldoz:llm-client-kit-anthropic | :llm-client-kit-anthropic |
| io.github.ronjunevaldoz:llm-client-kit-bom | :llm-client-kit-bom |

## API surface rules

- `explicitApi()` is enforced on every published module — every public declaration needs
  an explicit visibility modifier and return type
- Never remove or rename public symbols without a major version bump
- Run `./gradlew apiDump` after any public API change; commit the `.api` file
- `./gradlew apiCheck` runs in CI (`lint` job) and blocks merge if the API diff isn't
  committed
- DTOs (`*Dto` classes) are `internal` and exempt from `explicitApi()` — they mirror
  each provider's wire format via `@SerialName`, never exposed to consumers

## Not yet done

- GPG signing + Sonatype/Central Portal account not configured — `publish.yml` will
  fail until `OSSRH_USERNAME`, `OSSRH_PASSWORD`, `SIGNING_KEY_ID`, `SIGNING_KEY`,
  `SIGNING_PASSWORD` secrets are set
- No NOTICE.md/CONTRIBUTING.md/CHANGELOG.md yet (deferred — no bundled third-party
  assets, no outside contributors yet)
- No iOS/SPM XCFramework distribution yet — Maven Central only for now

## Commands installed

See `.claude/commands/kmm-*.md` for available slash commands.
Key commands:
- `/kmm-run-audit` — architecture audit with per-finding remediation
- `/kmm-harvest-lessons` — collect patterns to upstream to skills
- `/kmm-verify` — full validation pipeline (build + test + apiCheck)
- `/kmm-check-updates` — check for skill updates
