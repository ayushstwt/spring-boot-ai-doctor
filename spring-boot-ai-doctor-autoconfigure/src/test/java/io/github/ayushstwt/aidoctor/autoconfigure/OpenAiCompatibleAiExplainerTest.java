package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import io.github.ayushstwt.aidoctor.core.FailureReportFactory;
import io.github.ayushstwt.aidoctor.core.MaskingOptions;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** Talks to a stub server on the loopback interface, never to a real provider. */
@ExtendWith(OutputCaptureExtension.class)
class OpenAiCompatibleAiExplainerTest {

    private static final String API_KEY = "test-key-value";

    private final FailureReport report = new FailureReportFactory()
            .create(new IllegalStateException("password=hidden-value"));

    private final AtomicReference<String> requestPath = new AtomicReference<>();

    private final AtomicReference<String> requestBody = new AtomicReference<>();

    private final AtomicReference<String> authorization = new AtomicReference<>();

    private volatile int status = 200;

    private volatile String response = "";

    private HttpServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requestPath.set(exchange.getRequestURI().getPath());
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsMaskedPromptAndReturnsAnswer() {
        response = completion("Do this.", "stop");

        assertThat(explain()).contains("Do this.");
        assertThat(requestPath.get()).isEqualTo("/openai/v1/chat/completions");
        assertThat(authorization.get()).isEqualTo("Bearer " + API_KEY);
        assertThat(requestBody.get())
                .contains("\"model\":\"some-model\"", "\"max_completion_tokens\":2048", "password=****")
                .doesNotContain("hidden-value", "temperature");
    }

    @Test
    void sendsCustomPromptWithConfiguredMasking() {
        response = completion("Do this.", "stop");
        AiSettings defaults = settings();
        AiSettings custom = new AiSettings(true, defaults.baseUrl(), API_KEY, "some-model", defaults.timeout(),
                "Custom: {message}", null, new MaskingOptions(true, true, List.of("hidden-[a-z]+")));

        assertThat(limited(custom)).contains("Do this.");
        assertThat(requestBody.get()).contains("\"content\":\"Custom: password=****\"");
    }

    @Test
    void ollamaSendsMaxTokensAndAPlaceholderKey() {
        response = completion("Local answer.", "stop");
        AiSettings ollama = new AiSettings(true, AiProvider.OLLAMA, settings().baseUrl(), "", null,
                null, null, null, null);

        assertThat(limited(ollama)).contains("Local answer.");
        assertThat(requestPath.get()).isEqualTo("/openai/v1/chat/completions");
        assertThat(authorization.get()).isEqualTo("Bearer " + AiSettings.PLACEHOLDER_API_KEY);
        assertThat(requestBody.get()).contains("\"model\":\"llama3.2\"", "\"max_tokens\":2048")
                .doesNotContain("max_completion_tokens");
    }

    @Test
    void completeSendsThePromptAsItIs() {
        response = completion("Summary.", "stop");
        AiSettings settings = settings();

        Optional<String> answer = new OpenAiCompatibleAiExplainer(settings)
                .complete("Summarise <diagnostics-data>x</diagnostics-data>");

        assertThat(answer).contains("Summary.");
        assertThat(requestBody.get()).contains("\"content\":\"Summarise <diagnostics-data>x</diagnostics-data>\"");
    }

    @Test
    void marksAnswerThatWasCutOff() {
        response = completion("Do", "length");

        assertThat(explain()).contains("Do" + OpenAiCompatibleAiExplainer.CUT_OFF);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{}",
        "{\"choices\":[]}",
        "{\"choices\":[{\"message\":{\"role\":\"assistant\",\"content\":\"\"}}]}",
        "{\"choices\":[{\"message\":{\"role\":\"assistant\"}}]}"
    })
    void returnsNothingForEmptyAnswer(String body, CapturedOutput output) {
        response = body;

        assertThat(explain()).isEmpty();
        assertThat(output).containsOnlyOnce("no AI explanation").doesNotContain("startup");
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 429, 500})
    void reportsHttpStatusWithoutBodyOrKey(int errorStatus, CapturedOutput output) {
        status = errorStatus;
        response = "{\"error\":\"do-not-log\"}";

        assertThat(explain()).isEmpty();
        assertThat(output)
                .containsOnlyOnce("no AI explanation, the provider returned HTTP " + errorStatus)
                .doesNotContain("do-not-log", API_KEY);
    }

    @Test
    void survivesConnectionError(CapturedOutput output) {
        AiSettings settings = settings();
        server.stop(0);

        assertThat(limited(settings)).isEmpty();
        assertThat(output).containsOnlyOnce("no AI explanation, the call failed with");
    }

    @Test
    void survivesKeyThatIsNotAValidHeader(CapturedOutput output) {
        AiSettings settings = new AiSettings(true, settings().baseUrl(), "bad\nkey-value", "m", null);

        assertThat(limited(settings)).isEmpty();
        assertThat(output).contains("no AI explanation").doesNotContain("key-value");
    }

    private Optional<String> explain() {
        return limited(settings());
    }

    private Optional<String> limited(AiSettings settings) {
        return new TimeLimitedAiExplainer(new OpenAiCompatibleAiExplainer(settings), settings.timeout())
                .explain(report);
    }

    private AiSettings settings() {
        String baseUrl = "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort()
                + "/openai";
        return new AiSettings(true, baseUrl, API_KEY, "some-model", Duration.ofSeconds(10));
    }

    private static String completion(String content, String finishReason) {
        return "{\"choices\":[{\"index\":0,\"finish_reason\":\"" + finishReason
                + "\",\"message\":{\"role\":\"assistant\",\"content\":\"" + content + "\"}}]}";
    }
}
