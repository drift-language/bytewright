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
import dev.driftlang.bytewright.condition.Conditions;
import dev.driftlang.bytewright.core.JvmType;
import dev.driftlang.bytewright.core.Value;
import dev.driftlang.bytewright.flow.exception.FlowAlreadyStartedException;
import dev.driftlang.bytewright.flow.exception.FlowNotStartedException;
import dev.driftlang.bytewright.flow.exception.ThenBranchAlreadyEnteredException;
import dev.driftlang.bytewright.flow.exception.ThenBranchNotEnteredException;
import dev.driftlang.bytewright.scope.ScopeManager;
import dev.driftlang.bytewright.scope.exception.ScopeAlreadyClosedException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Label;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.BranchInstruction;
import java.lang.classfile.instruction.LabelTarget;
import java.lang.classfile.instruction.NopInstruction;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static java.lang.constant.ConstantDescs.CD_Object;
import static java.lang.constant.ConstantDescs.CD_int;
import static java.lang.constant.ConstantDescs.CD_void;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

/**
 * {@link If} can only be exercised against a real {@link CodeBuilder} (labels
 * and jumps are stateful and tied to an actual method body being built), so
 * every test here drives it through a throwaway method generated with
 * {@link ClassFile}.
 */
class IfTest {

    private static final ClassDesc HOST = ClassDesc.of("dev.driftlang.bytewright.flow.GeneratedTestHost");


    @Nested
    class Constructor {

        @Test
        void createsChildScopeOfParent() {
            // GIVEN
            final ScopeManager.Scope[] parent = new ScopeManager.Scope[1];
            final If[] flow = new If[1];

            // WHEN
            buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                parent[0] = manager.scope();
                flow[0] = new If(parent[0]);
            });

            // THEN
            assertSoftly(softly -> {
                softly.assertThat(flow[0].getScope().hasParent()).isTrue();
                softly.assertThat(flow[0].getScope().getParent()).isSameAs(parent[0]);
            });
        }
    }


    @Nested
    class Start {

        @Test
        void marksAsStarted() {
            // GIVEN
            final If[] flow = new If[1];

            // WHEN
            buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                flow[0] = new If(manager.scope());
                flow[0].start();
            });

            // THEN
            assertThat(flow[0].isStarted()).isTrue();
        }

        @Test
        void calledTwice_throwsFlowAlreadyStartedException() {
            // GIVEN an if that has already been started
            // WHEN starting it a second time
            // THEN a FlowAlreadyStartedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();

                flow.start();
            })).isInstanceOf(FlowAlreadyStartedException.class);
        }

        @Test
        void afterClose_throwsScopeAlreadyClosedException() {
            // GIVEN an if that has already been closed
            // WHEN starting it again
            // THEN a ScopeAlreadyClosedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.close();

                flow.start();
            })).isInstanceOf(ScopeAlreadyClosedException.class);
        }
    }


    @Nested
    class ThenEntry {

        @Test
        void beforeStart_throwsFlowNotStartedException() {
            // GIVEN an if that has not been started
            // WHEN entering its then branch
            // THEN a FlowNotStartedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());

                flow.thenEntry(constant(true));
            })).isInstanceOf(FlowNotStartedException.class);
        }

        @Test
        void afterClose_throwsScopeAlreadyClosedException() {
            // GIVEN an if that has already been closed
            // WHEN entering its then branch
            // THEN a ScopeAlreadyClosedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.close();

                flow.thenEntry(constant(true));
            })).isInstanceOf(ScopeAlreadyClosedException.class);
        }

        @Test
        void calledTwice_throwsThenBranchAlreadyEnteredException() {
            // GIVEN an if whose then branch has already been entered
            // WHEN entering it a second time
            // THEN a ThenBranchAlreadyEnteredException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));

                flow.thenEntry(constant(true));
            })).isInstanceOf(ThenBranchAlreadyEnteredException.class);
        }

        @Test
        void afterElseEntry_throwsThenBranchAlreadyEnteredException() {
            // GIVEN an if whose else branch has already been entered
            // WHEN entering its then branch again
            // THEN a ThenBranchAlreadyEnteredException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.elseEntry();

                flow.thenEntry(constant(true));
            })).isInstanceOf(ThenBranchAlreadyEnteredException.class);
        }

        @Test
        void asksConditionToJumpWhenFalse() {
            // GIVEN a condition recording the 'when' it is asked to jump on
            final Boolean[] when = new Boolean[1];
            final Condition recording = (builder, target, w) -> when[0] = w;

            // WHEN entering the then branch with that condition
            buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();

                flow.thenEntry(recording);
                flow.close();
            });

            // THEN the condition is asked to jump when it is false
            assertThat(when[0]).isFalse();
        }
    }


    @Nested
    class ElseEntry {

        @Test
        void beforeStart_throwsFlowNotStartedException() {
            // GIVEN an if that has not been started
            // WHEN entering its else branch
            // THEN a FlowNotStartedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());

                flow.elseEntry();
            })).isInstanceOf(FlowNotStartedException.class);
        }

        @Test
        void afterClose_throwsScopeAlreadyClosedException() {
            // GIVEN an if that has already been closed
            // WHEN entering its else branch
            // THEN a ScopeAlreadyClosedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.close();

                flow.elseEntry();
            })).isInstanceOf(ScopeAlreadyClosedException.class);
        }

        @Test
        void withoutThenEntry_throwsThenBranchNotEnteredException() {
            // GIVEN a started if whose then branch has not been entered
            // WHEN entering its else branch
            // THEN a ThenBranchNotEnteredException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();

                flow.elseEntry();
            })).isInstanceOf(ThenBranchNotEnteredException.class);
        }

        @Test
        void calledTwice_throwsIllegalArgumentException() {
            // GIVEN an if whose else branch has already been entered
            // WHEN entering it a second time
            // THEN the classfile API rejects the second label binding eagerly
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.elseEntry();

                flow.elseEntry();
            })).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void emitsGotoThenBindsElseLabel() {
            // GIVEN / WHEN an if-else whose branches are each a single nop
            MethodModel method = buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(constant(true));
                    builder.nop();

                    flow.elseEntry();
                    builder.nop();
                }
            });

            // THEN the goto that ends the then branch comes right before the
            // label that the condition jumps to when false
            List<CodeElement> elements = elementsOf(method);
            Map<Label, Integer> labels = labelPositions(elements);

            int conditionalBranch = conditionalBranchPositions(elements).getFirst();
            int gotoIndex = gotoPositions(elements).getFirst();
            Label elseTarget = ((BranchInstruction) elements.get(conditionalBranch)).target();

            assertSoftly(softly -> {
                softly.assertThat(elements.get(gotoIndex - 1))
                        .isInstanceOf(NopInstruction.class);
                softly.assertThat(labels.get(elseTarget)).isEqualTo(gotoIndex + 1);
            });
        }
    }


    @Nested
    class Close {

        @Test
        void withoutStart_throwsFlowNotStartedException() {
            // GIVEN an if that has never been started
            // WHEN closing it
            // THEN a FlowNotStartedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());

                flow.close();
            })).isInstanceOf(FlowNotStartedException.class);
        }

        @Test
        void withoutThenEntry_throwsThenBranchNotEnteredException() {
            // GIVEN a started if whose then branch has not been entered
            // WHEN closing it
            // THEN a ThenBranchNotEnteredException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();

                flow.close();
            })).isInstanceOf(ThenBranchNotEnteredException.class);
        }

        @Test
        void calledTwice_throwsScopeAlreadyClosedException() {
            // GIVEN an if that has already been closed
            // WHEN closing it a second time
            // THEN a ScopeAlreadyClosedException is thrown
            assertThatThrownBy(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                If flow = new If(manager.scope());
                flow.start();
                flow.thenEntry(constant(true));
                flow.close();

                flow.close();
            })).isInstanceOf(ScopeAlreadyClosedException.class);
        }

        @Test
        void closesUnderlyingScope() {
            // GIVEN
            final If[] flow = new If[1];

            // WHEN
            buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);
                flow[0] = new If(manager.scope());
                flow[0].start();
                flow[0].thenEntry(constant(true));

                flow[0].close();
            });

            // THEN
            assertThat(flow[0].getScope().isClosed()).isTrue();
        }

        @Test
        void withoutElse_bindsElseLabelAtEnd_andEmitsNoGoto() {
            // GIVEN / WHEN an if without else whose then branch is a single nop
            MethodModel method = buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(constant(true));
                    builder.nop();
                }
            });

            // THEN no goto is emitted, and the false condition jumps past the
            // then branch, to the end of the if
            List<CodeElement> elements = elementsOf(method);
            Map<Label, Integer> labels = labelPositions(elements);

            int conditionalBranch = conditionalBranchPositions(elements).getFirst();
            Label target = ((BranchInstruction) elements.get(conditionalBranch)).target();
            int targetIndex = Objects.requireNonNull(labels.get(target));

            assertSoftly(softly -> {
                softly.assertThat(gotoPositions(elements)).isEmpty();
                softly.assertThat(elements.get(targetIndex - 1))
                        .isInstanceOf(NopInstruction.class);
                softly.assertThat(elements.get(targetIndex + 1))
                        .isInstanceOf(ReturnInstruction.class);
            });
        }

        @Test
        void withElse_bindsEndLabelAfterElseBranch() {
            // GIVEN / WHEN an if-else whose branches are each a single nop
            MethodModel method = buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(constant(true));
                    builder.nop();

                    flow.elseEntry();
                    builder.nop();
                }
            });

            // THEN exactly one goto is emitted, and it jumps forwards past the
            // else branch, to the end of the if
            List<CodeElement> elements = elementsOf(method);
            Map<Label, Integer> labels = labelPositions(elements);
            List<Integer> gotos = gotoPositions(elements);

            assertThat(gotos).hasSize(1);

            int gotoIndex = gotos.getFirst();
            Label target = ((BranchInstruction) elements.get(gotoIndex)).target();
            int targetIndex = Objects.requireNonNull(labels.get(target));

            assertSoftly(softly -> {
                softly.assertThat(targetIndex).isGreaterThan(gotoIndex + 1);
                softly.assertThat(elements.get(targetIndex - 1))
                        .isInstanceOf(NopInstruction.class);
                softly.assertThat(elements.get(targetIndex + 1))
                        .isInstanceOf(ReturnInstruction.class);
            });
        }
    }


    @Nested
    class FullLifecycle {

        @Test
        void ifWithoutElse_doesNotThrow() {
            // GIVEN / WHEN / THEN an if without else taken through its whole
            // lifecycle builds valid bytecode without throwing
            assertThatCode(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(constant(true));
                    builder.nop();
                }
            })).doesNotThrowAnyException();
        }

        @Test
        void ifElse_doesNotThrow() {
            // GIVEN / WHEN / THEN an if-else taken through its whole lifecycle
            // builds valid bytecode without throwing
            assertThatCode(() -> buildMethod(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(constant(false));
                    builder.nop();

                    flow.elseEntry();
                    builder.nop();
                }
            })).doesNotThrowAnyException();
        }
    }


    /**
     * Runs the generated bytecode, so the JVM verifier checks it at load
     * time and the tests can assert which branch actually executed. Every
     * method is {@code int test(int x)}; branches write their result in the
     * local slot 1 (initially 0), which the method returns.
     */
    @Nested
    class Execution {

        @ParameterizedTest
        @CsvSource({"5, 1", "1, 1", "0, 0", "-5, 0"})
        void ifWithoutElse_runsThenOnlyWhenConditionHolds(
                final int x,
                final int expected) throws Throwable {

            // GIVEN `if (x > 0) { result = 1 }`
            MethodHandle method = compile(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(greaterThan(0));
                    assign(builder, 1);
                }
            });

            // WHEN / THEN
            assertThat((int) method.invokeExact(x)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"5, 1", "1, 1", "0, 2", "-5, 2"})
        void ifElse_runsExactlyOneBranch(
                final int x,
                final int expected) throws Throwable {

            // GIVEN `if (x > 0) { result = 1 } else { result = 2 }`
            MethodHandle method = compile(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If flow = new If(manager.scope())) {
                    flow.start();
                    flow.thenEntry(greaterThan(0));
                    assign(builder, 1);

                    flow.elseEntry();
                    assign(builder, 2);
                }
            });

            // WHEN / THEN
            assertThat((int) method.invokeExact(x)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"20, 2", "5, 1", "-1, 3"})
        void ifNestedInThenBranch_runsInnerOnlyWhenOuterHolds(
                final int x,
                final int expected) throws Throwable {

            // GIVEN `if (x > 0) { if (x > 10) { r = 2 } else { r = 1 } }
            // else { r = 3 }`
            MethodHandle method = compile(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If outer = new If(manager.scope())) {
                    outer.start();
                    outer.thenEntry(greaterThan(0));

                    try (If inner = new If(outer.getScope())) {
                        inner.start();
                        inner.thenEntry(greaterThan(10));
                        assign(builder, 2);

                        inner.elseEntry();
                        assign(builder, 1);
                    }

                    outer.elseEntry();
                    assign(builder, 3);
                }
            });

            // WHEN / THEN
            assertThat((int) method.invokeExact(x)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"20, 3", "5, 2", "-5, 1", "-20, 0"})
        void elseIfChain_runsFirstMatchingBranchOnly(
                final int x,
                final int expected) throws Throwable {

            // GIVEN `if (x > 10) { r = 3 } else { if (x > 0) { r = 2 } else {
            // if (x > -10) { r = 1 } } }`: the innermost if has no else, so
            // its labels all end up bound at the same position as the outer
            // ones
            MethodHandle method = compile(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If first = new If(manager.scope())) {
                    first.start();
                    first.thenEntry(greaterThan(10));
                    assign(builder, 3);

                    first.elseEntry();

                    try (If second = new If(first.getScope())) {
                        second.start();
                        second.thenEntry(greaterThan(0));
                        assign(builder, 2);

                        second.elseEntry();

                        try (If third = new If(second.getScope())) {
                            third.start();
                            third.thenEntry(greaterThan(-10));
                            assign(builder, 1);
                        }
                    }
                }
            });

            // WHEN / THEN
            assertThat((int) method.invokeExact(x)).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({"20, 3", "11, 3", "10, 2", "5, 2", "1, 2", "0, 1", "-20, 1"})
        void elseIfChainEndingWithElse_runsExactlyOneBranch(
                final int x,
                final int expected) throws Throwable {

            // GIVEN `if (x > 10) { r = 3 } else if (x > 0) { r = 2 } else
            // { r = 1 }`: every if of the chain has an else
            MethodHandle method = compile(builder -> {
                ScopeManager manager = new ScopeManager(builder);

                try (If first = new If(manager.scope())) {
                    first.start();
                    first.thenEntry(greaterThan(10));
                    assign(builder, 3);

                    first.elseEntry();

                    try (If second = new If(first.getScope())) {
                        second.start();
                        second.thenEntry(greaterThan(0));
                        assign(builder, 2);

                        second.elseEntry();
                        assign(builder, 1);
                    }
                }
            });

            // WHEN / THEN
            assertThat((int) method.invokeExact(x)).isEqualTo(expected);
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
     * Generates and loads an {@code int test(int x)} method: the local slot 1
     * starts at 0, {@code body} runs, then slot 1 is returned.
     */
    private static MethodHandle compile(final Consumer<CodeBuilder> body) throws Exception {
        byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder
                .withSuperclass(CD_Object)
                .withMethodBody(
                        "test",
                        MethodTypeDesc.of(CD_int, CD_int),
                        ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        codeBuilder -> {
                            codeBuilder.iconst_0().istore(1);
                            body.accept(codeBuilder);
                            codeBuilder.iload(1).ireturn();
                        }));

        MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClass(bytes, true);

        return lookup.findStatic(
                lookup.lookupClass(),
                "test",
                MethodType.methodType(int.class, int.class));
    }

    /** Emits {@code result = value}, with the result in the local slot 1. */
    private static void assign(final CodeBuilder builder, final int value) {
        builder.loadConstant(Integer.valueOf(value)).istore(1);
    }

    /** Returns the condition {@code x > threshold}, with {@code x} in slot 0. */
    private static Condition greaterThan(final int threshold) {
        return Conditions.isGreaterThan(
                intValue(builder -> builder.iload(0)),
                intValue(builder -> builder.loadConstant(Integer.valueOf(threshold))));
    }

    /** Returns an {@code int} {@link Value} emitted by {@code emit}. */
    private static Value intValue(final Consumer<CodeBuilder> emit) {
        return new Value() {

            @Override
            public JvmType type() {
                return JvmType.INT;
            }

            @Override
            public void emit(final CodeBuilder builder) {
                emit.accept(builder);
            }
        };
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
     * Maps each label bound in {@code elements} to the index of its
     * {@link LabelTarget}.
     */
    private static Map<Label, Integer> labelPositions(final List<CodeElement> elements) {
        Map<Label, Integer> positions = new HashMap<>();

        for (int i = 0; i < elements.size(); i++)
            if (elements.get(i) instanceof LabelTarget target)
                positions.put(target.label(), i);

        return positions;
    }

    /**
     * A stack-neutral condition that always evaluates to {@code value}: it
     * pushes the constant then consumes it with {@code ifne}/{@code ifeq}.
     */
    private static Condition constant(final boolean value) {
        return (builder, target, when) -> {
            if (value)
                builder.iconst_1();
            else
                builder.iconst_0();

            if (when)
                builder.ifne(target);
            else
                builder.ifeq(target);
        };
    }

    /**
     * Returns the indices of the conditional branch instructions (every
     * branch except {@code goto}) in {@code elements}.
     */
    private static List<Integer> conditionalBranchPositions(final List<CodeElement> elements) {
        return IntStream.range(0, elements.size())
                .filter(i -> elements.get(i) instanceof BranchInstruction branch
                        && branch.opcode() != Opcode.GOTO)
                .boxed()
                .toList();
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
}
