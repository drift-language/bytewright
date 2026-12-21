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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

class ComparisonOperatorTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "EQ, NE",
            "NE, EQ",
            "LT, GE",
            "LE, GT",
            "GT, LE",
            "GE, LT"
    })
    void negate_returnsOppositeOperator(
            final ComparisonOperator operator,
            final ComparisonOperator expected) {

        // WHEN
        ComparisonOperator negated = operator.negate();

        // THEN
        assertThat(negated).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: equality={1}, greater={2}, less={3}")
    @CsvSource({
            "EQ, true,  false, false",
            "NE, true,  false, false",
            "LT, false, false, true",
            "LE, false, false, true",
            "GT, false, true,  false",
            "GE, false, true,  false"
    })
    void belongsToExactlyOneFamily(
            final ComparisonOperator operator,
            final boolean equality,
            final boolean greater,
            final boolean less) {

        // WHEN
        boolean isEquality = operator.isEquality();
        boolean isGreater = operator.isGreaterThanOrEqualTo();
        boolean isLess = operator.isLessThanOrEqualTo();

        // THEN
        assertSoftly(softly -> {
            softly.assertThat(isEquality).isEqualTo(equality);
            softly.assertThat(isGreater).isEqualTo(greater);
            softly.assertThat(isLess).isEqualTo(less);
        });
    }
}
