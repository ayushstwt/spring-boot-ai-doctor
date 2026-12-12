package io.github.ayushstwt.aidoctor.core;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Replaces values that look like secrets with {@value #MASK}.
 *
 * <p>Masking is pattern based and therefore best effort. It cannot recognise every secret,
 * for example a password that is quoted in free text without a name in front of it.
 */
public final class SecretMasker {

    static final String MASK = "****";

    // Passwords may contain '@' and '/' is not allowed unencoded, so match up to the last '@'
    private static final Pattern URL_CREDENTIALS = Pattern.compile(
            "(://)[^\\s/?#'\"@:]*+:[^\\s/?#'\"]*@");

    private static final Pattern ORACLE_CREDENTIALS = Pattern.compile(
            "(jdbc:oracle:[a-z0-9]++:)[^\\s/@'\"]++/[^\\s@'\"]++@");

    private static final Pattern BEARER_TOKEN = Pattern.compile(
            "(?i)(\\bbearer[ \\t]++)(?=[A-Za-z._~+/=-]*+[0-9])[A-Za-z0-9._~+/=-]{8,}+");

    /**
     * {@code name=value}, {@code name: value} and {@code "name": "value"}. The name may be
     * the end of a longer one, as in {@code spring.datasource.password}. Answers such as
     * {@code using password: YES} are kept, they are useful and not secret.
     */
    private static final Pattern NAMED_SECRET = Pattern.compile(
            "(?i)((?:password|passwd|pwd|secret|token|api[-_.]?key|authorization|bearer)"
                    + "(?:[-_.]?(?:access[-_.]?key|key|value))?"
                    + "[\"']?[ \\t]*+(?:=>|[:=])[ \\t]*+"
                    + "(?:(?:bearer|basic|token|apikey)[ \\t]++)?)"
                    + "(?!(?:yes|no|true|false|null)(?![A-Za-z0-9]))"
                    + "(?:(\")(?:\\\\.|[^\"\\\\\\r\\n])++\""
                    + "|(')[^'\\r\\n]++'"
                    // unquoted: up to white space or a delimiter that ends a value
                    + "|[^\\s\"']\\S*?(?=$|\\s|[,;&](?:\\s|$|[\\w.-]++=)|[\"')\\]}](?=[\\s,;.]|$)))");

    private static final Pattern API_KEY = Pattern.compile(
            "(?<![A-Za-z0-9_-])(?:sk-[A-Za-z0-9_-]{16,}+|gsk_[A-Za-z0-9]{16,}+"
                    + "|gh[pousr]_[A-Za-z0-9]{16,}+|github_pat_[A-Za-z0-9_]{20,}+|AKIA[0-9A-Z]{16})");

    /**
     * @param text any text, not {@code null}
     * @return the text with recognised secrets replaced
     */
    public String mask(String text) {
        Objects.requireNonNull(text, "text");

        String masked = URL_CREDENTIALS.matcher(text).replaceAll("$1" + MASK + "@");
        masked = ORACLE_CREDENTIALS.matcher(masked).replaceAll("$1" + MASK + "@");
        masked = BEARER_TOKEN.matcher(masked).replaceAll("$1" + MASK);
        // $2 and $3 are the opening quote, so that quoted values stay quoted
        masked = NAMED_SECRET.matcher(masked).replaceAll("$1$2$3" + MASK + "$2$3");
        return API_KEY.matcher(masked).replaceAll(MASK);
    }
}
