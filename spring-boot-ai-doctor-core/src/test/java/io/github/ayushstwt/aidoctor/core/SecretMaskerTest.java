package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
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
        "Failed to reach http://host:8080/users/bob@example.com",
        "Failed to reach http://host:8080?mail=bob@example.com",
        "\tat example.TokenService.create(TokenService.java:42)",
        "org.example.InvalidPasswordException: password must not be empty"
    })
    void leavesNormalTextUnchanged(String text) {
        assertThat(masker.mask(text)).isEqualTo(text);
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
}
