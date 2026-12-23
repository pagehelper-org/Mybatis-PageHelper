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

package com.github.pagehelper.dialect.helper;

import com.github.pagehelper.Constant;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageException;
import com.github.pagehelper.dialect.AbstractHelperDialect;
import com.github.pagehelper.page.PageAutoDialect;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.RowBounds;
import org.junit.Assert;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public class IoTDBDialectTest {

    @Test
    public void testAliasResolution() {
        Assert.assertEquals("iotdb", PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/"));
        Assert.assertEquals("iotdb", PageAutoDialect.fromJdbcUrl("JDBC:IOTDB://127.0.0.1:6667/?sql_dialect=tree"));
        Assert.assertEquals("iotdb", PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/?foo=bar&sql_dialect=tree"));
        Assert.assertNull(PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/?sql_dialect=table"));
        Assert.assertNull(PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/?SQL_DIALECT=TABLE"));
        Assert.assertNull(PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/?foo=bar&sql_dialect=table"));
        Assert.assertNull(PageAutoDialect.fromJdbcUrl("jdbc:iotdb://127.0.0.1:6667/?sql_dialect=unknown"));
        AbstractHelperDialect dialect = PageAutoDialect.instanceDialect("iotdb", new Properties());
        Assert.assertTrue(dialect instanceof IoTDBDialect);
    }

    @Test
    public void testGetPageSql() {
        assertPageSql("select s1 from root.sg.d", "select s1 from root.sg.d\n LIMIT ? OFFSET ?");
    }

    @Test
    public void testGetPageSqlWithAlignByDevice() {
        assertPageSql("select s1 from root.sg.d order by time ALIGN BY DEVICE",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?\nALIGN BY DEVICE");
        assertPageSql("select s1 from root.sg.d order by time align by device",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?\nalign by device");
        assertPageSql("select s1 from root.sg.d order by time ALIGN   BY   DEVICE;",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?\nALIGN   BY   DEVICE;");
        assertPageSql("select s1 from root.sg.d where s1 = 'ALIGN BY DEVICE'",
                "select s1 from root.sg.d where s1 = 'ALIGN BY DEVICE'\n LIMIT ? OFFSET ?");
    }

    @Test
    public void testGetPageSqlWithTrailingCommentsAndSemicolon() {
        assertPageSql("select s1 from root.sg.d where s1 = ';'",
                "select s1 from root.sg.d where s1 = ';'\n LIMIT ? OFFSET ?");
        assertPageSql("select s1 from root.sg.d order by time;",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?;");
        assertPageSql("select s1 from root.sg.d order by time; -- note",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?; -- note");
        assertPageSql("select s1 from root.sg.d order by time -- note",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ? -- note");
        assertPageSql("select s1 from root.sg.d order by time /* note */",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ? /* note */");
        assertPageSql("select s1 from root.sg.d -- ALIGN BY DEVICE",
                "select s1 from root.sg.d\n LIMIT ? OFFSET ? -- ALIGN BY DEVICE");
        assertPageSql("select s1 from root.sg.d order by time ALIGN BY DEVICE -- note",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?\nALIGN BY DEVICE -- note");
        assertPageSql("select s1 from root.sg.d order by time ALIGN BY DEVICE /* note */;",
                "select s1 from root.sg.d order by time\n LIMIT ? OFFSET ?\nALIGN BY DEVICE /* note */;");
    }

    private static void assertPageSql(String sql, String expected) {
        IoTDBDialect dialect = new IoTDBDialect();
        Page<Object> page = new Page<Object>(1, 10);
        Assert.assertEquals(expected, dialect.getPageSql(sql, page, new CacheKey()));
    }

    @Test
    public void testGetCountSqlRequiresManualCount() {
        IoTDBDialect dialect = new IoTDBDialect();
        try {
            dialect.getCountSql(null, null, null, RowBounds.DEFAULT, new CacheKey());
            Assert.fail("expected PageException");
        } catch (PageException e) {
            Assert.assertTrue(e.getMessage().contains("manual count"));
            Assert.assertTrue(e.getMessage().contains("_COUNT"));
            Assert.assertTrue(e.getMessage().contains("pageNum, pageSize, false"));
        }
    }

    @Test
    public void testProcessPageParameter() {
        Configuration configuration = new Configuration();
        MappedStatement ms = new MappedStatement.Builder(configuration, "test.select",
                new StaticSqlSource(configuration, "select s1 from root.sg.d"), SqlCommandType.SELECT).build();
        BoundSql boundSql = new BoundSql(configuration, "select s1 from root.sg.d",
                new ArrayList<ParameterMapping>(), null);
        Page<Object> page = new Page<Object>(3, 20);
        Map<String, Object> paramMap = new HashMap<String, Object>();
        CacheKey pageKey = new CacheKey();
        IoTDBDialect dialect = new IoTDBDialect();

        Object parameterObject = dialect.processPageParameter(ms, paramMap, page, boundSql, pageKey);

        Assert.assertSame(paramMap, parameterObject);
        Assert.assertEquals(Integer.valueOf(20), paramMap.get(Constant.PAGEPARAMETER_FIRST));
        Assert.assertEquals(Long.valueOf(40L), paramMap.get(Constant.PAGEPARAMETER_SECOND));
        CacheKey expectedPageKey = new CacheKey();
        expectedPageKey.update(20);
        expectedPageKey.update(40L);
        Assert.assertEquals(expectedPageKey, pageKey);
        Assert.assertEquals(2, pageKey.getUpdateCount());

        List<ParameterMapping> parameterMappings = boundSql.getParameterMappings();
        Assert.assertEquals(2, parameterMappings.size());
        Assert.assertEquals(Constant.PAGEPARAMETER_FIRST, parameterMappings.get(0).getProperty());
        Assert.assertEquals(int.class, parameterMappings.get(0).getJavaType());
        Assert.assertEquals(Constant.PAGEPARAMETER_SECOND, parameterMappings.get(1).getProperty());
        Assert.assertEquals(long.class, parameterMappings.get(1).getJavaType());
    }
}
