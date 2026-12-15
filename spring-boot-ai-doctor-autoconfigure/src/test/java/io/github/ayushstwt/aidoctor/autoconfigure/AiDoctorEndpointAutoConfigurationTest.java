package io.github.ayushstwt.aidoctor.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AiDoctorEndpointAutoConfigurationTest {

    private static final String EXPOSE = "management.endpoints.web.exposure.include=aidoctor";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(AiDoctorEndpointAutoConfiguration.class));

    @Test
    void endpointExistsWhenExposed() {
        runner.withPropertyValues(EXPOSE).run(context -> assertThat(context).hasSingleBean(AiDoctorEndpoint.class));
    }

    @Test
    void endpointIsAbsentWhenNotExposed() {
        runner.run(context -> assertThat(context).doesNotHaveBean(AiDoctorEndpoint.class));
        runner.withPropertyValues("management.endpoints.web.exposure.include=health")
                .run(context -> assertThat(context).doesNotHaveBean(AiDoctorEndpoint.class));
    }

    @Test
    void endpointIsAbsentWhenItsAccessIsTurnedOff() {
        runner.withPropertyValues(EXPOSE, "management.endpoint.aidoctor.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(AiDoctorEndpoint.class));
    }

    @Test
    void endpointIsAbsentWhenAiDoctorIsDisabled() {
        runner.withPropertyValues(EXPOSE, "ai-doctor.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(AiDoctorEndpoint.class));
    }

    @Test
    void autoConfigurationBacksOffWithoutActuator() {
        runner.withClassLoader(new FilteredClassLoader(Endpoint.class))
                .withPropertyValues(EXPOSE)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(AiDoctorEndpoint.class);
                    assertThat(context).doesNotHaveBean(AiDoctorEndpointAutoConfiguration.class);
                });
    }

    @Test
    void autoConfigurationBacksOffWithoutTheActuatorAutoConfigureModule() {
        runner.withClassLoader(new FilteredClassLoader("org.springframework.boot.actuate.autoconfigure"))
                .withPropertyValues(EXPOSE)
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(AiDoctorEndpoint.class));
    }

    @Test
    void ownEndpointBeanWins() {
        runner.withPropertyValues(EXPOSE)
                .withBean("custom", AiDoctorEndpoint.class, () -> new AiDoctorEndpoint(null, 1))
                .run(context -> assertThat(context).hasSingleBean(AiDoctorEndpoint.class).hasBean("custom"));
    }

    @Test
    void invalidMaxConditionsGivesOneWarning(CapturedOutput output) {
        runner.withPropertyValues(EXPOSE, "ai-doctor.actuator.max-conditions=oops").run(context -> {
            assertThat(context).hasSingleBean(AiDoctorEndpoint.class);
            assertThat(context.getBean(AiDoctorEndpoint.class).diagnostics().settings())
                    .containsEntry("ai-doctor.actuator.max-conditions", "20");
        });
        assertThat(output.getAll().split("ai-doctor.actuator.max-conditions must be a number", -1)).hasSize(2);
    }
}
