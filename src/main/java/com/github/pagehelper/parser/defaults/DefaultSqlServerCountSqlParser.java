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

package com.github.pagehelper.parser.defaults;

import com.github.pagehelper.parser.SqlParserUtil;
import net.sf.jsqlparser.expression.Alias;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.*;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * SQL Server 保留 ORDER BY 时使用 TOP 100 PERCENT，保持表达式作用域和参数顺序。
 */
public class DefaultSqlServerCountSqlParser extends DefaultCountSqlParser {
    @Override
    public void processSelect(Select select) {
        if (!hasRowLimit(select)) {
            super.processSelect(select);
        }
    }

    @Override
    public Select sqlToCount(Select select, String name) {
        Select ordered = allowOrderBy(select, name);
        return hasRowLimit(ordered) ? wrapCount(ordered, name) : super.sqlToCount(ordered, name);
    }

    @Override
    public String getSimpleCountSql(String sql, String name) {
        try {
            Statement statement = SqlParserUtil.parse(sql);
            if (statement instanceof Select) {
                return wrapCount(allowOrderBy((Select) statement, name), name).toString();
            }
        } catch (Throwable ignored) {
            // 无法解析时保持原有回退行为
        }
        return super.getSimpleCountSql(sql, name);
    }

    private PlainSelect wrapCount(Select select, String name) {
        return wrap(select, columnAliases(TABLE_ALIAS, select, name), new Column("count(" + name + ")"));
    }

    private Alias columnAliases(Alias alias, Select select, String name) {
        if (!(select instanceof PlainSelect) || !("0".equals(name) || "*".equals(name))) {
            return alias;
        }
        List<SelectItem<?>> items = ((PlainSelect) select).getSelectItems();
        if (items.size() == 1 && (items.get(0).getAlias() != null || items.get(0).getExpression() instanceof Column)) {
            return alias;
        }
        if (items.stream().anyMatch(item -> item.getExpression() instanceof AllColumns)) {
            return alias;
        }
        return new Alias(alias.getName(), alias.isUseAs()).withAliasColumns(IntStream.range(0, items.size())
                .mapToObj(i -> new Alias.AliasColumn("c" + i))
                .collect(Collectors.toList()));
    }

    private boolean hasRowLimit(Select select) {
        return select != null && (select.getOffset() != null || select.getFetch() != null
                || select instanceof PlainSelect && ((PlainSelect) select).getTop() != null);
    }

    private PlainSelect wrap(Select select, Alias alias, Expression projection) {
        PlainSelect wrapper = new PlainSelect()
                .addSelectItems(projection)
                .withFromItem(new ParenthesedSelect().withSelect(select).withAlias(alias));
        wrapper.setWithItemsList(select.getWithItemsList());
        select.setWithItemsList(null);
        return wrapper;
    }

    private Select allowNestedOrderBy(Select select) {
        return select == null || hasRowLimit(select) ? select : allowOrderBy(select, null);
    }

    private Select allowOrderBy(Select select, String countColumn) {
        if (select.getWithItemsList() != null) {
            select.getWithItemsList().forEach(item -> item.setSelect(allowNestedOrderBy(item.getSelect())));
        }
        if (select instanceof ParenthesedSelect) {
            ParenthesedSelect parenthesed = (ParenthesedSelect) select;
            parenthesed.setSelect(allowNestedOrderBy(parenthesed.getSelect()));
        } else if (select instanceof PlainSelect) {
            PlainSelect plain = (PlainSelect) select;
            allowOrderByInFrom(plain.getFromItem());
            allowOrderByInJoins(plain.getJoins());
            if (hasOrderBy(plain) && !hasRowLimit(plain) && plain.getForXmlPath() == null) {
                plain.setTop(allRows());
            }
            return plain;
        } else if (select instanceof SetOperationList) {
            List<Select> branches = ((SetOperationList) select).getSelects();
            if (branches != null) {
                branches.replaceAll(this::allowNestedOrderBy);
            }
        }
        if (!hasOrderBy(select)) {
            return select;
        }
        Alias alias = new Alias("pagehelper_order");
        if (select instanceof SetOperationList
                && select.getOrderByElements().stream().allMatch(order -> order.getExpression() instanceof LongValue)) {
            alias = columnAliases(alias, ((SetOperationList) select).getSelect(0), countColumn);
        }
        PlainSelect ordered = wrap(select, alias, new AllColumns());
        ordered.setOrderByElements(select.getOrderByElements());
        select.setOrderByElements(null);
        if (hasRowLimit(select)) {
            ordered.setOffset(select.getOffset());
            ordered.setFetch(select.getFetch());
            select.setOffset(null);
            select.setFetch(null);
        } else {
            ordered.setTop(allRows());
        }
        return ordered;
    }

    private void allowOrderByInFrom(FromItem from) {
        if (from instanceof ParenthesedSelect) {
            ParenthesedSelect subquery = (ParenthesedSelect) from;
            subquery.setSelect(allowNestedOrderBy(subquery.getSelect()));
        } else if (from instanceof ParenthesedFromItem) {
            ParenthesedFromItem parenthesed = (ParenthesedFromItem) from;
            allowOrderByInFrom(parenthesed.getFromItem());
            allowOrderByInJoins(parenthesed.getJoins());
        }
    }

    private void allowOrderByInJoins(List<Join> joins) {
        if (joins != null) {
            joins.forEach(join -> allowOrderByInFrom(join.getRightItem()));
        }
    }

    private boolean hasOrderBy(Select select) {
        return select.getOrderByElements() != null && !select.getOrderByElements().isEmpty();
    }

    private Top allRows() {
        Top top = new Top();
        top.setExpression(new LongValue(100));
        top.setPercentage(true);
        return top;
    }
}
