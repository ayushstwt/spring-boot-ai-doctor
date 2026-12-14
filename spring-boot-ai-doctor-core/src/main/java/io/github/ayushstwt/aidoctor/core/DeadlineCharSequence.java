package io.github.ayushstwt.aidoctor.core;

/**
 * Text that can only be read until a deadline.
 *
 * <p>{@code java.util.regex} has no timeout, but it reads its input through
 * {@link CharSequence#charAt(int)}, so this stops a pattern that backtracks without end.
 */
final class DeadlineCharSequence implements CharSequence {

    private final CharSequence text;

    private final long deadline;

    private int reads;

    /**
     * @param deadline value of {@link System#nanoTime()} after which reading fails
     */
    DeadlineCharSequence(CharSequence text, long deadline) {
        this.text = text;
        this.deadline = deadline;
    }

    @Override
    public char charAt(int index) {
        // Looking at the clock on every read would cost more than the matching itself
        if ((++reads & 0x3FF) == 0 && System.nanoTime() - deadline > 0) {
            throw new DeadlineExceededException();
        }
        return text.charAt(index);
    }

    @Override
    public int length() {
        return text.length();
    }

    @Override
    public CharSequence subSequence(int start, int end) {
        return text.subSequence(start, end);
    }

    @Override
    public String toString() {
        return text.toString();
    }

    static final class DeadlineExceededException extends RuntimeException {

        private static final long serialVersionUID = 1L;
    }
}
