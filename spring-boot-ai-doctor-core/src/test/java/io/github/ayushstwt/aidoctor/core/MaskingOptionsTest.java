package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MaskingOptionsTest {

    @Test
    void masksEmailsAndIpAddressesByDefault() {
        assertThat(MaskingOptions.defaults()).isEqualTo(new MaskingOptions(true, true, List.of()));
    }

    @Test
    void copiesPatternsAndAcceptsNull() {
        List<String> patterns = new ArrayList<>(List.of("a"));

        MaskingOptions options = new MaskingOptions(true, true, patterns);
        patterns.add("b");

        assertThat(options.extraPatterns()).containsExactly("a");
        assertThatExceptionOfType(UnsupportedOperationException.class)
                .isThrownBy(() -> options.extraPatterns().add("c"));
        assertThat(new MaskingOptions(true, true, null).extraPatterns()).isEmpty();
    }
}
