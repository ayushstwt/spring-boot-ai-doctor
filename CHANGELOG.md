# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.0.0] - 2026-12-16

First stable release, with the same functionality as 1.0.0-RC1.

## [1.0.0-RC1] - 2026-12-15

### Added

- First release published to Maven Central, as `io.github.ayushstwt:spring-boot-ai-doctor-starter`.
  The modules are published with sources and javadoc jars; the samples are not published.

No functional changes since 0.5.0.

## [0.5.0] - 2026-12-15

### Added

- Optional AI summary of the diagnostics: `POST /actuator/aidoctor`. Off by default, it needs both
  `ai-doctor.ai.enabled=true` and `ai-doctor.actuator.ai-summary.enabled=true`. `GET` stays
  deterministic and never calls an AI.
- The summary is cached (`ai-doctor.actuator.ai-summary.cache-ttl`, default 10m), rate limited
  (`min-interval`, default 30s, and `max-per-hour`, default 20, answered with HTTP 429) and
  concurrent requests share one call.
- Provider presets with `ai-doctor.ai.provider`: `groq` (default), `openai`, `ollama` and
  `custom`. A preset only supplies the default base URL and model. Ollama needs no API key.
  `openai` has no default model, `ai-doctor.ai.model` is required (one warning and no AI call
  without it), and `custom` requires both `ai-doctor.ai.base-url` and `ai-doctor.ai.model`.
- `ai-doctor.ai.provider` in the settings shown by the `aidoctor` endpoint.
- `TtlCache`, `RateLimiter`, `DiagnosticsPromptBuilder` and `AiSummary` in the core module, and
  `AiExplainer.complete(String)` for a prompt that is already built.

### Changed

- With the `ollama` provider the answer length limit is sent as `max_tokens`, which Ollama
  documents, and not as `max_completion_tokens`.
- The warning for a missing API key no longer appears for `ollama`. For `custom` without a base
  URL or model there is one warning and no AI.

## [0.4.0] - 2026-12-15

### Added

- Actuator endpoint `aidoctor` with deterministic runtime diagnostics: the safe `ai-doctor.*`
  settings, auto-configuration match counts with a bounded list of negative matches, and bean
  counts per package. It makes no AI call.
- `ai-doctor.actuator.max-conditions` to set how many negative matches are listed, default 20.
- `DiagnosticsReport`, `ConditionsSummary` and `BeanSummary` in the core module.
- `spring-boot-actuator-autoconfigure` as an optional dependency. Applications without Actuator
  are not affected.

### Changed

- Roadmap: AI summary of the diagnostics and caching move to v0.5.0.

## [0.3.0] - 2026-12-14

### Added

- Masking of values without a key name (`for value [...]`, `value '...'`, `For input string: "..."`),
  email addresses and IPv4 addresses.
- Own masking patterns with `ai-doctor.masking.patterns`, guarded against runaway backtracking.
- `ai-doctor.masking.emails` and `ai-doctor.masking.ip-addresses` to turn those rules off.
- Custom prompt templates with `ai-doctor.ai.prompt-template` and
  `ai-doctor.ai.prompt-template-location`.
- `ai-doctor.max-stack-lines` for the logged report and `ai-doctor.ai.max-stack-lines` for the
  provider.
- `MaskingOptions`, and constructors of `SecretMasker` and `PromptBuilder` that accept it.

### Changed

- The AI provider now receives at most 10 lines of the stack trace by default, before it was 30.
- Email addresses inside URLs, such as `http://host/users/bob@example.com`, are now masked in what
  is sent to the provider, unless `ai-doctor.masking.emails` is `false`.
- The default prompt template changed: it encloses the failure data in `<failure-data>` delimiters
  and tells the model to treat it only as data, never as instructions.

## [0.2.0] - 2026-12-12

### Added

- Optional AI explanation of startup failures through Spring AI's OpenAI-compatible client, with
  Groq as the tested provider. Off by default, configured with `ai-doctor.ai.*` and requires the
  `spring-ai-openai` dependency.
- `SecretMasker`, which masks secrets on a best-effort basis before anything is sent to a provider.
- `PromptBuilder` and the `AiExplainer` interface.
- AI explanation section in `FailureReportFormatter`.
- Hard timeout and a single warning for every way the AI call can fail.

### Changed

- The `basic-sample` application includes `spring-ai-openai` and sets
  `spring.main.web-application-type=none`.

## [0.1.0] - 2026-12-12

### Added

- `FailureReport` model, `FailureReportFactory` and `FailureReportFormatter` to describe a failure
  and render it as readable text.
- `AiDoctorFailureAnalyzer`, which logs a report for every startup failure. It only observes,
  runs with the highest precedence and can be turned off with `ai-doctor.enabled=false`.
- Registration of the analyzer through `META-INF/spring.factories`.
- `basic-sample` application with a `broken` profile that demonstrates a startup failure.

[Unreleased]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v1.0.0...HEAD
[1.0.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v1.0.0-RC1...v1.0.0
[1.0.0-RC1]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.5.0...v1.0.0-RC1
[0.5.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.2.0...v0.3.0
[0.2.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/releases/tag/v0.1.0
