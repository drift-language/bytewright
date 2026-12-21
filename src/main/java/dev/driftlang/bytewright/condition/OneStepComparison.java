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

import java.lang.classfile.CodeBuilder;


/**
 * Emission of a one-step comparison instruction.
 * <p>
 * The JVM handles the comparison of 32-bit numeric types ({@code int},
 * {@code short}, {@code byte}, {@code char}), {@code boolean}, and references
 * with only one step; both operands are popped by the branch instruction
 * itself. Thus, {@link #prepareOperands} emits nothing and cannot be overriden.
 *
 * @author Jonathan (GitHub: belicfr)
 */
sealed abstract class OneStepComparison
        extends Comparison
        permits IntComparison, ReferenceComparison {

    /**
     * {@inheritDoc}
     * <p>
     * This method implementation does nothing.
     */
    @Override
    final void prepareOperands(final CodeBuilder builder, final ComparisonOperator operator) {
        // NOTE: no preliminary compare instruction is needed, the stack holds
        //  the two integers/references.
    }
}
