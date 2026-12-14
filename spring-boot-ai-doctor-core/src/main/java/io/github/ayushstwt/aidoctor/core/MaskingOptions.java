package io.github.ayushstwt.aidoctor.core;

import java.util.List;

/**
 * What {@link SecretMasker} masks on top of its built-in rules for secrets.
 *
 * @param maskEmails      whether to mask email addresses
 * @param maskIpAddresses whether to mask IPv4 addresses
 * @param extraPatterns   user-defined regular expressions, every match of which is masked;
 *                        {@code null} counts as none
 */
public record MaskingOptions(boolean maskEmails, boolean maskIpAddresses, List<String> extraPatterns) {

    public MaskingOptions {
        extraPatterns = extraPatterns == null ? List.of() : List.copyOf(extraPatterns);
    }

    /** Emails and IPv4 addresses are masked, there are no extra patterns. */
    public static MaskingOptions defaults() {
        return new MaskingOptions(true, true, List.of());
    }
}
