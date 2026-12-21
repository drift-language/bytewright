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
import java.lang.classfile.Label;
import java.lang.classfile.Opcode;


/**
 * Comparison between two values, ending in a conditional jump to a target
 * label.
 * <p>
 * This class fixes the order of emission: it prepares the operands, then emits
 * the branch. The steps that depend on the operand kind are delegated to
 * subclasses through {@link #prepareOperands} and {@link #branchOpcode}. These
 * two must agree: after {@code prepareOperands}, the stack must hold exactly
 * what the opcode returned by {@code branchOpcode} consumes.
 *
 * @author Jonathan (GitHub: belicfr)
 */
sealed abstract class Comparison
        permits OneStepComparison, TwoStepsComparison {

    /**
     * Emits the branch opcode to jump to {@code targetLabel} using the provided
     * {@code operator} if {@code when} is true, otherwise its negation.
     *
     * @param builder the instance of {@link CodeBuilder} to use to write
     *                the instructions.
     * @param operator the comparison operator to use or negate.
     * @param targetLabel the label to jump to.
     * @param when the result for which to jump.
     */
    final void jump(
            final CodeBuilder builder,
            final ComparisonOperator operator,
            final Label targetLabel,
            final boolean when) {

        prepareOperands(builder, operator);

        builder.branch(branchOpcode(
                when ? operator : operator.negate()),
                targetLabel);
    }

    /**
     * Prepares the operand stack so that it holds exactly what the branch
     * opcode consumes, emitting any instruction needed to do so.
     *
     * @param builder the instance of {@link CodeBuilder} to use to write
     *                the instructions.
     * @param operator the comparison operator, which an implementation may use
     *                 to choose its instruction.
     */
    abstract void prepareOperands(final CodeBuilder builder, final ComparisonOperator operator);

    /**
     * Returns the conditional branch opcode that jumps when the operands left
     * on the stack by {@link #prepareOperands(CodeBuilder, ComparisonOperator)}
     * satisfy the given {@code operator}.
     *
     * @param operator the comparison operator the branch must test.
     * @return the conditional branch opcode for {@code operator}.
     */
    abstract Opcode branchOpcode(final ComparisonOperator operator);
}
