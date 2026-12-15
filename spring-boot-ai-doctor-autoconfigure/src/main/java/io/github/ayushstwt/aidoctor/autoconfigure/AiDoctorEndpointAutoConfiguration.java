package io.github.ayushstwt.aidoctor.autoconfigure;

import org.springframework.boot.actuate.autoconfigure.endpoint.condition.ConditionalOnAvailableEndpoint;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

/**
 * Adds the {@code aidoctor} actuator endpoint, when Actuator is on the class path, the
 * endpoint is exposed and {@code ai-doctor.enabled} is not {@code false}.
 *
 * <p>{@link AutoConfiguration} already makes this a configuration without proxied bean
 * methods ({@code proxyBeanMethods = false}).
 */
@AutoConfiguration(afterName = "org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration")
// Both: spring-boot-actuator alone has the annotation but not the availability condition
@ConditionalOnClass({ Endpoint.class, ConditionalOnAvailableEndpoint.class })
@ConditionalOnProperty(prefix = "ai-doctor", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AiDoctorEndpointAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnAvailableEndpoint
    public AiDoctorEndpoint aiDoctorEndpoint(ApplicationContext context) {
        return new AiDoctorEndpoint(context, ActuatorLimits.maxConditions(context.getEnvironment()),
                AiSummaryService.create(context.getEnvironment()));
    }
}
