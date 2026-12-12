package io.github.ayushstwt.aidoctor.samples.basic;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Deliberately breaks startup when the {@code broken} profile is active, by requiring a
 * bean that nothing provides.
 */
@Configuration(proxyBeanMethods = false)
@Profile("broken")
class BrokenStartupConfiguration {

    @Bean
    GreetingService greetingService(GreetingRepository repository) {
        return new GreetingService(repository);
    }

    /** No implementation exists, on purpose. */
    interface GreetingRepository {
    }

    record GreetingService(GreetingRepository repository) {
    }
}
