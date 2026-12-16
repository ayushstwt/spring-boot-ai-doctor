# Security Policy

## Reporting a vulnerability

Please report vulnerabilities **privately**. Do not open a public issue or pull request.

Use GitHub private vulnerability reporting: open the
[Security tab](https://github.com/ayushstwt/spring-boot-ai-doctor/security) of the repository and
choose **Report a vulnerability**, or go directly to the
[new advisory form](https://github.com/ayushstwt/spring-boot-ai-doctor/security/advisories/new).

Include the affected version, what an attacker can do and the steps to reproduce it. Never include
real API keys or secrets, use made-up values.

## Supported versions

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |
| < 1.0   | No        |

## Masking is best effort

AI Doctor masks secrets and some personal data before it sends anything to an AI provider. This is
**best effort and not a guarantee**, and the report in your local log is not masked. See the
[privacy warning in the README](README.md#ai-explanations-experimental) for what is and is not
masked. Do not turn AI explanations on if failure details must not leave your machine or your
organisation.

If you find a kind of secret that is not masked, report it privately as described above, with a
made-up value.
