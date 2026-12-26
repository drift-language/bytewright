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

import dev.driftlang.bytewright.core.JvmType;
import dev.driftlang.bytewright.core.Value;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Opcode;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static java.lang.constant.ConstantDescs.CD_Object;
import static java.lang.constant.ConstantDescs.CD_boolean;
import static java.lang.constant.ConstantDescs.CD_int;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The {@link Condition#toValue()} bridge is verified by running real
 * generated methods, as only the JVM verifier can confirm that both paths
 * reach the join point with a single {@code int} on the stack.
 */
class ConditionTest {

    private static final ClassDesc HOST = ClassDesc.of("dev.driftlang.bytewright.condition.GeneratedBridgeHost");

    /** The condition {@code x > 5}, with {@code x} in slot 0. */
    private static final Condition GREATER_THAN_FIVE = (builder, target, when) -> builder
            .iload(0)
            .iconst_5()
            .branch(when ? Opcode.IF_ICMPGT : Opcode.IF_ICMPLE, target);


    @Nested
    class ToValue {

        @Test
        void hasBooleanType() {
            // GIVEN
            final Condition condition = GREATER_THAN_FIVE;

            // WHEN
            final Value value = condition.toValue();

            // THEN
            assertThat(value.type()).isEqualTo(JvmType.BOOLEAN);
        }

        @Test
        void emitsNothingUntilEmitIsCalled() {
            // GIVEN
            final List<Boolean> calls = new ArrayList<>();
            final Condition recording = (builder, target, when) -> {
                calls.add(when);
                builder.iconst_1().branch(Opcode.IFNE, target);
            };

            // WHEN
            recording.toValue();

            // THEN
            assertThat(calls).isEmpty();
        }

        @Test
        void jumpsWhenConditionIsFalse() throws Exception {
            // GIVEN
            final List<Boolean> calls = new ArrayList<>();
            final Condition recording = (builder, target, when) -> {
                calls.add(when);
                builder.iconst_1().branch(when ? Opcode.IFNE : Opcode.IFEQ, target);
            };

            // WHEN
            compile(recording.toValue());

            // THEN
            assertThat(calls).containsExactly(false);
        }

        @ParameterizedTest
        @CsvSource({
                "5, false",
                "6, true",
                "-100, false",
                "2147483647, true",
        })
        void pushesTrueOnlyWhenConditionHolds(final int x, final boolean expected) throws Throwable {
            // GIVEN
            final MethodHandle method = compile(GREATER_THAN_FIVE.toValue());

            // WHEN
            final boolean result = (boolean) method.invokeExact(x);

            // THEN
            assertThat(result).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
                "5, false",
                "6, true",
        })
        void canBeEmittedTwice(final int x, final boolean expected) throws Throwable {
            // GIVEN
            final Value value = GREATER_THAN_FIVE.toValue();
            final MethodHandle method = compile(builder -> {
                value.emit(builder);
                value.emit(builder);
                builder.iand();
            });

            // WHEN
            final boolean result = (boolean) method.invokeExact(x);

            // THEN
            assertThat(result).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource({
                "0, true",
                "7, false",
                "9, true",
        })
        void canBeCombinedWithOtherValues(final int x, final boolean expected) throws Throwable {
            // GIVEN
            // (x > 5) == (x == 9), computed on the two pushed 0/1 values
            final Condition isNine = (builder, target, when) -> builder
                    .iload(0)
                    .loadConstant(Integer.valueOf(9))
                    .branch(when ? Opcode.IF_ICMPEQ : Opcode.IF_ICMPNE, target);
            final MethodHandle method = compile(builder -> {
                GREATER_THAN_FIVE.toValue().emit(builder);
                isNine.toValue().emit(builder);
                builder.ixor().iconst_1().ixor();
            });

            // WHEN
            final boolean result = (boolean) method.invokeExact(x);

            // THEN
            assertThat(result).isEqualTo(expected);
        }
    }

    private static MethodHandle compile(final Value value) throws Exception {
        return compile(value::emit);
    }

    /**
     * Generates and loads a {@code boolean test(int x)} method that emits
     * {@code body} then returns the {@code int} left on the stack.
     */
    private static MethodHandle compile(final Consumer<CodeBuilder> body) throws Exception {
        byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder
                .withSuperclass(CD_Object)
                .withMethodBody(
                        "test",
                        MethodTypeDesc.of(CD_boolean, CD_int),
                        ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        codeBuilder -> {
                            body.accept(codeBuilder);
                            codeBuilder.ireturn();
                        }));

        MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClass(bytes, true);

        return lookup.findStatic(
                lookup.lookupClass(),
                "test",
                MethodType.methodType(boolean.class, int.class));
    }
}
