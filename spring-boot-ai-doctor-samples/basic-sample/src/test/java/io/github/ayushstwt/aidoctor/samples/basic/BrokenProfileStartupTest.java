package io.github.ayushstwt.aidoctor.samples.basic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.UnsatisfiedDependencyException;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class BrokenProfileStartupTest {

    @Test
    void failsToStartAndPrintsReport(CapturedOutput output) {
        assertThatExceptionOfType(UnsatisfiedDependencyException.class)
                .isThrownBy(() -> SpringApplication.run(BasicSampleApplication.class,
                        "--spring.profiles.active=broken"));

        assertThat(output)
                .contains("AI Doctor: startup failure report")
                .contains("Root cause : org.springframework.beans.factory.NoSuchBeanDefinitionException")
                // Spring Boot's own analysis must still be there
                .contains("APPLICATION FAILED TO START");
    }

    @Test
    void printsNoReportWhenDisabled(CapturedOutput output) {
        assertThatExceptionOfType(UnsatisfiedDependencyException.class)
                .isThrownBy(() -> SpringApplication.run(BasicSampleApplication.class,
                        "--spring.profiles.active=broken", "--ai-doctor.enabled=false"));

        assertThat(output)
                .doesNotContain("AI Doctor: startup failure report")
                .contains("APPLICATION FAILED TO START");
    }
}
