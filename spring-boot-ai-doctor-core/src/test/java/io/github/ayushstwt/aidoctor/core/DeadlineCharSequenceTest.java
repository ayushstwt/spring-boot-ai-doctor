package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import org.junit.jupiter.api.Test;

class DeadlineCharSequenceTest {

    @Test
    void behavesLikeItsTextBeforeTheDeadline() {
        CharSequence text = new DeadlineCharSequence("abc", System.nanoTime() + 60_000_000_000L);

        assertThat(text.length()).isEqualTo(3);
        assertThat(text.charAt(1)).isEqualTo('b');
        assertThat(text.subSequence(1, 3)).hasToString("bc");
        assertThat(text).hasToString("abc");
    }

    @Test
    void failsToBeReadAfterTheDeadline() {
        CharSequence text = new DeadlineCharSequence("abc", System.nanoTime() - 1);

        assertThatExceptionOfType(DeadlineCharSequence.DeadlineExceededException.class).isThrownBy(() -> {
            for (int i = 0; i < 2_000; i++) {
                text.charAt(0);
            }
        });
    }
}
