package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import io.github.ayushstwt.aidoctor.core.PromptBuilder;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.model.ModelOptionsUtils;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.openai.api.OpenAiApi.ChatCompletion;
import org.springframework.ai.openai.api.OpenAiApi.ChatCompletionFinishReason;
import org.springframework.ai.openai.api.OpenAiApi.ChatCompletionMessage;
import org.springframework.ai.openai.api.OpenAiApi.ChatCompletionRequest;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.DefaultResponseErrorHandler;
import org.springframework.web.client.RestClient;

/**
 * Asks an OpenAI-compatible chat completions endpoint for an explanation, using the
 * client of Spring AI. It is built by hand, because no beans exist when startup fails.
 *
 * <p>It calls {@link OpenAiApi} and not {@code OpenAiChatModel}, because the chat model
 * logs the whole prompt when a provider returns no choices.
 *
 * <p>Failures are thrown, {@link TimeLimitedAiExplainer} turns them into a warning.
 */
class OpenAiCompatibleAiExplainer implements AiExplainer {

    /** Includes the reasoning tokens of models that reason before they answer. */
    static final int MAX_COMPLETION_TOKENS = 2_048;

    static final String CUT_OFF = "\n[answer cut off at the length limit]";

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleAiExplainer.class);

    private final PromptBuilder promptBuilder;

    private final AiSettings settings;

    OpenAiCompatibleAiExplainer(AiSettings settings) {
        this.settings = settings;
        this.promptBuilder = createPromptBuilder(settings);
    }

    static PromptBuilder createPromptBuilder(AiSettings settings) {
        // Spring Boot no longer forwards java.util.logging once startup has failed, so the
        // warnings of the core module would be lost without this
        return new PromptBuilder(PromptTemplates.load(settings), settings.masking(), log::warn);
    }

    @Override
    public Optional<String> explain(FailureReport report) {
        return complete(promptBuilder.build(report));
    }

    /** The prompt must already be masked. */
    @Override
    public Optional<String> complete(String prompt) {
        ChatCompletion completion = createApi().chatCompletionEntity(createRequest(prompt)).getBody();
        if (completion == null || completion.choices() == null || completion.choices().isEmpty()) {
            return Optional.empty();
        }
        ChatCompletion.Choice choice = completion.choices().get(0);
        String answer = choice.message() == null ? null : choice.message().content();
        if (answer == null || answer.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(choice.finishReason() == ChatCompletionFinishReason.LENGTH ? answer + CUT_OFF : answer);
    }

    private OpenAiApi createApi() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(settings.timeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(settings.timeout());

        return OpenAiApi.builder()
                .baseUrl(settings.baseUrl())
                .apiKey(settings.effectiveApiKey())
                .restClientBuilder(RestClient.builder().requestFactory(requestFactory))
                .responseErrorHandler(new StatusOnlyErrorHandler())
                .build();
    }

    private ChatCompletionRequest createRequest(String prompt) {
        ChatCompletionMessage message = new ChatCompletionMessage(prompt, ChatCompletionMessage.Role.USER);
        // No temperature, some models accept only their own default
        ChatCompletionRequest request = new ChatCompletionRequest(List.of(message), settings.model(), (Double) null);
        OpenAiChatOptions.Builder limit = OpenAiChatOptions.builder();
        // Ollama documents max_tokens only
        OpenAiChatOptions options = (settings.provider().usesMaxCompletionTokens()
                ? limit.maxCompletionTokens(MAX_COMPLETION_TOKENS) : limit.maxTokens(MAX_COMPLETION_TOKENS)).build();
        return ModelOptionsUtils.merge(options, request, ChatCompletionRequest.class);
    }

    /** An HTTP error of the provider. Carries the status only, never the response body. */
    static final class ProviderHttpException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final int status;

        ProviderHttpException(int status) {
            super("HTTP " + status);
            this.status = status;
        }

        int status() {
            return status;
        }
    }

    private static final class StatusOnlyErrorHandler extends DefaultResponseErrorHandler {

        @Override
        public void handleError(URI url, HttpMethod method, ClientHttpResponse response) throws IOException {
            throw new ProviderHttpException(response.getStatusCode().value());
        }
    }
}
