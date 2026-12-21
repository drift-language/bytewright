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
 * Comparison between two doubles on the operand stack. As the JVM has no
 * instruction that branches directly on two doubles, this class first emits
 * {@code dcmpl} or {@code dcmpg} regarding the current operator, which replaces
 * both operands with an integer result (-1, 0, or 1), then branches on that
 * result against zero.
 *
 * @author Jonathan (GitHub: belicfr)
 */
final class DoubleComparison extends TwoStepsComparison {

    @Override
    void prepareOperands(CodeBuilder builder, ComparisonOperator operator) {
        if (operator.isLessThanOrEqualTo()) {
            builder.dcmpg();
            // NOTE: LT and LE.
        } else {
            builder.dcmpl();
            // NOTE: GT, GE, EQ and NE.
        }
    }
}
