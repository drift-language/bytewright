/*******************************************************************************
 * Drift Programming Language
 * Bytewright Library
 *
 * Copyright (c) 2026. Jonathan (GitHub: belicfr)
 *
 * This source code is licensed under the Apache 2.0 License.
 * See the LICENSE file in the root directory for details.
 ******************************************************************************/

package dev.driftlang.bytewright.flow;

import dev.driftlang.bytewright.flow.exception.FlowNotStartedException;
import dev.driftlang.bytewright.scope.ScopeManager.Scope;
import dev.driftlang.bytewright.scope.exception.ScopeAlreadyClosedException;


/**
 * Base class for flows that can be broken: leaving such a flow early, from
 * anywhere inside it, transfers execution to the first instruction after the
 * flow.
 *
 * @see Flow
 * @author Jonathan (GitHub: belicfr)
 */
public abstract class BreakableFlow extends Flow {

    /**
     * Creates a flow that implements 'break', with a given parent scope.
     *
     * @param parentScope the parent instance of the current {@link Scope}.
     */
    protected BreakableFlow(final Scope parentScope) {
        super(parentScope);
    }


    /**
     * Breaks this flow by generating a goto to its end label.
     *
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     */
    public void break_() {
        requireActive();

        getScope().getBuilder()
                .goto_(endLabel);
    }
}
