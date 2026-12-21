/*******************************************************************************
 * Drift Programming Language
 * Bytewright Library
 *
 * Copyright (c) 2026. Jonathan (GitHub: belicfr)
 *
 * This source code is licensed under the Apache 2.0 License.
 * See the LICENSE file in the root directory for details.
 ******************************************************************************/

package dev.driftlang.bytewright.condition;

import dev.driftlang.bytewright.condition.exception.UnsupportedComparisonOnReferenceException;

import java.lang.classfile.Opcode;


/**
 * Comparison between two references on the operand stack. As Bytewright aims to
 * follow the Java's semantics, references can only be compared for equality
 * ({@link ComparisonOperator#EQ} and {@link ComparisonOperator#NE}); any
 * ordering operator throws {@link UnsupportedComparisonOnReferenceException}.
 *
 * @author Jonathan (GitHub: belicfr)
 */
final class ReferenceComparison extends OneStepComparison {

    @Override
    Opcode branchOpcode(final ComparisonOperator operator) {
        return switch (operator) {
            case EQ -> Opcode.IF_ACMPEQ;
            case NE -> Opcode.IF_ACMPNE;

            default -> throw new UnsupportedComparisonOnReferenceException();
            // NOTE: a reference cannot be compared using ordering operators.
        };
    }
}
