# Contributing

Thanks for helping. For larger changes, please open an issue first.

## Build and test

You need Java 17 or later. From the repository root:

```bash
./mvnw clean verify
```

On Windows, use `.\mvnw clean verify`. No API key is needed: the test that calls the real Groq API
is skipped by default.

## Pull requests

- Keep each pull request to one small, logical change.
- Add unit tests for new classes and changed behaviour.
- Use a [Conventional Commits](https://www.conventionalcommits.org/) title, e.g. `fix: ...`.
- Add an entry to `CHANGELOG.md` under `[Unreleased]` if users will notice the change.
- Never commit API keys or secrets.

Report security vulnerabilities privately, see [SECURITY.md](SECURITY.md).
