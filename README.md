# Spring Boot AI Doctor

A Spring Boot starter that helps you diagnose applications that fail to start.

## What it does in v0.1.0

When your application fails to start, AI Doctor captures the failure and logs a structured
report: the exception, its root cause, the cause chain and a trimmed stack trace of the root cause.

- **No AI calls yet.** Nothing is sent anywhere. AI explanations are planned for v0.2.0.
- **Startup failures only.** Errors that happen after the application has started are not captured.
- **It only observes.** Spring Boot's own failure analysis is still printed as usual.
- **Nothing is masked.** The report repeats exception messages as they are, so check it for
  sensitive values before you share it. Masking is planned for v0.3.0.

## Requirements

- Java 17 or later
- Spring Boot 3.x

## Installation

Version 0.1.0 is **not on Maven Central yet**. Install it into your local Maven repository first:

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
    <version>0.1.0</version>
</dependency>
```

## Configuration

| Property            | Default | Description                                    |
|---------------------|---------|------------------------------------------------|
| `ai-doctor.enabled` | `true`  | Set to `false` to turn off the startup report. |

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
java -jar spring-boot-ai-doctor-samples/basic-sample/target/basic-sample-0.1.0.jar --spring.profiles.active=broken
```

On Windows, use `.\mvnw clean package`. Without the profile, the sample starts normally.

## Roadmap

| Version | Planned                          |
|---------|----------------------------------|
| v0.2.0  | `ChatClient` integration         |
| v0.3.0  | Masking and prompt templates     |
| v0.4.0  | Actuator endpoint                |
| v0.5.0  | Providers and caching            |
| v1.0.0  | Documentation and Maven Central  |

## License

[Apache License 2.0](LICENSE)
