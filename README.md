# Spring Boot AI Doctor

A Spring Boot starter that helps you diagnose applications that fail to start.

**Status:** v0.2.0. AI explanations are experimental.

## What it does

When your application fails to start, AI Doctor captures the failure and logs a structured
report: the exception, its root cause, the cause chain and a trimmed stack trace of the root cause.
Optionally, an AI model adds an explanation and steps to fix the problem, through Spring AI's
OpenAI-compatible client. Secrets are masked on a best-effort basis before anything is sent.

- **AI is off by default.** Nothing is sent anywhere unless you turn it on.
- **Startup failures only.** Errors that happen after the application has started are not captured.
- **It only observes.** Spring Boot's own failure analysis is still printed as usual.
- **The logged report is not masked.** It repeats exception messages as they are, so check it for
  sensitive values before you share it. Masking applies only to what is sent to an AI provider.

## Requirements

- Java 17 or later
- Spring Boot 3.x (AI explanations are tested with Spring Boot 3.5 and Spring AI 1.1.8)

## Installation

AI Doctor is **not on Maven Central yet**. Install it into your local Maven repository first:

```bash
git clone https://github.com/ayushstwt/spring-boot-ai-doctor.git
cd spring-boot-ai-doctor
./mvnw install
```

On Windows, use `.\mvnw install`.

Then add the starter to your application:

```xml
<dependency>
    <groupId>io.github.ayushstwt</groupId>
    <artifactId>spring-boot-ai-doctor-starter</artifactId>
    <version>0.2.0</version>
</dependency>
```

## Configuration

| Property               | Default                       | Description                                                  |
|------------------------|-------------------------------|--------------------------------------------------------------|
| `ai-doctor.enabled`    | `true`                        | Set to `false` to turn off the report and the AI call.       |
| `ai-doctor.ai.enabled` | `false`                       | Set to `true` to add an AI explanation.                      |
| `ai-doctor.ai.api-key` | none                          | API key of the provider. Required when AI is on.             |
| `ai-doctor.ai.base-url`| `https://api.groq.com/openai` | Base URL, without `/v1/chat/completions`.                    |
| `ai-doctor.ai.model`   | `openai/gpt-oss-120b`         | Model to ask.                                                |
| `ai-doctor.ai.timeout` | `15s`                         | Longest time to wait for the answer.                         |

## AI explanations (experimental)

> **PRIVACY WARNING**
> When AI explanations are on, details of the failure are **sent to the configured provider**:
> exception class names, messages, the cause chain and the stack trace of the root cause. These
> can contain host names, file paths, user names, SQL and data values.
> Values that look like passwords, tokens, API keys and URL credentials are masked first, but
> **masking is best effort and not a guarantee**. Do not turn this on if such details must not
> leave your machine or your organisation.

Add Spring AI's OpenAI module, which AI Doctor does not bring along:

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-openai</artifactId>
    <version>1.1.8</version>
</dependency>
```

If your application already uses Spring AI's OpenAI starter, you have it. Otherwise add this
module and not the starter: the starter also creates model beans, which need their own
`spring.ai.openai.*` settings.

> **Applications without a web server:** `spring-ai-openai` brings Spring WebFlux, so Spring Boot
> then tries to start a reactive web server and the application **fails to start, even with AI
> off**. Set `spring.main.web-application-type=none`. Spring MVC and WebFlux applications are
> not affected.

Then configure it. Keep the key in an environment variable, never in a file you commit:

```properties
ai-doctor.ai.enabled=true
ai-doctor.ai.api-key=${GROQ_API_KEY}
```

[Groq](https://console.groq.com/docs/openai) is the tested provider. Other providers with an
OpenAI-compatible chat completions API should work: set `base-url`, `api-key` and `model`.
AI Doctor adds `/v1/chat/completions` to the base URL, so leave that part out.

The report is logged after the answer arrives, so a failing startup can take up to `timeout`
longer. If the call fails or takes too long, you get one warning and the report without an
explanation. AI answers can be wrong, check them before you apply them.

## Sample output

From the sample application, with the stack trace shortened:

```text
============================================================
AI Doctor: startup failure report
============================================================
Exception  : org.springframework.beans.factory.UnsatisfiedDependencyException
Root cause : org.springframework.beans.factory.NoSuchBeanDefinitionException
Message    : No qualifying bean of type 'io.github.ayushstwt.aidoctor.samples.basic.BrokenStartupConfiguration$GreetingRepository' available: expected at least 1 bean which qualifies as autowire candidate. Dependency annotations: {}
Cause chain:
  1. org.springframework.beans.factory.UnsatisfiedDependencyException: Error creating bean with name 'greetingService' defined in class path resource [io/github/ayushstwt/aidoctor/samples/basic/BrokenStartupConfiguration.class]: Unsatisfied dependency expressed through method 'greetingService' parameter 0: No qualifying bean of type 'io.github.ayushstwt.aidoctor.samples.basic.BrokenStartupConfiguration$GreetingRepository' available: expected at least 1 bean which qualifies as autowire candidate. Dependency annotations: {}
  2. org.springframework.beans.factory.NoSuchBeanDefinitionException: No qualifying bean of type 'io.github.ayushstwt.aidoctor.samples.basic.BrokenStartupConfiguration$GreetingRepository' available: expected at least 1 bean which qualifies as autowire candidate. Dependency annotations: {}
Root cause stack trace:
  org.springframework.beans.factory.NoSuchBeanDefinitionException: No qualifying bean of type 'io.github.ayushstwt.aidoctor.samples.basic.BrokenStartupConfiguration$GreetingRepository' available: expected at least 1 bean which qualifies as autowire candidate. Dependency annotations: {}
  	at org.springframework.beans.factory.support.DefaultListableBeanFactory.raiseNoMatchingBeanFound(DefaultListableBeanFactory.java:2322)
  	at org.springframework.beans.factory.support.DefaultListableBeanFactory.doResolveDependency(DefaultListableBeanFactory.java:1740)
  	at org.springframework.beans.factory.support.DefaultListableBeanFactory.resolveDependency(DefaultListableBeanFactory.java:1660)
  	...
============================================================
```

## Running the sample

The `basic-sample` application has a `broken` profile that makes startup fail on purpose.
From the repository root:

```bash
./mvnw clean package
java -jar spring-boot-ai-doctor-samples/basic-sample/target/basic-sample-0.2.0.jar --spring.profiles.active=broken
```

On Windows, use `.\mvnw clean package`. Without the profile, the sample starts normally.

To get an AI explanation from Groq, set the `GROQ_API_KEY` environment variable and add these
options. The single quotes make Spring, not the shell, read the variable, so the key does not
appear on the command line:

```bash
--ai-doctor.ai.enabled=true '--ai-doctor.ai.api-key=${GROQ_API_KEY}'
```

`GroqIntegrationTest` calls the real Groq API with a made-up failure. It is skipped unless the
environment variable `AI_DOCTOR_LIVE_TESTS` is `true` and `GROQ_API_KEY` is set.

## Roadmap

| Version | Scope                            | Status   |
|---------|----------------------------------|----------|
| v0.2.0  | AI explanations with Spring AI   | Released |
| v0.3.0  | Better masking, custom prompts   | Planned  |
| v0.4.0  | Actuator endpoint                | Planned  |
| v0.5.0  | Providers and caching            | Planned  |
| v1.0.0  | Documentation and Maven Central  | Planned  |

## License

[Apache License 2.0](LICENSE)
