package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SecretMaskerTest {

    private final SecretMasker masker = new SecretMasker();

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            password=hunter2                              | password=****
            passwd: hunter2                               | passwd: ****
            PWD = hunter2                                 | PWD = ****
            spring.datasource.password=hunter2            | spring.datasource.password=****
            client_secret=abc123                          | client_secret=****
            AWS_SECRET_ACCESS_KEY=wJalrXUtnFEMI/K7MDENG   | AWS_SECRET_ACCESS_KEY=****
            access-token: abc.def-ghi                     | access-token: ****
            api-key=abc123                                | api-key=****
            apiKey: abc123                                | apiKey: ****
            API_KEY=abc123                                | API_KEY=****
            bearer=abc123                                 | bearer=****
            password=p@ss,w;rd)x                          | password=****
            password="two words"                          | password="****"
            password='two words'                          | password='****'
            {"password": "hunter2", "user": "bob"}        | {"password": "****", "user": "bob"}
            {"apiKey":"a\\"b","n":1}                      | {"apiKey":"****","n":1}
            {password=hunter2}                            | {password=****}
            url?user=bob&password=hunter2&ssl=true        | url?user=bob&password=****&ssl=true
            jdbc:sqlserver://h;password=hunter2;encrypt=true | jdbc:sqlserver://h;password=****;encrypt=true
            password=hunter2, user=bob                    | password=****, user=bob
            Authorization: Bearer eyJhbGciOi.eyJzdWIi.sig | Authorization: Bearer ****
            Authorization: Basic dXNlcjpwYXNz             | Authorization: Basic ****
            sent header Bearer abc123def456               | sent header Bearer ****
            """)
    void masksNamedValues(String input, String expected) {
        assertThat(masker.mask(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            jdbc:postgresql://bob:hunter2@db:5432/app   | jdbc:postgresql://****@db:5432/app
            amqp://bob:p@ss@rabbit/vhost                | amqp://****@rabbit/vhost
            redis://:hunter2@cache:6379                 | redis://****@cache:6379
            mongodb+srv://bob:hunter2@cluster.example   | mongodb+srv://****@cluster.example
            jdbc:oracle:thin:bob/hunter2@db:1521:xe     | jdbc:oracle:thin:****@db:1521:xe
            """)
    void masksCredentialsInUrls(String input, String expected) {
        assertThat(masker.mask(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "sk-proj-abcdefghij1234567890",
        "gsk_abcdefghij1234567890ABCDEFGHIJ",
        "ghp_abcdefghij1234567890ABCDEFGHIJ",
        "github_pat_11ABCDEFG0abcdefghij_1234567890",
        "AKIAIOSFODNN7EXAMPLE"
    })
    void masksKeysWithoutName(String key) {
        assertThat(masker.mask("provider rejected '" + key + "' today"))
                .isEqualTo("provider rejected '****' today");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "No qualifying bean of type 'demo.PasswordEncoder' available",
        "Could not resolve placeholder 'db.password' in value \"${db.password}\"",
        "Access denied for user 'root'@'localhost' (using password: YES)",
        "Unsupported bearer authentication scheme",
        "max_tokens=100 tokenizer=simple secretary=bob",
        "task-scheduler-configuration-failed-on-startup",
        "Connection to jdbc:postgresql://localhost:5432/app refused",
        "\tat example.TokenService.create(TokenService.java:42)",
        "org.example.InvalidPasswordException: password must not be empty",
        "Spring Boot 3.5.16 on Java 17.0.2 with Spring AI 1.1.8",
        "Started in 2.345 seconds, build 10.0.26300, id 1.2.3.4.5",
        "org.springframework.beans.factory.UnsatisfiedDependencyException",
        "example.Outer$Inner@1a2b3c4d and java.lang.Object@5e9f23b4",
        "Failed to convert value of type 'java.lang.String' to required type 'int' for property 'port'",
        "Failed to convert from type [java.lang.String] to type [java.lang.Integer]",
        "@org.springframework.beans.factory.annotation.Value(value=\"name\")",
        "Failed to convert value \"${server.port}\" for value [${PORT}]",
        "The value of the property must not be empty"
    })
    void leavesNormalTextUnchanged(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            Failed to convert for value [abc]; nested              | Failed to convert for value [****]; nested
            for value [[a, b]] here                                | for value [****] here
            Invalid value 'abc' for property 'x'                   | Invalid value '****' for property 'x'
            Invalid value "two words".                             | Invalid value "****".
            value 'it's here' rejected                             | value '****' rejected
            Value: "abc"                                           | Value: "****"
            value 'never closed, and more                          | value '****'
            For input string: "abc"                                | For input string: "****"
            For input string: "12a" under radix 16                 | For input string: "****" under radix 16
            'tenminutes' is not a valid duration                   | '****' is not a valid duration
            for value [jdbc:x://${host}/db]                        | for value [****]
            """)
    void masksValuesWithoutKeyName(String input, String expected) {
        assertThat(masker.mask(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            mail bob@example.com failed                  | mail ****@**** failed
            <first.last+tag@mail.example.co.uk>.         | <****@****>.
            http://host:8080/users/bob@example.com       | http://host:8080/users/****@****
            jdbc:postgresql://bob:pw@db.example.com/app  | jdbc:postgresql://****@db.example.com/app
            connect to 10.0.0.12:5432 refused            | connect to ****:5432 refused
            host/192.168.1.1.                            | host/****.
            bind 255.255.255.255, 0.0.0.0                | bind ****, ****
            """)
    void masksEmailsAndIpAddresses(String input, String expected) {
        assertThat(masker.mask(input)).isEqualTo(expected);
    }

    @Test
    void keepsEmailsAndIpAddressesWhenTurnedOff() {
        SecretMasker secretsOnly = new SecretMasker(new MaskingOptions(false, false, null));
        String text = "bob@example.com at 10.0.0.1";

        assertThat(secretsOnly.mask(text + " password=x")).isEqualTo(text + " password=****");
    }

    @Test
    void masksMatchesOfExtraPatterns() {
        SecretMasker custom = masker("CUST-\\d+", "(?i)acme", "x*");

        assertThat(custom.mask("Acme order CUST-42 failed")).isEqualTo("**** order **** failed");
    }

    @Test
    void skipsInvalidExtraPatternWithOneWarning() {
        List<String> warnings = new ArrayList<>();
        SecretMasker custom = new SecretMasker(
                new MaskingOptions(true, true, List.of("(unclosed", "CUST-\\d+")), warnings::add);

        assertThat(custom.mask("(unclosed CUST-1")).isEqualTo("(unclosed ****");
        assertThat(custom.mask("CUST-2")).isEqualTo("****");
        assertThat(warnings).singleElement().asString().contains("invalid masking pattern '(unclosed'");
    }

    @Test
    void masksWholeValueWhenPatternBacktracksForTooLong() {
        List<String> warnings = new ArrayList<>();
        SecretMasker custom = new SecretMasker(
                new MaskingOptions(true, true, List.of("(a|a)*\\1b")), warnings::add, Duration.ofMillis(50));
        String text = "secret data " + "a".repeat(60);

        assertTimeoutPreemptively(
                Duration.ofSeconds(10), () -> assertThat(custom.mask(text)).isEqualTo("****"));

        assertThat(warnings).singleElement().asString().contains("too expensive");
    }

    @Test
    void masksWholeValueWhenPatternOverflowsTheStack() {
        SecretMasker custom = masker("(a|b)*c");

        assertThat(custom.mask("ab".repeat(10_000))).isIn("****", "ab".repeat(10_000));
    }

    @Test
    void removesTextThatExtraPatternsDoNotSearch() {
        SecretMasker custom = masker("CUST-\\d+");
        String text = "x ".repeat(SecretMasker.MAX_PATTERN_INPUT) + "CUST-1";

        assertThat(custom.mask(text))
                .hasSize(SecretMasker.MAX_PATTERN_INPUT + SecretMasker.TRUNCATED.length())
                .endsWith(SecretMasker.TRUNCATED);
    }

    @Test
    void masksEveryOccurrenceAcrossLines() {
        assertThat(masker.mask("password=one\n\ttoken=two\r\nok"))
                .isEqualTo("password=****\n\ttoken=****\r\nok");
    }

    @Test
    void staysFastOnLongInput() {
        String text = "a".repeat(200_000) + " password=" + "b,".repeat(50_000) + " ://" + ":".repeat(2_000);

        assertTimeout(Duration.ofSeconds(5), () -> masker.mask(text));
    }

    @Test
    void staysFastOnLongInputForNewRules() {
        String text = "value '".repeat(20_000) + "\n" + "a.".repeat(100_000) + "@" + "a.".repeat(100_000)
                + "\n" + "1.".repeat(100_000) + "\n" + "For input string: \"".repeat(5_000);

        assertTimeout(Duration.ofSeconds(5), () -> masker.mask(text));
    }

    @Test
    void masksVeryLongUnnamedValues() {
        String value = "a".repeat(100_000);

        assertThat(masker.mask("value '" + value + "'")).isEqualTo("value '****'");
        assertThat(masker.mask("value \"" + value + "\"")).isEqualTo("value \"****\"");
        assertThat(masker.mask("value [" + value + "]")).isEqualTo("value [****]");
        assertThat(masker.mask("For input string: \"" + value + "\"")).isEqualTo("For input string: \"****\"");
    }

    private static SecretMasker masker(String... patterns) {
        return new SecretMasker(new MaskingOptions(true, true, List.of(patterns)));
    }
}
