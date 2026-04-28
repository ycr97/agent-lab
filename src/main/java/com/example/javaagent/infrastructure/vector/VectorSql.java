package com.example.javaagent.infrastructure.vector;

import java.util.Locale;
import java.util.Objects;

public final class VectorSql {

    private VectorSql() {
    }

    public static String toPgVectorLiteral(float[] vector) {
        Objects.requireNonNull(vector, "vector");
        if (vector.length == 0) {
            throw new IllegalArgumentException("vector must not be empty");
        }

        StringBuilder literal = new StringBuilder(vector.length * 8 + 2);
        literal.append('[');
        for (int i = 0; i < vector.length; i++) {
            float value = vector[i];
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("vector must not contain NaN or Infinity");
            }
            if (i > 0) {
                literal.append(',');
            }
            // pgvector JDBC 没有标准类型绑定，这里显式生成 literal，再由 SQL CAST 成 vector。
            literal.append(String.format(Locale.ROOT, "%s", value));
        }
        literal.append(']');
        return literal.toString();
    }
}
