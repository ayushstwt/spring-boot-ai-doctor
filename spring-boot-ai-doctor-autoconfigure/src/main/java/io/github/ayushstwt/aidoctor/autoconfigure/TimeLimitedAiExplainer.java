package io.github.ayushstwt.aidoctor.autoconfigure;

import io.github.ayushstwt.aidoctor.autoconfigure.OpenAiCompatibleAiExplainer.ProviderHttpException;
import io.github.ayushstwt.aidoctor.core.AiExplainer;
import io.github.ayushstwt.aidoctor.core.FailureReport;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs another {@link AiExplainer} on its own thread and waits for it no longer than the
 * timeout. It never throws: every failure becomes one short warning and an empty result.
 *
 * <p>Exception messages are never logged, they can repeat the request, the response body
 * or the API key.
 */
class TimeLimitedAiExplainer implements AiExplainer {

    static final String WARNING = "AI Doctor: no AI explanation, {}";

    private static final Logger log = LoggerFactory.getLogger(TimeLimitedAiExplainer.class);

    private final AiExplainer delegate;

    private final Duration timeout;

    TimeLimitedAiExplainer(AiExplainer delegate, Duration timeout) {
        this.delegate = delegate;
        this.timeout = timeout;
    }

    @Override
    public Optional<String> explain(FailureReport report) {
        return run(() -> delegate.explain(report));
    }

    @Override
    public Optional<String> complete(String prompt) {
        return run(() -> delegate.complete(prompt));
    }

    private Optional<String> run(Callable<Optional<String>> call) {
        FutureTask<Optional<String>> task = new FutureTask<>(call);
        try {
            Thread thread = new Thread(task, "ai-doctor-explainer");
            // A call that ignores the interrupt must not keep the failed application alive
            thread.setDaemon(true);
            thread.start();

            Optional<String> answer = task.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
                    .filter(text -> !text.isBlank());
            if (answer.isEmpty()) {
                log.warn(WARNING, "the answer was empty");
            }
            return answer;
        }
        catch (TimeoutException ex) {
            log.warn(WARNING, "no answer within " + timeout.toMillis() + " ms");
        }
        catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn(WARNING, "the call was interrupted");
        }
        catch (ExecutionException ex) {
            log.warn(WARNING, describe(ex.getCause()));
        }
        catch (Throwable ex) {
            log.warn(WARNING, describe(ex));
        }
        finally {
            task.cancel(true);
        }
        return Optional.empty();
    }

    static String describe(Throwable failure) {
        Throwable rootCause = failure;
        for (int depth = 0; depth < 20 && rootCause != null; depth++) {
            if (rootCause instanceof ProviderHttpException http) {
                return "the provider returned HTTP " + http.status();
            }
            if (rootCause.getCause() == null) {
                break;
            }
            rootCause = rootCause.getCause();
        }
        return "the call failed with " + (rootCause == null ? "an unknown error" : rootCause.getClass().getSimpleName());
    }
}
