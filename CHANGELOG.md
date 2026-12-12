# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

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

[Unreleased]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.2.0...HEAD
[0.2.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/releases/tag/v0.1.0
