/*******************************************************************************
 * Drift Programming Language
 * Bytewright Library
 *
 * Copyright (c) 2026. Jonathan (GitHub: belicfr)
 *
 * This source code is licensed under the Apache 2.0 License.
 * See the LICENSE file in the root directory for details.
 ******************************************************************************/

package dev.driftlang.bytewright.condition.exception;

import dev.driftlang.bytewright.condition.ComparisonOperator;
import dev.driftlang.bytewright.exception.BytewrightUnsupportedOperationException;


/**
 * Thrown when two references are compared with an unsupported operator.
 * References support only {@link ComparisonOperator#EQ} and {@link
 * ComparisonOperator#NE}.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class UnsupportedComparisonOnReferenceException extends BytewrightUnsupportedOperationException {

    /**
     * Creates the exception for an unsupported operator applied to references.
     */
    public UnsupportedComparisonOnReferenceException() {
        super("a reference only supports EQ and NE operators.");
    }
}
