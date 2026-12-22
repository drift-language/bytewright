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
import dev.driftlang.bytewright.flow.exception.NotInLoopBodyException;
import dev.driftlang.bytewright.scope.ScopeManager;
import dev.driftlang.bytewright.scope.exception.ScopeAlreadyClosedException;

import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;


/**
 * Represents a control flow loop that contains some code to be repeated.
 * Being a minimal and shape-agnostic primitive, this class expects its usages
 * to be wrapped with appropriate actions, like a condition evaluation.
 *
 * <h2>Usage</h2>
 * A {@code while (condition) { body }} loop:
 * <pre>{@code
 * try (Loop loop = new Loop(scope)) {
 *     loop.start();
 *     loop.breakUnless(condition);
 *
 *     // body
 * }
 * }</pre>
 * <p>
 * A {@code for (init; condition; update) { body }} loop; the init is emitted
 * before {@link #start()} so it runs once, not on every iteration:
 * <pre>{@code
 * try (Loop loop = new Loop(scope)) {
 *     // init
 *
 *     loop.start();
 *     loop.breakUnless(condition);
 *
 *     // body
 *
 *     loop.continueEntry();
 *
 *     // update
 * }
 * }</pre>
 * <p>
 * A {@code do { body } while (condition)} loop:
 * <pre>{@code
 * try (Loop loop = new Loop(scope)) {
 *     loop.start();
 *
 *     // body
 *
 *     loop.continueEntry();
 *     loop.breakUnless(condition);
 * }
 * }</pre>
 *
 * @author Jonathan (GitHub: belicfr)
 */
public class Loop extends Flow {

    private final Label bodyLabel;
    private final Label continueLabel;

    private boolean inBody = false;


    /**
     * Creates a loop with a given parent scope.
     *
     * @param parentScope the parent instance of the current scope.
     */
    public Loop(final ScopeManager.Scope parentScope) {
        super(parentScope);

        CodeBuilder builder = getScope().getBuilder();
        this.bodyLabel = builder.newLabel();
        this.continueLabel = builder.newLabel();
    }


    /**
     * Starts this loop by binding its body label and marking it as started.
     *
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws FlowAlreadyStartedException if this flow has already been
     *                                     started.
     */
    public void start() {
        getScope().requireNotClosed();

        super.start();
        inBody = true;

        getScope().getBuilder()
                .labelBinding(bodyLabel);
    }

    /**
     * Continues this loop by generating a goto to its {@code continue} point.
     * <p>
     * The {@code continue} point is where the caller calls {@link
     * #continueEntry()}. For stepped loops ({@code for}, {@code foreach},
     * {@code do-while}), call {@link #continueEntry()} right before emitting
     * the update step or the trailing condition, so that continuing still runs
     * it.
     * <p>
     * If {@link #continueEntry()} is never called, the {@code continue} point
     * is bound when the loop closes, just before the jump back to the loop's
     * head; this is the correct place for a plain {@code while} loop.
     *
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     * @throws NotInLoopBodyException if the require statement has been
     *                                reached outside the loop's body, it may
     *                                occur if {@link #continueEntry()} has
     *                                already been called.
     */
    public void continue_() {
        requireActive();
        requireInBody();

        getScope().getBuilder()
                .goto_(continueLabel);
        // NOTE: as this method should be called before 'continueEntry()', the
        //  'goto continueLabel' instruction is defined before the label's
        //  binding; so CodeBuilder marks the label as placeholder/not assigned
        //  yet: the label must be bound before the structure's end!
    }

    /**
     * Exits the loop's body and binds the {@code continue} label. This method
     * marks the end of the loop's body and the start of the 'continue' step.
     * {@link #continue_()} will not be available afterward.
     *
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     */
    public void continueEntry() {
        requireActive();

        inBody = false;
        bindContinueLabel();
    }

    /**
     * Breaks this loop by jumping to its end label if the given
     * {@code condition} is {@code false}. This method is useful for
     * conditional loops (e.g. {@code while}, {@code for}, {@code do-while}).
     * <p>
     * The placement of the call of this method defines when the condition is
     * evaluated: right after {@link #start()} for {@code while} and {@code for}
     * loops, or after {@link #continueEntry()} for {@code do-while} loops.
     *
     * @param condition the condition to evaluate.
     * @throws FlowNotStartedException if this flow has not been started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     */
    public void breakUnless(final Condition condition) {
        requireActive();
        // NOTE: the in body requirement is not applicable here to make do-while
        //  loops work.

        condition.jumpIfFalse(
                getScope().getBuilder(),
                endLabel);
    }

    /**
     * Binds {@link #continueLabel} using the scope's {@link CodeBuilder}
     * instance.
     *
     * @see #continueLabel
     */
    private void bindContinueLabel() {
        getScope().getBuilder()
                .labelBinding(continueLabel);
    }


    /**
     * @throws NotInLoopBodyException if the require statement has been
     *                                reached outside the loop's body, it may
     *                                occur if {@link #continueEntry()} has
     *                                already been called.
     * @see #inBody
     */
    private void requireInBody() {
        if (!inBody)
            throw new NotInLoopBodyException("'continue'");
    }


    /**
     * Binds {@link #continueLabel} if in the body context ({@link #inBody} ==
     * {@code true}); then emits a goto using {@link #bodyLabel} and finishes
     * with the flow's closing behavior.
     *
     * @throws FlowNotStartedException if the flow operation has not been
     *                                 started yet.
     * @throws ScopeAlreadyClosedException if this flow's scope is already
     *                                     closed.
     */
    @Override
    public void close() {
        requireActive();

        if (inBody) {
            bindContinueLabel();
            // NOTE: 'inBody' still true means 'continueEntry()' was never
            //  called, so the continue label is not bound yet. The body ends
            //  here (plain 'while' loop): bind it now, right before the back
            //  edge, so that a 'continue_()' lands at the end of the body and
            //  goes straight back to the loop's head. Otherwise,
            //  'continueEntry()' already bound it and binding it twice would
            //  fail.
        }

        getScope().getBuilder()
                .goto_(bodyLabel);

        super.close();
    }
}
