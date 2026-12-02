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


/**
 * Operator of a comparison between two values.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public enum ComparisonOperator {

    /** Equal to. */
    EQ,

    /** Not equal to. */
    NE,

    /** Less than. */
    LT,

    /** Less than or equal to. */
    LE,

    /** Greater than. */
    GT,

    /** Greater than or equal to. */
    GE
    ;


    /**
     * Returns the logical complement of this operator.
     * <p>
     * The complement is only exact for ordered values: when an operand is
     * {@code NaN}, every ordering comparison is false, so {@code !(a < b)} is
     * true while {@code a >= b} is false. Handling {@code NaN} is therefore
     * the caller's responsibility. {@link #EQ} and {@link #NE} are not
     * affected: they are always exact complements.
     *
     * @return the logical complement of this operator.
     */
    public ComparisonOperator negate() {
        return switch (this) {
            case EQ -> NE;
            case NE -> EQ;

            case LT -> GE;
            case LE -> GT;

            case GT -> LE;
            case GE -> LT;
        };
    }

    /**
     * Returns whether this operator is an equality operator: only {@link #EQ}
     * and {@link #NE} are equality operators.
     *
     * @return {@code true} if this operator is an equality operator,
     *         {@code false} otherwise.
     */
    public boolean isEquality() {
        return this == EQ || this == NE;
    }

    /**
     * Returns whether this operator is a "greater than x" operator: only
     * {@link #GT} and {@link #GE} are "greater than x" operators.
     *
     * @return {@code true} if this operator is a "greater than x" operator,
     *         {@code false} otherwise.
     */
    public boolean isGreaterThanOrEqualTo() {
        return this == GT || this == GE;
    }

    /**
     * Returns whether this operator is a "less than x" operator: only
     * {@link #LT} and {@link #LE} are "less than x" operators.
     *
     * @return {@code true} if this operator is a "less than x" operator,
     *         {@code false} otherwise.
     */
    public boolean isLessThanOrEqualTo() {
        return this == LT || this == LE;
    }
}
