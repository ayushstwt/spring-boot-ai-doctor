package io.github.ayushstwt.aidoctor.core;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * Replaces values that look like secrets or personal data with {@value #MASK}.
 *
 * <p>Masking is pattern based and therefore best effort. It cannot recognise every secret,
 * for example a password that stands in free text without a name in front of it.
 *
 * <p>User-defined patterns are applied after the built-in rules. Only the first
 * {@value #MAX_PATTERN_INPUT} characters are searched with them, the rest of a longer text
 * is removed. A pattern that takes too long on a text causes the whole text to be masked,
 * because it is unknown what it should have hidden.
 */
public final class SecretMasker {

    static final String MASK = "****";

    static final String EMAIL_MASK = "****@****";

    static final int MAX_PATTERN_INPUT = 20_000;

    static final String TRUNCATED = "... (truncated)";

    private static final Duration PATTERN_TIMEOUT = Duration.ofMillis(200);

    private static final Logger log = System.getLogger(SecretMasker.class.getName());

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
     * A value after the word {@code value}, as in {@code for value [abc]} or
     * {@code value 'abc'}. A missing closing quote masks the rest of the line. Kept are
     * unresolved placeholders, and the text quoted by Spring when it cannot resolve one.
     */
    private static final Pattern UNNAMED_VALUE = Pattern.compile(
            "(?i)((?<![(A-Za-z0-9_])(?<!placeholder '[^'\\r\\n]{0,200}' in )value[ \\t]*+[:=]?[ \\t]*+)"
                    + "(?![\"'\\[]\\$\\{[^}:\\r\\n]*+\\}[\"'\\]])"
                    + "(?:(\")(?:[^\"\\r\\n]|\"(?![\\s;,.:)\\]}]|$))*+\"?"
                    + "|(')(?:[^'\\r\\n]|'(?![\\s;,.:)\\]}]|$))*+'?"
                    + "|(\\[)(?:[^\\[\\]\\r\\n]|\\[[^\\[\\]\\r\\n]*+\\])*+\\])");

    /** The message of a {@link NumberFormatException}. */
    private static final Pattern INPUT_STRING = Pattern.compile(
            "(\\bFor input string: \")(?:[^\"\\r\\n]|\"(?![\\s;,.:)\\]}]|$))*+(\"?)");

    /** The message of Spring's duration and data size conversion. */
    private static final Pattern INVALID_AMOUNT = Pattern.compile(
            "'[^'\\r\\n]*+'(?= is not a valid (?:duration|data size|period)\\b)");

    // The lookbehind lets a match start only at the beginning of a word, which keeps it linear
    private static final Pattern EMAIL = Pattern.compile(
            "(?<![A-Za-z0-9._%+-])[A-Za-z0-9._%+-]++@(?:[A-Za-z0-9-]++\\.){1,32}[A-Za-z]{2,}+");

    /** Four numbers, so that a version such as 3.5.16 is left alone. */
    private static final Pattern IPV4_ADDRESS = Pattern.compile(
            "(?<![A-Za-z0-9_.])(?:(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])\\.){3}"
                    + "(?:25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])(?![A-Za-z0-9_]|\\.[0-9])");

    private final MaskingOptions options;

    private final List<Pattern> extraPatterns;

    private final Duration patternTimeout;

    private final Consumer<String> warnings;

    public SecretMasker() {
        this(MaskingOptions.defaults());
    }

    /**
     * Warnings go to the {@link System.Logger} of this class.
     */
    public SecretMasker(MaskingOptions options) {
        this(options, message -> log.log(Level.WARNING, message));
    }

    /**
     * An extra pattern that is not a valid regular expression is skipped with a warning.
     *
     * @param warnings receives the warnings, for callers that log in their own way
     */
    public SecretMasker(MaskingOptions options, Consumer<String> warnings) {
        this(options, warnings, PATTERN_TIMEOUT);
    }

    SecretMasker(MaskingOptions options, Consumer<String> warnings, Duration patternTimeout) {
        this.options = Objects.requireNonNull(options, "options");
        this.warnings = Objects.requireNonNull(warnings, "warnings");
        this.patternTimeout = patternTimeout;
        this.extraPatterns = compile(options.extraPatterns());
    }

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
        masked = API_KEY.matcher(masked).replaceAll(MASK);
        // $2, $3 and $4 are the opening quote or bracket
        masked = UNNAMED_VALUE.matcher(masked).replaceAll(match -> Matcher.quoteReplacement(
                match.group(1) + enclose(match.group(2), match.group(3), match.group(4))));
        masked = INPUT_STRING.matcher(masked).replaceAll("$1" + MASK + "$2");
        masked = INVALID_AMOUNT.matcher(masked).replaceAll("'" + MASK + "'");
        if (options.maskEmails()) {
            masked = EMAIL.matcher(masked).replaceAll(EMAIL_MASK);
        }
        if (options.maskIpAddresses()) {
            masked = IPV4_ADDRESS.matcher(masked).replaceAll(MASK);
        }
        return maskExtraPatterns(masked);
    }

    private static String enclose(String doubleQuote, String singleQuote, String bracket) {
        if (bracket != null) {
            return "[" + MASK + "]";
        }
        String quote = doubleQuote != null ? doubleQuote : singleQuote;
        return quote + MASK + quote;
    }

    private String maskExtraPatterns(String text) {
        if (extraPatterns.isEmpty()) {
            return text;
        }
        boolean tooLong = text.length() > MAX_PATTERN_INPUT;
        String masked = tooLong ? text.substring(0, MAX_PATTERN_INPUT) : text;
        for (Pattern pattern : extraPatterns) {
            try {
                masked = replaceWithin(pattern, masked);
            }
            catch (DeadlineCharSequence.DeadlineExceededException | StackOverflowError ex) {
                warnings.accept("AI Doctor: masking pattern '" + pattern.pattern()
                        + "' is too expensive, the whole value was masked");
                return MASK;
            }
        }
        return tooLong ? masked + TRUNCATED : masked;
    }

    private String replaceWithin(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(
                new DeadlineCharSequence(text, System.nanoTime() + patternTimeout.toNanos()));
        StringBuilder result = new StringBuilder(text.length());
        int end = 0;
        while (matcher.find()) {
            // An empty match hides nothing
            if (matcher.end() > matcher.start()) {
                result.append(text, end, matcher.start()).append(MASK);
                end = matcher.end();
            }
        }
        return result.append(text, end, text.length()).toString();
    }

    private List<Pattern> compile(List<String> expressions) {
        List<Pattern> patterns = new ArrayList<>();
        for (String expression : expressions) {
            if (expression.isBlank()) {
                continue;
            }
            try {
                patterns.add(Pattern.compile(expression));
            }
            catch (PatternSyntaxException ex) {
                warnings.accept("AI Doctor: skipped invalid masking pattern '" + expression + "': "
                        + ex.getDescription());
            }
        }
        return patterns;
    }
}
