package dev.driftlang.bytewright.exception;


/**
 * Thrown when an unsupported operation is attempted.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class BytewrightUnsupportedOperationException extends BytewrightException {

    /**
     * Creates the Bytewright exception for an unsupported operation.
     *
     * @param message the exception's message.
     */
    public BytewrightUnsupportedOperationException(final String message) {
        super(message);
    }
}
