package io.github.ayushstwt.aidoctor.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class BeanSummaryTest {

    @Test
    void countsBeansPerTopLevelPackageLargestFirst() {
        BeanSummary summary = BeanSummary.of(6, Arrays.asList(
                "org.springframework.web.Foo", "org.springframework.core.Bar", "org.springframework.Baz",
                "com.example.app.A", "com.example.app.B", "Plain"));

        assertThat(summary.totalBeans()).isEqualTo(6);
        assertThat(summary.beansPerPackage()).containsExactly(
                java.util.Map.entry("org.springframework", 3),
                java.util.Map.entry("com.example", 2),
                java.util.Map.entry("(default)", 1));
    }

    @Test
    void keepsOnlyTheTenLargestPackages() {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            names.add("org.pkg" + String.format("%02d", i) + ".Type");
        }

        BeanSummary summary = BeanSummary.of(15, names);

        assertThat(summary.totalBeans()).isEqualTo(15);
        assertThat(summary.beansPerPackage()).hasSize(BeanSummary.MAX_PACKAGES);
    }

    @Test
    void totalMayBeLargerThanTheKnownTypes() {
        BeanSummary summary = BeanSummary.of(5, Arrays.asList("a.b.C", null, " "));

        assertThat(summary.totalBeans()).isEqualTo(5);
        assertThat(summary.beansPerPackage()).containsOnlyKeys("a.b");
    }

    @Test
    void emptyAndNullInput() {
        assertThat(BeanSummary.of(0, null)).isEqualTo(BeanSummary.empty());
        assertThat(new BeanSummary(-3, null).totalBeans()).isZero();
    }
}
