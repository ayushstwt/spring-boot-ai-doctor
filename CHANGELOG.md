# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.0] - 2026-12-12

### Added

- `FailureReport` model, `FailureReportFactory` and `FailureReportFormatter` to describe a failure
  and render it as readable text.
- `AiDoctorFailureAnalyzer`, which logs a report for every startup failure. It only observes,
  runs with the highest precedence and can be turned off with `ai-doctor.enabled=false`.
- Registration of the analyzer through `META-INF/spring.factories`.
- `basic-sample` application with a `broken` profile that demonstrates a startup failure.

[Unreleased]: https://github.com/ayushstwt/spring-boot-ai-doctor/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/ayushstwt/spring-boot-ai-doctor/releases/tag/v0.1.0
