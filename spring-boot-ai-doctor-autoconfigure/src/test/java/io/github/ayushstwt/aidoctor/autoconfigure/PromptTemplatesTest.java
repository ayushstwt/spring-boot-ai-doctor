package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.mock.env.MockEnvironment;

@ExtendWith(OutputCaptureExtension.class)
class PromptTemplatesTest {

    @TempDir
    private Path directory;

    @Test
    void isEmptyByDefault() {
        assertThat(PromptTemplates.load(AiSettings.from(new MockEnvironment()))).isEmpty();
    }

    @Test
    void readsFileByPathAndByFileUrl() throws IOException {
        Path file = Files.writeString(directory.resolve("prompt.txt"), "Explain {message}\nbriefly é");

        assertThat(load(null, file.toString())).isEqualTo("Explain {message}\nbriefly é");
        assertThat(load(null, file.toUri().toString())).isEqualTo("Explain {message}\nbriefly é");
    }

    @Test
    void readsClassPathResource() {
        assertThat(load(null, "classpath:test-prompt.txt").strip()).isEqualTo("From the class path: {message}");
    }

    @Test
    void prefersInlineTemplate() {
        assertThat(load("inline", "classpath:test-prompt.txt")).isEqualTo("inline");
    }

    @ParameterizedTest
    @ValueSource(strings = {"classpath:missing.txt", "file:missing.txt", "missing.txt", "https://example.invalid/p"})
    void warnsAndUsesDefaultWhenLocationCannotBeRead(String location, CapturedOutput output) {
        assertThat(load(null, location)).isEmpty();
        assertThat(output).containsOnlyOnce("cannot read the prompt template " + location);
    }

    private static String load(String template, String location) {
        return PromptTemplates.load(new AiSettings(true, null, "key", null, null, template, location, null));
    }
}
