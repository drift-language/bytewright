package dev.driftlang.bytewright.condition.exception;

import dev.driftlang.bytewright.exception.BytewrightUnsupportedOperationException;


/**
 * Thrown when {@code void} is used as a value.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class UnsupportedVoidAsValueException extends BytewrightUnsupportedOperationException {

    /**
     * Creates the Bytewright exception for an unsupported {@code void} usage,
     * as a value.
     */
    public UnsupportedVoidAsValueException() {
        super("void cannot be used as a value");
    }
}
