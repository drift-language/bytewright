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
 * Comparison between two longs on the operand stack. As the JVM has no
 * instruction that branches directly on two longs, this class first emits
 * {@code lcmp}, which replaces both operands with an integer result (-1, 0,
 * or 1), then branches on that result against zero. Unlike floating-point
 * comparisons, a single instruction covers every operator, since longs have
 * no {@code NaN}.
 *
 * @author Jonathan (GitHub: belicfr)
 */
final class LongComparison extends TwoStepsComparison {

    @Override
    void prepareOperands(final CodeBuilder builder, final ComparisonOperator operator) {
        builder.lcmp();
    }
}
