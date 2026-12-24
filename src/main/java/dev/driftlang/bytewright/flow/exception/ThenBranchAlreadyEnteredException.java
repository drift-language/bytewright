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
 * Thrown when the 'then' branch has already been entered.
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class ThenBranchAlreadyEnteredException extends BytewrightException {

    /**
     * Creates the exception for an already entered 'then' branch.
     */
    public ThenBranchAlreadyEnteredException() {
        super("The 'then' branch has already been entered. 'thenEntry()' can " +
              "only be called once.");
    }
}
