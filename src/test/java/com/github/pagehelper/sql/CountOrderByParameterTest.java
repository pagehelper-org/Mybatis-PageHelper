package com.github.pagehelper.sql;

import com.github.pagehelper.parser.defaults.DefaultSqlServerCountSqlParser;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class CountOrderByParameterTest {

    private final DefaultSqlServerCountSqlParser countSqlParser = new DefaultSqlServerCountSqlParser();

    @Test
    public void unionOrderByParametersKeepTheirOutputScope() {
        String countSql = countSqlParser
                .getSmartCountSql("SELECT a FROM t UNION ALL SELECT a FROM t2 ORDER BY a, ?", "0");
        assertEquals("SELECT count(0) FROM (SELECT TOP 100 PERCENT * FROM (SELECT a FROM t UNION ALL "
                + "SELECT a FROM t2) AS pagehelper_order ORDER BY a, ?) table_count", countSql);
        assertFalse(countSql, countSql.contains("MIN("));
    }

    @Test
    public void plainOrderByParameterKeepsItsOriginalScope() {
        String countSql = countSqlParser.getSmartCountSql("SELECT a FROM t ORDER BY ?", "0");
        assertEquals("SELECT count(0) FROM (SELECT TOP 100 PERCENT a FROM t ORDER BY ?) table_count", countSql);
        assertFalse(countSql, countSql.contains("MIN("));
    }

    @Test
    public void topWithTiesKeepsItsOrdering() {
        String sql = "SELECT TOP (2) WITH TIES id FROM t ORDER BY id";
        assertEquals("SELECT count(0) FROM (" + sql + ") table_count", countSqlParser.getSmartCountSql(sql));
    }

    @Test
    public void countWrapperNamesAnonymousAndDuplicateColumns() {
        String literal = "SELECT TOP (2) 1 FROM t ORDER BY id";
        assertEquals("SELECT count(0) FROM (" + literal + ") table_count(c0)", countSqlParser.getSmartCountSql(literal));
        String join = "SELECT TOP (2) a.id, b.id FROM t a JOIN t b ON b.id = a.id ORDER BY a.id";
        assertEquals("SELECT count(0) FROM (" + join + ") table_count(c0, c1)", countSqlParser.getSmartCountSql(join));
    }

    @Test
    public void unionOffsetIsWrappedOnlyWhenItBecomesADerivedTable() {
        String union = "SELECT 1 FROM t UNION ALL SELECT 2 FROM t";
        assertEquals("SELECT count(0) FROM (SELECT * FROM (" + union
                        + ") AS pagehelper_order(c0) ORDER BY 1 OFFSET ? ROWS) table_count",
                countSqlParser.getSmartCountSql(union + " ORDER BY 1 OFFSET ? ROWS"));
        String from = " FROM (SELECT id FROM t UNION ALL SELECT id FROM t ORDER BY id OFFSET ? ROWS) a WHERE a.id > ?";
        assertEquals("SELECT count(0)" + from, countSqlParser.getSmartCountSql("SELECT a.id" + from));
    }

    @Test
    public void countWrapperPreservesWildcardsAndNamedCountColumns() {
        String all = "SELECT TOP (2) t.* FROM t ORDER BY id";
        assertEquals("SELECT count(0) FROM (" + all + ") table_count", countSqlParser.getSmartCountSql(all));
        String named = "SELECT TOP (2) id, hidden FROM t ORDER BY id";
        assertEquals("SELECT count(hidden) FROM (" + named + ") table_count",
                countSqlParser.getSmartCountSql(named, "hidden"));
    }

    @Test
    public void orderByWithoutParameterKeepsSimpleCount() {
        assertEquals("SELECT count(0) FROM t",
                countSqlParser.getSmartCountSql("SELECT a FROM t ORDER BY a", "0"));
    }
}
