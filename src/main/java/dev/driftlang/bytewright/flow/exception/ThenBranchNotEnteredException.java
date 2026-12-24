/*******************************************************************************
 * Drift Programming Language
 * Bytewright Library
 *
 * Copyright (c) 2026. Jonathan (GitHub: belicfr)
 *
 * This source code is licensed under the Apache 2.0 License.
 * See the LICENSE file in the root directory for details.
 ******************************************************************************/

package dev.driftlang.bytewright.flow.exception;

import dev.driftlang.bytewright.exception.BytewrightException;


/**
 * Thrown when the 'then' branch has not been entered before the call of the
 * else branch or the closing of the flow.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class ThenBranchNotEnteredException extends BytewrightException {

    /**
     * Creates the exception for a missing 'then' branch.
     */
    public ThenBranchNotEnteredException() {
        super("The 'then' branch must be entered. 'thenEntry()' must be " +
              "called before 'elseEntry()' and 'close()'.");
    }
}
