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

import dev.driftlang.bytewright.condition.Condition;
import dev.driftlang.bytewright.flow.exception.FlowAlreadyStartedException;
import dev.driftlang.bytewright.flow.exception.FlowNotStartedException;
import dev.driftlang.bytewright.flow.exception.ThenBranchAlreadyEnteredException;
import dev.driftlang.bytewright.flow.exception.ThenBranchNotEnteredException;
import dev.driftlang.bytewright.scope.ScopeManager;
import dev.driftlang.bytewright.scope.exception.ScopeAlreadyClosedException;

import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;


/**
 * Represents a control flow if-then-else that contains some code to be executed
 * if the condition is true, and some code to be executed otherwise.
 * <p>
 * The 'else' branch is optional, and can be omitted by not calling
 * {@link #elseEntry()}. The 'then' branch, however, is mandatory:
 * {@link #thenEntry(Condition)} must always be called.
 *
 * <h2>Usage</h2>
 * An {@code if (condition) { body }} statement:
 * <pre>{@code
 * try (If ifStatement = new If(scope)) {
 *     ifStatement.start();
 *     ifStatement.thenEntry(condition);
 *
 *     // then's body
 * }
 * }</pre>
 * <p>
 * An {@code if (condition) { body } else { body }} statement:
 * <pre>{@code
 * try (If ifStatement = new If(scope)) {
 *     ifStatement.start();
 *     ifStatement.thenEntry(condition);
 *
 *     // then's body
 *
 *     ifStatement.elseEntry();
 *
 *     // else's body
 * }
 * }</pre>
 *
 * @author Jonathan (GitHub: belicfr)
 */
public final class If extends Flow {

    private final Label elseLabel;

    private boolean hasEnteredThenBranch = false;
    private boolean hasElseBranch = false;


    /**
     * Creates a conditional control flow with a given parent scope.
     *
     * @param parentScope the parent instance of the current scope.
     */
    public If(final ScopeManager.Scope parentScope) {
        super(parentScope);

        CodeBuilder builder = getScope().getBuilder();
        this.elseLabel = builder.newLabel();
    }


    /**
     * Starts the control flow operation. Can only be called once.
     *
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws FlowAlreadyStartedException if this flow has already been
     *                                     started.
     */
    public void start() {
        super.start();
    }

    /**
     * Enters the then branch of the control flow. Can only be called once.
     * This method must be called before the 'else' branch is entered.
     * <p>
     * If the condition is false, this branch is skipped.
     *
     * @param condition the condition to evaluate.
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws ThenBranchAlreadyEnteredException if the then branch has already
     *                                           been entered.
     */
    public void thenEntry(final Condition condition) {
        requireActive();
        requireThenNotEntered();

        hasEnteredThenBranch = true;

        condition.jumpIfFalse(getScope().getBuilder(), elseLabel);
    }

    /**
     * Enters the else branch of the control flow. Can only be called once.
     * This method must be called after the 'then' branch is entered.
     * <p>
     * This method also ends the 'then' branch: the caller does not need to do
     * it themselves.
     *
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws ThenBranchNotEnteredException if the then branch has not been
     *                                       entered yet.
     */
    public void elseEntry() {
        requireActive();
        requireThenEntered();

        hasElseBranch = true;

        CodeBuilder builder = getScope().getBuilder();
        builder.goto_(endLabel);
        builder.labelBinding(elseLabel);
    }


    /**
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws ThenBranchNotEnteredException if the then branch has not been
     *                                       entered yet.
     */
    @Override
    public void close() {
        requireActive();
        requireThenEntered();

        if (!hasElseBranch)
            getScope().getBuilder().labelBinding(elseLabel);

        super.close();
    }


    /**
     * @throws ThenBranchNotEnteredException if the then branch has not been
     *                                       entered yet.
     * @see #hasEnteredThenBranch
     */
    private void requireThenEntered() {
        if (!hasEnteredThenBranch)
            throw new ThenBranchNotEnteredException();
    }

    /**
     * @throws ThenBranchAlreadyEnteredException if the then branch has already
     *                                           been entered.
     * @see #hasEnteredThenBranch
     */
    private void requireThenNotEntered() {
        if (hasEnteredThenBranch)
            throw new ThenBranchAlreadyEnteredException();
    }
}
