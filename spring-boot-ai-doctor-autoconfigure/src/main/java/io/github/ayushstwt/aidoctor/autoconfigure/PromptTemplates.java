package io.github.ayushstwt.aidoctor.autoconfigure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.util.StreamUtils;

/**
 * Finds the custom prompt template: {@code ai-doctor.ai.prompt-template} if set, otherwise
 * the file named by {@code ai-doctor.ai.prompt-template-location}.
 */
final class PromptTemplates {

    private static final Logger log = LoggerFactory.getLogger(PromptTemplates.class);

    private PromptTemplates() {
    }

    /**
     * @return the UTF-8 template, or an empty string when the default one is to be used
     */
    static String load(AiSettings settings) {
        if (!settings.promptTemplate().isBlank()) {
            return settings.promptTemplate();
        }
        String location = settings.promptTemplateLocation();
        if (location.isEmpty()) {
            return "";
        }
        try (InputStream input = resource(location).getInputStream()) {
            return StreamUtils.copyToString(input, StandardCharsets.UTF_8);
        }
        catch (IOException | RuntimeException ex) {
            log.warn("AI Doctor: cannot read the prompt template {}, using the default one", location);
            return "";
        }
    }

    /** Only the class path and files are read, a template is never fetched over the network. */
    private static Resource resource(String location) {
        if (location.startsWith("classpath:") || location.startsWith("file:")) {
            return new DefaultResourceLoader().getResource(location);
        }
        return new FileSystemResource(location);
    }
}
