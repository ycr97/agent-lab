package com.example.javaagent.infrastructure.vector;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VectorSqlTest {

    @Test
    void convertsFloatArrayToPgVectorLiteral() {
        assertThat(VectorSql.toPgVectorLiteral(new float[]{0.1f, -0.2f, 3.0f}))
                .isEqualTo("[0.1,-0.2,3.0]");
    }

    @Test
    void rejectsNullVector() {
        assertThatThrownBy(() -> VectorSql.toPgVectorLiteral(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("vector");
    }

    @Test
    void rejectsEmptyVector() {
        assertThatThrownBy(() -> VectorSql.toPgVectorLiteral(new float[0]))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("vector must not be empty");
    }

    @Test
    void rejectsNonFiniteValues() {
        assertThatThrownBy(() -> VectorSql.toPgVectorLiteral(new float[]{1.0f, Float.NaN}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("vector must not contain NaN or Infinity");

        assertThatThrownBy(() -> VectorSql.toPgVectorLiteral(new float[]{Float.POSITIVE_INFINITY}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("vector must not contain NaN or Infinity");
    }
}
