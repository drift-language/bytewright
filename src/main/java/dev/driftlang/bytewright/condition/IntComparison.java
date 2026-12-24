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
 * Comparison between two values that the JVM handles as {@code int} on the
 * operand stack.
 * <p>
 * The JVM branches directly with the {@code if_icmp<cond>} instructions, so no
 * preliminary compare instruction is emitted. This covers {@code int}, but also
 * {@code boolean}, {@code byte}, {@code char}, {@code short}, which the JVM
 * represents as integers on the operand stack.
 *
 * @author Jonathan (GitHub: belicfr)
 */
final class IntComparison extends OneStepComparison {

    @Override
    Opcode branchOpcode(final ComparisonOperator operator) {
        return switch (operator) {
            case EQ -> Opcode.IF_ICMPEQ;
            case NE -> Opcode.IF_ICMPNE;

            case GT -> Opcode.IF_ICMPGT;
            case GE -> Opcode.IF_ICMPGE;

            case LT -> Opcode.IF_ICMPLT;
            case LE -> Opcode.IF_ICMPLE;
        };
    }
}
