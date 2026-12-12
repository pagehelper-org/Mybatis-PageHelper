/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2014-2023 abel533@gmail.com
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package com.github.pagehelper.sql;

import com.github.pagehelper.Page;
import com.github.pagehelper.dialect.helper.Db2Dialect;
import com.github.pagehelper.dialect.helper.Oracle9iDialect;
import com.github.pagehelper.dialect.helper.OracleDialect;
import com.github.pagehelper.dialect.rowbounds.Db2RowBoundsDialect;
import com.github.pagehelper.dialect.rowbounds.OracleRowBoundsDialect;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.session.RowBounds;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class WithPrefixDialectTest {

    @Test
    public void reportedRecursiveCteIsHoisted() {
        assertPageSql("WITH cte (id, parent_id, level) AS (SELECT id, parent_id, 0 FROM users "
                        + "WHERE parent_id IS NULL  -- 根节点条件\r\n\r\nUNION ALL SELECT t.id, t.parent_id, cte.level + 1 "
                        + "FROM users t, cte WHERE cte.id = t.parent_id AND cte.LEVEL<10)",
                "\r\nSELECT id, parent_id, level FROM cte");
    }

    @Test
    public void leadingCommentsAndWhitespaceArePreserved() {
        String[] comments = {"/* trace */ ", "/* trace */\n", "/* one */ /* two */\n",
                "-- trace\n", "-- trace\r\n", "-- trace\r", "/* one */ -- two\n  "};
        for (String comment : comments) {
            assertPageSql(comment + "wItH cte AS (SELECT id FROM users)", " SELECT id FROM cte");
        }
    }

    @Test(timeout = 1000)
    public void manyLeadingCommentsWithoutWithDoNotBlock() {
        assertPageSql("", String.join("", Collections.nCopies(128, "/* trace */")) + "SELECT id FROM users");
    }

    @Test
    public void originalExpressionsHintsAndParametersArePreserved() {
        assertPageSql("WITH cte AS (SELECT id FROM users WHERE id = ?)",
                "\nSELECT /*+ FULL(cte) */ COUNT(UNIQUE id) OVER () FROM cte WHERE id = ? -- tail");
    }

    @Test
    public void multipleCtesQuotesAndCommentsDoNotChangeTheBoundary() {
        assertPageSql("WITH \"cte) AS\" (id) AS (SELECT ')' FROM users /* ) AS */), "
                        + "b AS (SELECT id FROM \"cte) AS\" WHERE id = ?)",
                "\nSELECT id FROM b UNION ALL SELECT id FROM b");
    }

    @Test
    public void nestedCteStaysInsideTheOuterCte() {
        assertPageSql("WITH c AS (WITH nested AS (SELECT id FROM users) SELECT id FROM nested)",
                " /* outer */ SELECT id FROM c");
    }

    @Test
    public void parenthesizedQueryStaysInsideTheWrapper() {
        assertPageSql("WITH c AS (SELECT id FROM users)", " (SELECT id FROM c)");
    }

    @Test
    public void nationalQuotedLiteralDoesNotEndTheCte() {
        assertPageSql("WITH c AS (SELECT nq'[it's ) ok]' AS txt FROM dual)", " SELECT txt FROM c");
    }

    @Test
    public void dollarQuotedLiteralDoesNotEndTheCte() {
        assertPageSql("WITH c AS (SELECT $$)$$ AS txt)", " SELECT txt FROM c");
    }

    @Test
    public void statementsWithoutAValidWithSelectKeepTheirOriginalText() {
        for (String sql : new String[]{"SELECT id FROM users", "WITH broken AS (",
                "WITH cte AS (SELECT id FROM users) SELECT FROM ???",
                "WITH a AS (SELECT id FROM users) WITH b AS (SELECT id FROM a) SELECT id FROM b",
                "WITH cte AS (SELECT id FROM users) INSERT INTO other_users SELECT id FROM cte"}) {
            assertPageSql("", sql);
        }
    }

    private void assertPageSql(String prefix, String body) {
        String sql = prefix + body;
        String outer = prefix.isEmpty() ? "" : prefix + " ";
        assertEquals(outer + "SELECT * FROM (SELECT TMP_PAGE.*,ROWNUMBER() OVER() AS PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) AS TMP_PAGE) TMP_PAGE WHERE PAGEHELPER_ROW_ID BETWEEN ? AND ?",
                new Db2Dialect().getPageSql(sql, new Page(2, 10), new CacheKey()));
        assertEquals(outer + "SELECT * FROM (  SELECT TMP_PAGE.*, ROWNUM PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) TMP_PAGE) WHERE PAGEHELPER_ROW_ID <= ? AND PAGEHELPER_ROW_ID > ?",
                new OracleDialect().getPageSql(sql, new Page(2, 10), new CacheKey()));
        assertEquals(outer + "SELECT * FROM (  SELECT TMP_PAGE.*, ROWNUM PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) TMP_PAGE WHERE ROWNUM <= ?  ) WHERE PAGEHELPER_ROW_ID > ? ",
                new Oracle9iDialect().getPageSql(sql, new Page(2, 10), new CacheKey()));
        assertEquals(outer + "SELECT * FROM (SELECT TMP_PAGE.*,ROWNUMBER() OVER() AS PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) AS TMP_PAGE) TMP_PAGE WHERE PAGEHELPER_ROW_ID BETWEEN 11 AND 20",
                new Db2RowBoundsDialect().getPageSql(sql, new RowBounds(10, 10), new CacheKey()));
        assertEquals(outer + "SELECT * FROM (  SELECT TMP_PAGE.*, ROWNUM PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) TMP_PAGE WHERE ROWNUM <= 20 ) WHERE PAGEHELPER_ROW_ID > 10",
                new OracleRowBoundsDialect().getPageSql(sql, new RowBounds(10, 10), new CacheKey()));
        assertEquals(outer + " SELECT TMP_PAGE.*, ROWNUM PAGEHELPER_ROW_ID FROM ( \n"
                        + body + "\n ) TMP_PAGE WHERE ROWNUM <= 10",
                new OracleRowBoundsDialect().getPageSql(sql, new RowBounds(0, 10), new CacheKey()));
        assertEquals("\n" + sql + "\n",
                new OracleRowBoundsDialect().getPageSql(sql, new RowBounds(0, 0), new CacheKey()));
    }
}
