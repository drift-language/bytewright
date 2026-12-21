package dev.driftlang.bytewright.condition;

import dev.driftlang.bytewright.core.JvmType;
import dev.driftlang.bytewright.core.Value;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ComparisonTest {

    private static final ClassDesc HOST = ClassDesc.of("dev.driftlang.bytewright.condition.GeneratedComparisonHost");
    private static final MethodType TEST_TYPE = MethodType.methodType(boolean.class);

    @ParameterizedTest(name = "{0} {1} {2} == {3}")
    @MethodSource("comparisonCases")
    void testComparison(Object leftVal, ComparisonOperator op, Object rightVal, boolean expected) throws Throwable {
        JvmType type = inferType(leftVal);
        Value left = value(type, builder -> emitLiteral(builder, leftVal));
        Value right = value(type, builder -> emitLiteral(builder, rightVal));

        Condition condition = Conditions.compare(left, op, right);
        boolean actual = jumps(condition);

        assertThat(actual).isEqualTo(expected);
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

                // Reference (only EQ/NE)
                Arguments.of("a", ComparisonOperator.EQ, "a", true),
                Arguments.of("a", ComparisonOperator.NE, "b", true)
        );
    }

    private JvmType inferType(Object val) {
        if (val instanceof Integer) return JvmType.INT;
        if (val instanceof Long) return JvmType.LONG;
        if (val instanceof Float) return JvmType.FLOAT;
        if (val instanceof Double) return JvmType.DOUBLE;
        if (val instanceof String) return JvmType.OBJECT;
        throw new IllegalArgumentException("Unknown type: " + val.getClass());
    }

    private void emitLiteral(CodeBuilder builder, Object val) {
        if (val instanceof Integer) builder.ldc((Integer) val);
        else if (val instanceof Long) builder.ldc((Long) val);
        else if (val instanceof Float) builder.ldc((Float) val);
        else if (val instanceof Double) builder.ldc((Double) val);
        else if (val instanceof String) builder.ldc((String) val);
    }

    private Value value(JvmType type, Consumer<CodeBuilder> emit) {
        return new Value() {
            @Override public JvmType type() { return type; }
            @Override public void emit(CodeBuilder builder) { emit.accept(builder); }
        };
    }

    private boolean jumps(Condition condition) throws Throwable {
        byte[] bytes = ClassFile.of().build(HOST, classBuilder -> classBuilder
                .withSuperclass(ConstantDescs.CD_Object)
                .withMethodBody(
                        "test",
                        MethodTypeDesc.of(ConstantDescs.CD_boolean),
                        ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        codeBuilder -> {
                            Label jumped = codeBuilder.newLabel();
                            condition.jumpIfTrue(codeBuilder, jumped);
                            codeBuilder.iconst_0().ireturn()
                                    .labelBinding(jumped).iconst_1().ireturn();
                        }));
        MethodHandles.Lookup lookup = MethodHandles.lookup().defineHiddenClass(bytes, true);
        MethodHandle test = lookup.findStatic(lookup.lookupClass(), "test", TEST_TYPE);
        return (boolean) test.invokeExact();
    }
}
