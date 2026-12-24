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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReferenceComparisonTest {

    // NOTE: Conditions.compare rejects ordering operators before creating a
    //  ReferenceComparison, so its own guard is only reachable directly.
    @ParameterizedTest
    @EnumSource(value = ComparisonOperator.class, names = {"LT", "LE", "GT", "GE"})
    void branchOpcode_orderingOperator_throwsUnsupportedComparisonOnReferenceException(
            final ComparisonOperator operator) {

        // GIVEN
        ReferenceComparison comparison = new ReferenceComparison();

        // WHEN / THEN
        assertThatThrownBy(() -> comparison.branchOpcode(operator))
                .isInstanceOf(UnsupportedComparisonOnReferenceException.class)
                .hasMessage("a reference only supports EQ and NE operators.");
    }
}
