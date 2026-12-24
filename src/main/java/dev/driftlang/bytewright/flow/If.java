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
import org.jspecify.annotations.Nullable;

import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;

import static java.util.Objects.requireNonNull;


/**
 * Represents a control flow if-then-else that contains some code to be executed
 * if the condition is true, and some code to be executed otherwise.
 * <p>
 * The 'else' branch is optional, and can be omitted by not calling
 * {@link #elseEntry()}. The 'then' branch, however, is mandatory:
 * {@link #thenEntry(Condition)} must always be called.
 * <p>
 * Each branch has its own scope, returned when the branch is entered. A local
 * declared in a branch is not visible in the other one, and a construct nested
 * in a branch must be created from that branch's scope. Entering the 'else'
 * branch ends the 'then' branch: its scope is closed and must not be used
 * afterward.
 *
 * <h2>Usage</h2>
 * An {@code if (condition) { body }} statement, with a local of the 'then'
 * branch:
 * <pre>{@code
 * try (If ifStatement = new If(scope)) {
 *     ifStatement.start();
 *     Scope thenScope = ifStatement.thenEntry(condition);
 *
 *     Local count = thenScope.declare("count", JvmType.INT);
 *     // then's body, using count
 * }
 * }</pre>
 * <p>
 * An {@code if (condition) { body } else { body }} statement; each branch can
 * declare its own local, even with the same name:
 * <pre>{@code
 * try (If ifStatement = new If(scope)) {
 *     ifStatement.start();
 *     Scope thenScope = ifStatement.thenEntry(condition);
 *
 *     Local result = thenScope.declare("result", JvmType.INT);
 *     // then's body, using result
 *
 *     Scope elseScope = ifStatement.elseEntry();
 *
 *     Local otherResult = elseScope.declare("result", JvmType.INT);
 *     // else's body, using otherResult
 * }
 * }</pre>
 * <p>
 * An {@code if (a) { ... } else if (b) { ... }} chain: the second {@code if}
 * is created from the 'else' branch's scope of the first one:
 * <pre>{@code
 * try (If first = new If(scope)) {
 *     first.start();
 *     first.thenEntry(a);
 *
 *     // first's then body
 *
 *     Scope elseScope = first.elseEntry();
 *
 *     try (If second = new If(elseScope)) {
 *         second.start();
 *         second.thenEntry(b);
 *
 *         // second's then body
 *     }
 * }
 * }</pre>
 *
 * @author Jonathan (GitHub: belicfr)
 */
public final class If extends Flow {

    private final Label elseLabel;

    private ScopeManager.@Nullable Scope thenScope = null;
    private ScopeManager.@Nullable Scope elseScope = null;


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
     * @return the scope of the 'then' branch.
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws ThenBranchAlreadyEnteredException if the then branch has already
     *                                           been entered.
     */
    public ScopeManager.Scope thenEntry(final Condition condition) {
        requireActive();
        requireThenNotEntered();

        condition.jumpIfFalse(getScope().getBuilder(), elseLabel);

        return thenScope = getScope().scope();
        // NOTE: the 'then' branch body is entered with its own scope.
    }

    /**
     * Enters the else branch of the control flow. Can only be called once.
     * This method must be called after the 'then' branch is entered.
     * <p>
     * This method also ends the 'then' branch: the caller does not need to do
     * it themselves.
     *
     * @return the scope of the 'else' branch.
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws ThenBranchNotEnteredException if the then branch has not been
     *                                       entered yet.
     */
    public ScopeManager.Scope elseEntry() {
        requireActive();
        requireThenEntered();
        requireNonNull(thenScope);  // for null safety check

        thenScope.close();
        // NOTE: the 'else' branch is entered, the 'then' branch is ended.

        CodeBuilder builder = getScope().getBuilder();
        builder.goto_(endLabel);
        builder.labelBinding(elseLabel);

        return elseScope = getScope().scope();
        // NOTE: the 'else' branch body is entered with its own scope.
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
        requireNonNull(thenScope);  // for null safety check

        if (elseScope != null) {
            elseScope.close();
        } else {
            thenScope.close();

            getScope().getBuilder()
                    .labelBinding(elseLabel);
        }

        super.close();
    }


    /**
     * @throws ThenBranchNotEnteredException if the then branch has not been
     *                                       entered yet.
     * @see #thenScope
     */
    private void requireThenEntered() {
        if (thenScope == null)
            throw new ThenBranchNotEnteredException();
    }

    /**
     * @throws ThenBranchAlreadyEnteredException if the then branch has already
     *                                           been entered.
     * @see #thenScope
     */
    private void requireThenNotEntered() {
        if (thenScope != null)
            throw new ThenBranchAlreadyEnteredException();
    }
}
