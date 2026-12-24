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
 * Comparison between two floats on the operand stack. As the JVM has no
 * instruction that branches directly on two floats, this class first emits
 * {@code fcmpl} or {@code fcmpg} depending on the operator, which replaces
 * both operands with an integer result (-1, 0, or 1), then branches on that
 * result against zero.
 *
 * @author Jonathan (GitHub: belicfr)
 */
final class FloatComparison extends TwoStepsComparison {

    @Override
    void prepareOperands(CodeBuilder builder, ComparisonOperator operator) {
        if (operator.isLessThanOrEqualTo()) {
            builder.fcmpg();
            // NOTE: LT and LE.
        } else {
            builder.fcmpl();
            // NOTE: GT, GE, EQ and NE.
        }
    }
}
