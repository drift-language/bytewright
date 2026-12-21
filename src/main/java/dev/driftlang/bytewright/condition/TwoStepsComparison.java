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

import java.lang.classfile.Opcode;


/**
 * Comparison of operands that no JVM branch instruction can compare
 * directly: {@code long}, {@code float} and {@code double}.
 * <p>
 * The opcodes are the same for all the supported type comparisons, so
 * {@link #branchOpcode} is implemented here. Subclasses must provide an
 * implementation of {@link #prepareOperands}.
 *
 * @author Jonathan (GitHub: belicfr)
 */
sealed abstract class TwoStepsComparison
        extends Comparison
        permits DoubleComparison, FloatComparison, LongComparison {

    /**
     * {@inheritDoc}
     * <p>
     * This implementation returns the {@code if<cond>} opcode, which compares
     * the {@code int} result of the compare instruction against zero.
     */
    @Override
    final Opcode branchOpcode(final ComparisonOperator operator) {
        return switch (operator) {
            case EQ -> Opcode.IFEQ;
            case NE -> Opcode.IFNE;

            case LT -> Opcode.IFLT;
            case LE -> Opcode.IFLE;

            case GT -> Opcode.IFGT;
            case GE -> Opcode.IFGE;
        };
    }
}
