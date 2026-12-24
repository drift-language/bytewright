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

import dev.driftlang.bytewright.condition.exception.UnexpectedValueKindException;
import dev.driftlang.bytewright.condition.exception.UnsupportedComparisonOnReferenceException;
import dev.driftlang.bytewright.condition.exception.UnsupportedVoidAsValueException;
import dev.driftlang.bytewright.core.JvmType;
import dev.driftlang.bytewright.core.Value;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.lang.classfile.Opcode;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static dev.driftlang.bytewright.condition.Conditions.and;
import static dev.driftlang.bytewright.condition.Conditions.compare;
import static dev.driftlang.bytewright.condition.Conditions.isNull;
import static dev.driftlang.bytewright.condition.Conditions.isTrue;
import static dev.driftlang.bytewright.condition.Conditions.not;
import static dev.driftlang.bytewright.condition.Conditions.or;
import static java.lang.constant.ConstantDescs.CD_String;
import static java.lang.constant.ConstantDescs.CD_boolean;
import static java.lang.constant.ConstantDescs.CD_Object;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

/**
 * The operators are checked by running them: each test generates a real
 * {@code static boolean test(boolean a, boolean b)} method, loads it as a
 * hidden class and calls it. The generated method returns {@code true} if
 * the condition jumped to its target, and {@code false} if it fell through.
 */
class ConditionsTest {

    private static final ClassDesc HOST = ClassDesc.of("dev.driftlang.bytewright.condition.GeneratedConditionHost");

    private static final MethodType TEST_TYPE = MethodType.methodType(boolean.class, boolean.class, boolean.class);

    /** Leaf condition reading the first {@code boolean} parameter. */
    private static final Condition A = parameter(0);

    /** Leaf condition reading the second {@code boolean} parameter. */
    private static final Condition B = parameter(1);

    /**
     * Leaf condition whose evaluation throws an {@link ArithmeticException}
     * at runtime (integer division by zero). Used to prove that an operand
     * is never evaluated.
     */
    private static final Condition EXPLODING = (builder, target, when) -> {
        builder.iconst_1()
                .iconst_0()
                .idiv()
                .branch(when ? Opcode.IFNE : Opcode.IFEQ, target);
    };


    @Nested
    class ParameterLeaf {

        @ParameterizedTest(name = "a={0}, when={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void jumpsWhenResultEqualsWhen(final boolean a, final boolean when) throws Throwable {
            // GIVEN the test leaf condition on parameter a
            // WHEN it is emitted and run
            boolean jumped = jumps(A, when, a, false);

            // THEN it jumps exactly when a equals when (sanity check of the harness)
            assertThat(jumped).isEqualTo(a == when);
        }
    }


    @Nested
    class Not {

        @ParameterizedTest(name = "a={0}, when={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void jumpsWhenNegatedResultEqualsWhen(final boolean a, final boolean when) throws Throwable {
            // GIVEN
            Condition condition = not(A);

            // WHEN
            boolean jumped = jumps(condition, when, a, false);

            // THEN
            assertThat(jumped).isEqualTo(!a == when);
        }

        @ParameterizedTest(name = "a={0}, when={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void appliedTwice_isIdentity(final boolean a, final boolean when) throws Throwable {
            // GIVEN
            Condition condition = not(not(A));

            // WHEN
            boolean jumped = jumps(condition, when, a, false);

            // THEN
            assertThat(jumped).isEqualTo(a == when);
        }
    }


    @Nested
    class And {

        @ParameterizedTest(name = "a={0}, b={1}, when={2}")
        @CsvSource({
                "false, false, false",
                "false, true,  false",
                "true,  false, false",
                "true,  true,  false",
                "false, false, true",
                "false, true,  true",
                "true,  false, true",
                "true,  true,  true",
        })
        void jumpsWhenConjunctionEqualsWhen(final boolean a, final boolean b, final boolean when) throws Throwable {
            // GIVEN
            Condition condition = and(A, B);

            // WHEN
            boolean jumped = jumps(condition, when, a, b);

            // THEN
            assertThat(jumped).isEqualTo((a && b) == when);
        }

        @ParameterizedTest(name = "when={0}")
        @CsvSource({"false", "true"})
        void withFalseLeft_doesNotEvaluateRight(final boolean when) throws Throwable {
            // GIVEN a false left operand and a right operand that throws if run
            Condition condition = and(A, EXPLODING);

            // WHEN
            boolean jumped = jumps(condition, when, false, false);

            // THEN right was skipped, and the result is false
            assertThat(jumped).isEqualTo(!when);
        }

        @ParameterizedTest(name = "when={0}")
        @CsvSource({"false", "true"})
        void withTrueLeft_evaluatesRight(final boolean when) {
            // GIVEN a true left operand and a right operand that throws if run
            // WHEN / THEN right is evaluated (control for the short-circuit test)
            assertThatThrownBy(() -> jumps(and(A, EXPLODING), when, true, false))
                    .isInstanceOf(ArithmeticException.class);
        }
    }


    @Nested
    class Or {

        @ParameterizedTest(name = "a={0}, b={1}, when={2}")
        @CsvSource({
                "false, false, false",
                "false, true,  false",
                "true,  false, false",
                "true,  true,  false",
                "false, false, true",
                "false, true,  true",
                "true,  false, true",
                "true,  true,  true",
        })
        void jumpsWhenDisjunctionEqualsWhen(final boolean a, final boolean b, final boolean when) throws Throwable {
            // GIVEN
            Condition condition = or(A, B);

            // WHEN
            boolean jumped = jumps(condition, when, a, b);

            // THEN
            assertThat(jumped).isEqualTo((a || b) == when);
        }

        @ParameterizedTest(name = "when={0}")
        @CsvSource({"false", "true"})
        void withTrueLeft_doesNotEvaluateRight(final boolean when) throws Throwable {
            // GIVEN a true left operand and a right operand that throws if run
            Condition condition = or(A, EXPLODING);

            // WHEN
            boolean jumped = jumps(condition, when, true, false);

            // THEN right was skipped, and the result is true
            assertThat(jumped).isEqualTo(when);
        }

        @ParameterizedTest(name = "when={0}")
        @CsvSource({"false", "true"})
        void withFalseLeft_evaluatesRight(final boolean when) {
            // GIVEN a false left operand and a right operand that throws if run
            // WHEN / THEN right is evaluated (control for the short-circuit test)
            assertThatThrownBy(() -> jumps(or(A, EXPLODING), when, false, false))
                    .isInstanceOf(ArithmeticException.class);
        }
    }


    @Nested
    class IsTrue {

        @ParameterizedTest(name = "a={0}, when={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void jumpsWhenValueEqualsWhen(final boolean a, final boolean when) throws Throwable {
            // GIVEN a boolean value reading parameter a
            Condition condition = isTrue(value(JvmType.BOOLEAN, builder -> builder.iload(0)));

            // WHEN
            boolean jumped = jumps(condition, when, a, false);

            // THEN
            assertThat(jumped).isEqualTo(a == when);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("intCategoryTypes")
        void acceptsIntCategoryKinds(final JvmType type) throws Throwable {
            // GIVEN a value of an int-category type reading parameter a (an
            // int on the operand stack, whatever its declared type)
            Condition condition = isTrue(value(type, builder -> builder.iload(0)));

            // WHEN
            boolean jumpedOnTrue = jumps(condition, true, true, false);
            boolean jumpedOnFalse = jumps(condition, true, false, false);

            // THEN
            assertSoftly(softly -> {
                softly.assertThat(jumpedOnTrue).isTrue();
                softly.assertThat(jumpedOnFalse).isFalse();
            });
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("nonIntCategoryTypes")
        void nonIntCategoryKind_throwsUnexpectedValueKindException(final JvmType type, final String kindName) {
            // GIVEN a value that is not of an int-category type
            Value value = value(type, builder -> { });

            // WHEN / THEN building the condition already throws, before any jump
            assertThatThrownBy(() -> isTrue(value))
                    .isInstanceOf(UnexpectedValueKindException.class)
                    .hasMessage("Unexpected value kind: %s instead of BOOLEAN or BYTE or SHORT or CHAR or INT.", kindName);
        }

        @Test
        void building_emitsNothing() {
            // GIVEN a value that records every time it is asked to emit
            List<String> emitted = new ArrayList<>();
            Value value = value(JvmType.BOOLEAN, builder -> emitted.add("value"));

            // WHEN building the condition without calling jump
            Condition condition = isTrue(value);

            // THEN the value has not been emitted yet
            assertSoftly(softly -> {
                softly.assertThat(condition).isNotNull();
                softly.assertThat(emitted).isEmpty();
            });
        }

        static Stream<JvmType> intCategoryTypes() {
            return Stream.of(JvmType.BOOLEAN, JvmType.BYTE, JvmType.SHORT, JvmType.CHAR, JvmType.INT);
        }

        static Stream<Arguments> nonIntCategoryTypes() {
            return Stream.of(
                    Arguments.of(JvmType.LONG, "LONG"),
                    Arguments.of(JvmType.FLOAT, "FLOAT"),
                    Arguments.of(JvmType.DOUBLE, "DOUBLE"),
                    Arguments.of(JvmType.OBJECT, "REFERENCE"),
                    Arguments.of(JvmType.arrayOf(JvmType.INT), "REFERENCE"));
        }
    }


    @Nested
    class IsNull {

        @ParameterizedTest(name = "null={0}, when={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void jumpsWhenNullityEqualsWhen(final boolean isNullValue, final boolean when) throws Throwable {
            // GIVEN a reference value that is either null or a string constant
            Value value = isNullValue
                    ? value(JvmType.OBJECT, CodeBuilder::aconst_null)
                    : value(JvmType.of(CD_String), builder -> builder.ldc("x"));

            Condition condition = isNull(value);

            // WHEN
            boolean jumped = jumps(condition, when, false, false);

            // THEN
            assertThat(jumped).isEqualTo(isNullValue == when);
        }

        @ParameterizedTest(name = "when={0}")
        @CsvSource({"false", "true"})
        void acceptsArrayValue(final boolean when) throws Throwable {
            // GIVEN a freshly allocated (so non-null) int array
            Value array = value(JvmType.arrayOf(JvmType.INT), builder -> builder
                    .iconst_1()
                    .newarray(TypeKind.INT));

            Condition condition = isNull(array);

            // WHEN
            boolean jumped = jumps(condition, when, false, false);

            // THEN arrays are references: accepted, and never null here
            assertThat(jumped).isEqualTo(!when);
        }

        @ParameterizedTest(name = "{1}")
        @MethodSource("primitiveTypes")
        void primitiveKind_throwsUnexpectedValueKindException(final JvmType type, final String kindName) {
            // GIVEN a value of a primitive type
            Value value = value(type, builder -> { });

            // WHEN / THEN building the condition already throws, before any jump
            assertThatThrownBy(() -> isNull(value))
                    .isInstanceOf(UnexpectedValueKindException.class)
                    .hasMessage("Unexpected value kind: %s instead of REFERENCE.", kindName);
        }

        @Test
        void building_emitsNothing() {
            // GIVEN a value that records every time it is asked to emit
            List<String> emitted = new ArrayList<>();
            Value value = value(JvmType.OBJECT, builder -> emitted.add("value"));

            // WHEN building the condition without calling jump
            Condition condition = isNull(value);

            // THEN the value has not been emitted yet
            assertSoftly(softly -> {
                softly.assertThat(condition).isNotNull();
                softly.assertThat(emitted).isEmpty();
            });
        }

        static Stream<Arguments> primitiveTypes() {
            return Stream.of(
                    Arguments.of(JvmType.INT, "INT"),
                    Arguments.of(JvmType.BOOLEAN, "BOOLEAN"),
                    Arguments.of(JvmType.LONG, "LONG"),
                    Arguments.of(JvmType.DOUBLE, "DOUBLE"));
        }
    }


    @Nested
    class Composition {

        @ParameterizedTest(name = "a={0}, b={1}, when={2}")
        @CsvSource({
                "false, false, false",
                "false, true,  false",
                "true,  false, false",
                "true,  true,  false",
                "false, false, true",
                "false, true,  true",
                "true,  false, true",
                "true,  true,  true",
        })
        void xorExpression_jumpsWhenResultEqualsWhen(final boolean a, final boolean b, final boolean when) throws Throwable {
            // GIVEN (a || b) && !(a && b), i.e. a XOR b
            Condition condition = and(or(A, B), not(and(A, B)));

            // WHEN
            boolean jumped = jumps(condition, when, a, b);

            // THEN
            assertThat(jumped).isEqualTo((a ^ b) == when);
        }

        @ParameterizedTest(name = "a={0}, b={1}")
        @CsvSource({
                "false, false",
                "false, true",
                "true,  false",
                "true,  true",
        })
        void sameConditionEmittedTwice_usesFreshLabels(final boolean a, final boolean b) throws Throwable {
            // GIVEN one and(...) instance, emitted twice in the same method:
            // jumpIfTrue, then jumpIfFalse on its fall-through path. Each
            // emission needs its own skip label, or the second binding fails.
            Condition condition = and(A, B);

            byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder
                    .withSuperclass(CD_Object)
                    .withMethodBody(
                            "test",
                            MethodTypeDesc.of(CD_boolean, CD_boolean, CD_boolean),
                            ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                            codeBuilder -> {
                                Label isTrue = codeBuilder.newLabel();
                                Label isFalse = codeBuilder.newLabel();

                                condition.jumpIfTrue(codeBuilder, isTrue);
                                condition.jumpIfFalse(codeBuilder, isFalse);

                                codeBuilder.iconst_0()   // unreachable: one of the two jumps is always taken
                                        .ireturn()
                                        .labelBinding(isTrue)
                                        .iconst_1()
                                        .ireturn()
                                        .labelBinding(isFalse)
                                        .iconst_0()
                                        .ireturn();
                            }));

            MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClass(bytes, true);
            MethodHandle test = lookup.findStatic(lookup.lookupClass(), "test", TEST_TYPE);

            // WHEN
            boolean result = (boolean) test.invokeExact(a, b);

            // THEN
            assertThat(result).isEqualTo(a && b);
        }

        @Test
        void building_emitsNothing() {
            // GIVEN leaves that record every time they are asked to emit
            List<String> emitted = new ArrayList<>();
            Condition left = (builder, target, when) -> emitted.add("left");
            Condition right = (builder, target, when) -> emitted.add("right");

            // WHEN building a nested condition without calling jump
            Condition condition = or(and(left, not(right)), not(left));

            // THEN nothing has been emitted yet
            assertSoftly(softly -> {
                softly.assertThat(condition).isNotNull();
                softly.assertThat(emitted).isEmpty();
            });
        }
    }


    @Nested
    class Compare {

        @ParameterizedTest(name = "{0} {1} {2} == {3}")
        @MethodSource("comparisonCases")
        void jumpsAccordingToOperator(
                final Object left,
                final ComparisonOperator operator,
                final Object right,
                final boolean expected) throws Throwable {

            // GIVEN
            Condition condition = compare(literal(left), operator, literal(right));

            // WHEN
            boolean jumpedOnTrue = jumps(condition, true, false, false);
            boolean jumpedOnFalse = jumps(condition, false, false, false);

            // THEN exactly one direction jumps
            assertSoftly(softly -> {
                softly.assertThat(jumpedOnTrue).isEqualTo(expected);
                softly.assertThat(jumpedOnFalse).isEqualTo(!expected);
            });
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("shortcutCases")
        void shortcut_behavesAsItsOperator(
                final String name,
                final BiFunction<Value, Value, Condition> shortcut,
                final boolean onLess,
                final boolean onEqual,
                final boolean onGreater) throws Throwable {

            // GIVEN one condition per possible ordering of the operands
            Condition less = shortcut.apply(literal(1), literal(2));
            Condition equal = shortcut.apply(literal(1), literal(1));
            Condition greater = shortcut.apply(literal(2), literal(1));

            // WHEN
            boolean jumpedOnLess = jumps(less, true, false, false);
            boolean jumpedOnEqual = jumps(equal, true, false, false);
            boolean jumpedOnGreater = jumps(greater, true, false, false);

            // THEN
            assertSoftly(softly -> {
                softly.assertThat(jumpedOnLess).as("1, 2").isEqualTo(onLess);
                softly.assertThat(jumpedOnEqual).as("1, 1").isEqualTo(onEqual);
                softly.assertThat(jumpedOnGreater).as("2, 1").isEqualTo(onGreater);
            });
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = ComparisonOperator.class, names = {"LT", "LE", "GT", "GE"})
        void orderingOnReferences_throwsUnsupportedComparisonOnReferenceException(
                final ComparisonOperator operator) {

            // GIVEN two references
            Value left = literal("a");
            Value right = literal("b");

            // WHEN / THEN building the condition already throws, before any jump
            assertThatThrownBy(() -> compare(left, operator, right))
                    .isInstanceOf(UnsupportedComparisonOnReferenceException.class)
                    .hasMessage("a reference only supports EQ and NE operators.");
        }

        @Test
        void voidOperands_throwsUnsupportedVoidAsValueException() {
            // GIVEN two void operands: the kinds must match to reach the void check
            Value left = value(JvmType.VOID, builder -> { });
            Value right = value(JvmType.VOID, builder -> { });

            // WHEN / THEN building the condition already throws, before any jump
            assertThatThrownBy(() -> compare(left, ComparisonOperator.EQ, right))
                    .isInstanceOf(UnsupportedVoidAsValueException.class)
                    .hasMessage("void cannot be used as a value");
        }

        @Test
        void differentKinds_throwsUnexpectedValueKindException() {
            // GIVEN operands of different kinds
            Value left = literal(1);
            Value right = literal(1L);

            // WHEN / THEN building the condition already throws, before any jump
            assertThatThrownBy(() -> compare(left, ComparisonOperator.EQ, right))
                    .isInstanceOf(UnexpectedValueKindException.class)
                    .hasMessage("Unexpected value kind: LONG instead of INT.");
        }

        static Stream<Arguments> comparisonCases() {
            return Stream.of(
                    // Int
                    Arguments.of(1, ComparisonOperator.EQ, 1, true),
                    Arguments.of(1, ComparisonOperator.EQ, 2, false),
                    Arguments.of(1, ComparisonOperator.NE, 2, true),
                    Arguments.of(1, ComparisonOperator.LT, 2, true),
                    Arguments.of(2, ComparisonOperator.LT, 1, false),
                    Arguments.of(2, ComparisonOperator.GT, 1, true),
                    Arguments.of(1, ComparisonOperator.GT, 2, false),
                    Arguments.of(1, ComparisonOperator.LE, 1, true),
                    Arguments.of(1, ComparisonOperator.LE, 2, true),
                    Arguments.of(2, ComparisonOperator.LE, 1, false),
                    Arguments.of(1, ComparisonOperator.GE, 1, true),
                    Arguments.of(2, ComparisonOperator.GE, 1, true),
                    Arguments.of(1, ComparisonOperator.GE, 2, false),

                    // Long
                    Arguments.of(1L, ComparisonOperator.EQ, 1L, true),
                    Arguments.of(10L, ComparisonOperator.LT, 20L, true),
                    Arguments.of(20L, ComparisonOperator.GT, 10L, true),

                    // Float
                    Arguments.of(1.0f, ComparisonOperator.EQ, 1.0f, true),
                    Arguments.of(1.0f, ComparisonOperator.LT, 2.0f, true),

                    // Double
                    Arguments.of(1.0, ComparisonOperator.EQ, 1.0, true),
                    Arguments.of(1.0, ComparisonOperator.LT, 2.0, true),

                    // Float NaN: unordered, so only NE is true
                    Arguments.of(Float.NaN, ComparisonOperator.EQ, Float.NaN, false),
                    Arguments.of(Float.NaN, ComparisonOperator.NE, Float.NaN, true),
                    Arguments.of(Float.NaN, ComparisonOperator.LT, 1.0f, false),
                    Arguments.of(Float.NaN, ComparisonOperator.LE, 1.0f, false),
                    Arguments.of(Float.NaN, ComparisonOperator.GT, 1.0f, false),
                    Arguments.of(Float.NaN, ComparisonOperator.GE, 1.0f, false),
                    Arguments.of(1.0f, ComparisonOperator.LT, Float.NaN, false),
                    Arguments.of(1.0f, ComparisonOperator.LE, Float.NaN, false),
                    Arguments.of(1.0f, ComparisonOperator.GT, Float.NaN, false),
                    Arguments.of(1.0f, ComparisonOperator.GE, Float.NaN, false),

                    // Double NaN: unordered, so only NE is true
                    Arguments.of(Double.NaN, ComparisonOperator.EQ, Double.NaN, false),
                    Arguments.of(Double.NaN, ComparisonOperator.NE, Double.NaN, true),
                    Arguments.of(Double.NaN, ComparisonOperator.LT, 1.0, false),
                    Arguments.of(Double.NaN, ComparisonOperator.LE, 1.0, false),
                    Arguments.of(Double.NaN, ComparisonOperator.GT, 1.0, false),
                    Arguments.of(Double.NaN, ComparisonOperator.GE, 1.0, false),
                    Arguments.of(1.0, ComparisonOperator.LT, Double.NaN, false),
                    Arguments.of(1.0, ComparisonOperator.LE, Double.NaN, false),
                    Arguments.of(1.0, ComparisonOperator.GT, Double.NaN, false),
                    Arguments.of(1.0, ComparisonOperator.GE, Double.NaN, false),

                    // Reference (only EQ/NE)
                    Arguments.of("a", ComparisonOperator.EQ, "a", true),
                    Arguments.of("a", ComparisonOperator.NE, "b", true)
            );
        }

        static Stream<Arguments> shortcutCases() {
            // NOTE: each row of expected results is unique, so a shortcut bound
            //  to the wrong operator always fails.
            return Stream.of(
                    shortcut("isEqual", Conditions::isEqual, false, true, false),
                    shortcut("isNotEqual", Conditions::isNotEqual, true, false, true),
                    shortcut("isLessThan", Conditions::isLessThan, true, false, false),
                    shortcut("isLessOrEqualTo", Conditions::isLessOrEqualTo, true, true, false),
                    shortcut("isGreaterThan", Conditions::isGreaterThan, false, false, true),
                    shortcut("isGreaterOrEqualTo", Conditions::isGreaterOrEqualTo, false, true, true)
            );
        }

        /** Gives the method reference its target type, which {@code Arguments.of} cannot. */
        private static Arguments shortcut(
                final String name,
                final BiFunction<Value, Value, Condition> factory,
                final boolean onLess,
                final boolean onEqual,
                final boolean onGreater) {

            return Arguments.of(name, factory, onLess, onEqual, onGreater);
        }

        /** Returns a {@link Value} pushing the constant {@code literal}. */
        private static Value literal(final Object literal) {
            JvmType type = switch (literal) {
                case Integer _ -> JvmType.INT;
                case Long _ -> JvmType.LONG;
                case Float _ -> JvmType.FLOAT;
                case Double _ -> JvmType.DOUBLE;
                case String _ -> JvmType.OBJECT;
                default -> throw new IllegalArgumentException("Unsupported literal: " + literal.getClass());
            };

            return value(type, builder -> builder.loadConstant((ConstantDesc) literal));
        }
    }


    /**
     * Returns a leaf condition testing the {@code boolean} parameter at
     * {@code slot}.
     */
    private static Condition parameter(final int slot) {
        return (builder, target, when) -> {
            builder.iload(slot)
                    .branch(when ? Opcode.IFNE : Opcode.IFEQ, target);
        };
    }

    /**
     * Returns a {@link Value} of the declared {@code type}, emitted by
     * {@code emit}.
     */
    private static Value value(final JvmType type, final Consumer<CodeBuilder> emit) {
        return new Value() {

            @Override
            public JvmType type() {
                return type;
            }

            @Override
            public void emit(final CodeBuilder builder) {
                emit.accept(builder);
            }
        };
    }

    /**
     * Runs {@code condition} emitted with {@code when}, on inputs {@code a}
     * and {@code b}.
     */
    private static boolean jumps(
            final Condition condition,
            final boolean when,
            final boolean a,
            final boolean b) throws Throwable {

        return (boolean) compile(condition, when).invokeExact(a, b);
    }

    /**
     * Generates and loads a {@code test(a, b)} method that emits
     * {@code condition} with the given {@code when}, and returns whether
     * the jump was taken.
     */
    private static MethodHandle compile(
            final Condition condition,
            final boolean when) throws Exception {

        byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder
                .withSuperclass(CD_Object)
                .withMethodBody(
                        "test",
                        MethodTypeDesc.of(CD_boolean, CD_boolean, CD_boolean),
                        ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        codeBuilder -> {
                            Label jumped = codeBuilder.newLabel();

                            condition.jump(codeBuilder, jumped, when);

                            codeBuilder
                                    .iconst_0()
                                    .ireturn()
                                    .labelBinding(jumped)
                                    .iconst_1()
                                    .ireturn();
                        }));

        MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClass(bytes, true);

        return lookup.findStatic(lookup.lookupClass(), "test", TEST_TYPE);
    }
}
