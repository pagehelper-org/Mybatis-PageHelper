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

import com.github.pagehelper.Page;
import com.github.pagehelper.PageException;
import com.github.pagehelper.dialect.AbstractHelperDialect;
import org.apache.ibatis.cache.CacheKey;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.RowBounds;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Apache IoTDB 树模型分页方言。
 * <p>
 * 使用 {@code LIMIT ? OFFSET ?} 进行分页，并在存在 {@code ALIGN BY DEVICE} 时把分页子句插入到它之前。
 *
 * @author gengziyand
 */
public class IoTDBDialect extends AbstractHelperDialect {

    private static final String PAGE_SQL = "\n LIMIT ? OFFSET ?";

    @Override
    public Object processPageParameter(MappedStatement ms, Map<String, Object> paramMap, Page page, BoundSql boundSql, CacheKey pageKey) {
        paramMap.put(PAGEPARAMETER_FIRST, page.getPageSize());
        paramMap.put(PAGEPARAMETER_SECOND, page.getStartRow());
        pageKey.update(page.getPageSize());
        pageKey.update(page.getStartRow());
        handleParameter(boundSql, ms, int.class, long.class);
        return paramMap;
    }

    @Override
    public String getCountSql(MappedStatement ms, BoundSql boundSql, Object parameterObject, RowBounds rowBounds, CacheKey countKey) {
        throw new PageException("IoTDB tree model does not support automatic count. "
                + "Use PageHelper.startPage(pageNum, pageSize, false) or provide a manual count query (default suffix \"_COUNT\").");
    }

    @Override
    public String getPageSql(String sql, Page page, CacheKey pageKey) {
        List<Token> tokens = tokenize(sql);
        if (tokens.isEmpty()) {
            return sql + PAGE_SQL;
        }
        int lastIndex = tokens.size() - 1;
        Token lastToken = tokens.get(lastIndex);
        boolean trailingSemicolon = ";".equals(lastToken.text);
        int alignIndex = trailingSemicolon ? lastIndex - 3 : lastIndex - 2;
        if (isAlignByDevice(tokens, alignIndex)) {
            int insertIndex = tokens.get(alignIndex).start;
            int prefixEnd = insertIndex;
            while (prefixEnd > 0 && Character.isWhitespace(sql.charAt(prefixEnd - 1))) {
                prefixEnd--;
            }
            return sql.substring(0, prefixEnd) + PAGE_SQL + "\n" + sql.substring(insertIndex);
        }
        if (trailingSemicolon) {
            return sql.substring(0, lastToken.start) + PAGE_SQL + sql.substring(lastToken.start);
        }
        int insertIndex = lastToken.end;
        String suffix = sql.substring(insertIndex);
        if (suffix.isEmpty()) {
            return sql + PAGE_SQL;
        }
        String separator = Character.isWhitespace(suffix.charAt(0)) ? "" : "\n";
        return sql.substring(0, insertIndex) + PAGE_SQL + separator + suffix;
    }

    private static boolean isAlignByDevice(List<Token> tokens, int index) {
        return index >= 0
                && index + 2 < tokens.size()
                && "ALIGN".equalsIgnoreCase(tokens.get(index).text)
                && "BY".equalsIgnoreCase(tokens.get(index + 1).text)
                && "DEVICE".equalsIgnoreCase(tokens.get(index + 2).text);
    }

    /**
     * 将 SQL 拆成 token，忽略空白和注释；字符串与带引号的标识符作为单个 token 保留。
     */
    private static List<Token> tokenize(String sql) {
        List<Token> tokens = new ArrayList<Token>();
        int length = sql.length();
        int index = 0;
        while (index < length) {
            char c = sql.charAt(index);
            if (Character.isWhitespace(c)) {
                index++;
            } else if (c == '-' && index + 1 < length && sql.charAt(index + 1) == '-') {
                index = skipLineComment(sql, index);
            } else if (c == '/' && index + 1 < length && sql.charAt(index + 1) == '*') {
                index = skipBlockComment(sql, index);
            } else if (c == '\'' || c == '"' || c == '`') {
                int end = skipQuoted(sql, index, c);
                tokens.add(new Token(sql.substring(index, end), index, end));
                index = end;
            } else if (Character.isLetterOrDigit(c) || c == '_') {
                int end = index + 1;
                while (end < length
                        && (Character.isLetterOrDigit(sql.charAt(end)) || sql.charAt(end) == '_')) {
                    end++;
                }
                tokens.add(new Token(sql.substring(index, end), index, end));
                index = end;
            } else {
                tokens.add(new Token(String.valueOf(c), index, index + 1));
                index++;
            }
        }
        return tokens;
    }

    private static int skipLineComment(String sql, int index) {
        int length = sql.length();
        while (index < length && sql.charAt(index) != '\n' && sql.charAt(index) != '\r') {
            index++;
        }
        return index;
    }

    private static int skipBlockComment(String sql, int index) {
        int end = sql.indexOf("*/", index + 2);
        return end < 0 ? sql.length() : end + 2;
    }

    private static int skipQuoted(String sql, int index, char quote) {
        int length = sql.length();
        int end = index + 1;
        while (end < length) {
            if (sql.charAt(end) == quote) {
                if (end + 1 < length && sql.charAt(end + 1) == quote) {
                    end += 2;
                    continue;
                }
                return end + 1;
            }
            end++;
        }
        return length;
    }

    private static final class Token {
        private final String text;
        private final int    start;
        private final int    end;

        private Token(String text, int start, int end) {
            this.text = text;
            this.start = start;
            this.end = end;
        }
    }
}
