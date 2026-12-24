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
import dev.driftlang.bytewright.scope.ScopeManager;
import dev.driftlang.bytewright.scope.exception.ScopeAlreadyClosedException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Label;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.BranchInstruction;
import java.lang.classfile.instruction.LabelTarget;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static java.lang.constant.ConstantDescs.CD_void;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

/**
 * {@link BreakableFlow} is abstract and only meant to be extended by concrete
 * constructs like {@link Loop}/{@link Switch}, so a minimal
 * {@link TestBreakableFlow} subclass (adding no behavior of its own) is used
 * here to exercise its shared logic in isolation, against a real
 * {@link CodeBuilder} the same way {@link FlowTest} does.
 */
class BreakableFlowTest {

    private static final ClassDesc HOST = ClassDesc.of("dev.driftlang.bytewright.flow.GeneratedTestHost");


    @Nested
    class Break {

        @Test
        void beforeStart_throwsFlowNotStartedException() {
            // GIVEN a flow that has not been started
            // WHEN breaking it
            // THEN a FlowNotStartedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                TestBreakableFlow flow = new TestBreakableFlow(manager.scope());

                flow.break_();
            })).isInstanceOf(FlowNotStartedException.class);
        }

        @Test
        void afterClose_throwsScopeAlreadyClosedException() {
            // GIVEN a started flow that has already been closed
            // WHEN breaking it
            // THEN a ScopeAlreadyClosedException is thrown (checked before the
            // started state)
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                TestBreakableFlow flow = new TestBreakableFlow(manager.scope());
                flow.start();
                flow.close();

                flow.break_();
            })).isInstanceOf(ScopeAlreadyClosedException.class);
        }

        @Test
        void jumpsForwardsToEndOfFlow() {
            // GIVEN / WHEN a started flow that is broken, then closed
            MethodModel method = buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (TestBreakableFlow flow = new TestBreakableFlow(manager.scope())) {
                    flow.start();
                    flow.break_();
                }
            });

            // THEN exactly one goto is emitted, and it jumps forwards, to the
            // end of the flow, which is right before the method's return
            List<CodeElement> elements = elementsOf(method);
            List<Integer> gotos = gotoPositions(elements);

            assertThat(gotos).hasSize(1);

            int gotoIndex = gotos.getFirst();
            Label target = ((BranchInstruction) elements.get(gotoIndex)).target();
            int targetIndex = labelPosition(elements, target);

            assertSoftly(softly -> {
                softly.assertThat(targetIndex).isGreaterThan(gotoIndex);
                softly.assertThat(elements.get(targetIndex + 1))
                        .isInstanceOf(ReturnInstruction.class);
            });
        }
    }


    /**
     * Builds a throwaway static {@code test()} method whose body is produced
     * by {@code body}, then returns the resulting method model for inspection.
     */
    private static MethodModel buildMethod(final Consumer<CodeBuilder> body) {
        byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder.withMethodBody(
                "test",
                MethodTypeDesc.of(CD_void),
                ClassFile.ACC_STATIC,
                codeBuilder -> {
                    body.accept(codeBuilder);
                    codeBuilder.return_();
                }));

        return ClassFile.of()
                .parse(bytes)
                .methods()
                .getFirst();
    }

    /**
     * Returns the code elements (instructions and label targets) of
     * {@code method}, in emission order.
     */
    private static List<CodeElement> elementsOf(final MethodModel method) {
        return method.code()
                .orElseThrow()
                .elementList();
    }

    /**
     * Returns the index of the {@link LabelTarget} binding {@code label} in
     * {@code elements}.
     */
    private static int labelPosition(final List<CodeElement> elements, final Label label) {
        return IntStream.range(0, elements.size())
                .filter(i -> elements.get(i) instanceof LabelTarget target
                        && target.label().equals(label))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Returns the indices of the {@code goto} instructions in
     * {@code elements}.
     */
    private static List<Integer> gotoPositions(final List<CodeElement> elements) {
        return IntStream.range(0, elements.size())
                .filter(i -> elements.get(i) instanceof BranchInstruction branch
                        && branch.opcode() == Opcode.GOTO)
                .boxed()
                .toList();
    }


    /**
     * Minimal concrete {@link BreakableFlow}, adding no behavior of its own
     * except making {@link Flow#start()} reachable from the tests.
     */
    private static final class TestBreakableFlow extends BreakableFlow {

        private TestBreakableFlow(final ScopeManager.Scope parentScope) {
            super(parentScope);
        }

        @Override
        protected void start() {
            super.start();
        }
    }
}
