package com.github.pagehelper.parser;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParser;
import net.sf.jsqlparser.parser.CCJSqlParserConstants;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.parser.ParseException;
import net.sf.jsqlparser.parser.Token;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.select.Select;

import java.util.ServiceLoader;

public class SqlParserUtil {

    private static final SqlParser SQL_PARSER;

    static {
        SqlParser temp = null;
        ServiceLoader<SqlParser> loader = ServiceLoader.load(SqlParser.class);
        for (SqlParser sqlParser : loader) {
            temp = sqlParser;
            break;
        }
        if (temp == null) {
            temp = SqlParser.DEFAULT;
        }
        SQL_PARSER = temp;
    }

    public static Statement parse(String statementReader) {
        try {
            return SQL_PARSER.parse(statementReader);
        } catch (JSQLParserException | ParseException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 将前导 WITH 写入分页 SQL，返回需要包裹的查询原文。无需拆分时返回原 SQL。
     */
    public static String appendWithPrefix(StringBuilder builder, String sql) {
        int start = skipTrivia(sql);
        if (!sql.regionMatches(true, start, "WITH", 0, 4) || start + 4 == sql.length()
                || Character.isJavaIdentifierPart(sql.charAt(start + 4)) || sql.charAt(start + 4) == '#') {
            return sql;
        }
        int end;
        try {
            end = findWithEnd(sql);
        } catch (ParseException | RuntimeException e) {
            return sql;
        }
        if (end <= 0 || end >= sql.length() || sql.charAt(end - 1) != ')') {
            return sql;
        }
        builder.append(sql, 0, end).append(' ');
        return sql.substring(end);
    }

    private static int findWithEnd(String sql) throws ParseException {
        CCJSqlParser parser = CCJSqlParserUtil.newParser(sql);
        parser.withSquareBracketQuotation(true);
        boolean useDefault = SQL_PARSER == SqlParser.DEFAULT;
        Token token = parser.getToken(0);
        Statement statement = useDefault ? parser.Statement() : parse(sql);
        if (!(statement instanceof Select)) {
            return 0;
        }
        Select select = (Select) statement;
        if (select.getWithItemsList() == null || select.getWithItemsList().isEmpty()) {
            return 0;
        }
        int remaining = select.getWithItemsList().size();
        int depth = 0;
        boolean afterAs = false;
        while (remaining > 0) {
            token = useDefault ? token.next : parser.getNextToken();
            if (token == null || token.kind == CCJSqlParserConstants.EOF) {
                return 0;
            }
            if (!useDefault && token.image.contains("\\'")) {
                return 0;
            }
            if (depth == 0 && "AS".equalsIgnoreCase(token.image)) {
                afterAs = true;
            } else if ("(".equals(token.image)) {
                depth++;
            } else if (")".equals(token.image)) {
                depth--;
                if (depth == 0 && afterAs) {
                    remaining--;
                    afterAs = false;
                }
            }
        }
        Token body = useDefault ? token.next : parser.getNextToken();
        if (body == null || !("SELECT".equalsIgnoreCase(body.image)
                || "VALUES".equalsIgnoreCase(body.image) || "(".equals(body.image))) {
            return 0;
        }
        return token.absoluteEnd - 1;
    }

    private static int skipTrivia(String sql) {
        int offset = 0;
        while (offset < sql.length()) {
            if (Character.isWhitespace(sql.charAt(offset))) {
                offset++;
            } else if (sql.startsWith("/*", offset)) {
                int end = sql.indexOf("*/", offset + 2);
                offset = end < 0 ? sql.length() : end + 2;
            } else if (sql.startsWith("--", offset)) {
                offset += 2;
                while (offset < sql.length() && sql.charAt(offset) != '\r' && sql.charAt(offset) != '\n') {
                    offset++;
                }
            } else {
                break;
            }
        }
        return offset;
    }
}
