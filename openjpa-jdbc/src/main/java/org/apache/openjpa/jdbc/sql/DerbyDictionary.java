/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.apache.openjpa.jdbc.sql;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import javax.sql.DataSource;

import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.identifier.DBIdentifier.DBIdentifierType;
import org.apache.openjpa.jdbc.kernel.exps.FilterValue;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Sequence;
import org.apache.openjpa.kernel.exps.DateTimeExtractField;
import org.apache.openjpa.util.StoreException;

/**
 * Dictionary for Apache Derby (formerly Cloudscape).
 */
public class DerbyDictionary extends AbstractDB2Dictionary {

    /**
     * The ISO-8601 week of {1}. Derby has neither a week function nor a day number, and
     * TIMESTAMPDIFF counts in the JVM time zone, so a daylight saving change shifts it
     * by a day. The week is therefore computed with integer arithmetic on YEAR, MONTH and
     * DAY in the proleptic Gregorian calendar, which works in any clause:
     * <ul>
     * <li>{@code jan1} modulo 7 is the day of the week of January 1st, 0 being Monday, as
     * January 1st of year 1 is a Monday and 365 is 1 modulo 7.</li>
     * <li>{@code thursday} is the day of the year, counted from 0, of the Thursday of the
     * week of {1}. It is negative when that Thursday is in the previous year, and at least
     * the length of the year when it is in the next one, which the modulo maps to week 1.</li>
     * <li>The week is that day / 7 + 1, or, when that day is negative, the last week of the
     * previous year: 53 if that year begins or ends on a Thursday, otherwise 52.</li>
     * </ul>
     */
    private static final String ISO_WEEK_FUNCTION;

    static {
        String leapYear = "CASE WHEN MOD(YEAR({1}), 4) = 0 AND (MOD(YEAR({1}), 100) <> 0"
                + " OR MOD(YEAR({1}), 400) = 0) THEN 1 ELSE 0 END";
        String jan1 = "(YEAR({1}) - 1 + (YEAR({1}) - 1) / 4 - (YEAR({1}) - 1) / 100 + (YEAR({1}) - 1) / 400)";
        String prevJan1 = "(YEAR({1}) - 2 + (YEAR({1}) - 2) / 4 - (YEAR({1}) - 2) / 100 + (YEAR({1}) - 2) / 400)";
        String dayOfYear =
                "((275 * MONTH({1})) / 9 - (2 - (" + leapYear + ")) * ((MONTH({1}) + 9) / 12)" + " + DAY({1}) - 30)";
        String thursday = "(7 * ((" + jan1 + " + " + dayOfYear + " - 1) / 7) + 3 - " + jan1 + ")";
        ISO_WEEK_FUNCTION = "COALESCE(NULLIF((MOD(" + thursday + ", 365 + (" + leapYear + ")) + 371) / 7 - 52, 0),"
                + " CASE WHEN MOD(" + jan1 + ", 7) = 4 OR MOD(" + prevJan1 + ", 7) = 3 THEN 53 ELSE 52 END)";
    }

    private static final String TABLE_SCHEMAS_SQL =
            "SELECT DISTINCT S.SCHEMANAME FROM SYS.SYSSCHEMAS S, SYS.SYSTABLES T"
                    + " WHERE T.SCHEMAID = S.SCHEMAID AND T.TABLENAME LIKE ? ORDER BY S.SCHEMANAME";

    /**
     * If true, we will shutdown the embedded database when closing
     * the DataSource.
     */
    public boolean shutdownOnClose = true;

    public DerbyDictionary() {
        platform = "Apache Derby";
        validationSQL = "VALUES(1)";
        stringLengthFunction = "LENGTH({0})";
        substringFunctionName = "SUBSTR";
        toUpperCaseFunction = "UPPER(CAST({0} AS VARCHAR(" + varcharCastLength + ")))";
        toLowerCaseFunction = "LOWER(CAST({0} AS VARCHAR(" + varcharCastLength + ")))";

        // Derby name length restriction has been relaxed
        // http://www.archivum.info/derby-dev@db.apache.org/2004-12/msg00270.html
        maxConstraintNameLength = 128;
        maxIndexNameLength = 128;
        maxColumnNameLength = 128;
        maxTableNameLength = 128;

        useGetBytesForBlobs = true;
        useSetBytesForBlobs = true;
        // Derby supports CHAR, so Java char fields are stored as CHAR(1)
        // rather than as their numeric code point. Schemas created by earlier
        // releases need an explicit StoreCharsAsNumbers=true (OPENJPA-3033).
        storeCharsAsNumbers = false;

        allowsAliasInBulkClause = false;
        // DELETE FROM TABLE t0 WHERE t0.COL = ? and
        // UPDATE TABLE t0 SET COL = ? WHERE t0.COL = ?
        allowsTargetAliasInBulkClause = true;
        supportsDeferredConstraints = false;
        supportsParameterInSelect = false;
        supportsSelectForUpdate = true;
        supportsDefaultDeleteAction = false;
        requiresCastForMathFunctions = true;
        requiresCastForComparisons = true;
        requiresCastForExtractOperand = true;
        requiresCastForAverage = true;
        supportsSimpleCaseExpression = false;
        supportsNullUniqueColumn = false;

        supportsComments = true;

        // Derby does still not support 'WITH TIMEZONE' from the SQL92 standard

        fixedSizeTypeNameSet.addAll(Arrays.asList(new String[] {"BIGINT", "INTEGER", "TEXT"}));
        reservedWordSet.addAll(Arrays.asList(new String[] {
            "BOOLEAN",
            "CALL",
            "ENDEXEC",
            "EXPLAIN",
            "FUNCTION",
            "GET_CURRENT_CONNECTION",
            "INOUT",
            "LONGINT",
            "LTRIM",
            "NONE",
            "NVARCHAR",
            "OFF",
            "OUT",
            "RTRIM",
            "SUBSTR",
            "XML",
            "XMLEXISTS",
            "XMLPARSE",
            "XMLSERIALIZE",
            // reserved by Derby, which rejects them as unquoted table, sequence,
            // index, constraint and schema names
            "BIGINT",
            "CURRENT_ROLE",
            "CURSORS",
            "DEFINER",
            "DETERMINISTIC",
            "GETCURRENTCONNECTION",
            "INVOKER",
            "WINDOW",
            "XMLQUERY",
        }));

        // words Derby rejects as unquoted table names; checked with Derby 10.16 against
        // the SQL:2016 and Derby reserved words, the tokens of the Derby grammar and the
        // reserved words of the OpenJPA dictionaries, Derby rejects exactly these words,
        // and the same words as unquoted column names; it rejects all of them as unquoted
        // sequence names as well
        // generated at 2021-05-02T14:07:25.218 via org.apache.openjpa.reservedwords.ReservedWordsIT
        invalidTableWordSet.addAll(Arrays.asList(new String[] {
            "ADD",
            "ALL",
            "ALLOCATE",
            "ALTER",
            "AND",
            "ANY",
            "ARE",
            "AS",
            "ASC",
            "ASSERTION",
            "AT",
            "AUTHORIZATION",
            "AVG",
            "BEGIN",
            "BETWEEN",
            "BIGINT",
            "BIT",
            "BOOLEAN",
            "BOTH",
            "BY",
            "CALL",
            "CASCADE",
            "CASCADED",
            "CASE",
            "CAST",
            "CHAR",
            "CHARACTER",
            "CHARACTER_LENGTH",
            "CHECK",
            "CLOSE",
            "COLLATE",
            "COLLATION",
            "COLUMN",
            "COMMIT",
            "CONNECT",
            "CONNECTION",
            "CONSTRAINT",
            "CONSTRAINTS",
            "CONTINUE",
            "CONVERT",
            "CORRESPONDING",
            "CREATE",
            "CROSS",
            "CURRENT",
            "CURRENT_DATE",
            "CURRENT_ROLE",
            "CURRENT_TIME",
            "CURRENT_TIMESTAMP",
            "CURRENT_USER",
            "CURSOR",
            "DEALLOCATE",
            "DEC",
            "DECIMAL",
            "DECLARE",
            "DEFAULT",
            "DEFERRABLE",
            "DEFERRED",
            "DEFINER",
            "DELETE",
            "DESC",
            "DESCRIBE",
            "DETERMINISTIC",
            "DIAGNOSTICS",
            "DISCONNECT",
            "DISTINCT",
            "DOUBLE",
            "DROP",
            "ELSE",
            "END",
            "END-EXEC",
            "ESCAPE",
            "EXCEPT",
            "EXCEPTION",
            "EXEC",
            "EXECUTE",
            "EXISTS",
            "EXPLAIN",
            "EXTERNAL",
            "FALSE",
            "FETCH",
            "FIRST",
            "FLOAT",
            "FOR",
            "FOREIGN",
            "FOUND",
            "FROM",
            "FULL",
            "FUNCTION",
            "GET",
            "GETCURRENTCONNECTION",
            "GLOBAL",
            "GO",
            "GOTO",
            "GRANT",
            "GROUP",
            "HAVING",
            "HOUR",
            "IDENTITY",
            "IMMEDIATE",
            "IN",
            "INDICATOR",
            "INITIALLY",
            "INNER",
            "INOUT",
            "INPUT",
            "INSENSITIVE",
            "INSERT",
            "INT",
            "INTEGER",
            "INTERSECT",
            "INTO",
            "INVOKER",
            "IS",
            "ISOLATION",
            "JOIN",
            "KEY",
            "LAST",
            "LEADING",
            "LEFT",
            "LIKE",
            "LOWER",
            "LTRIM",
            "MATCH",
            "MAX",
            "MIN",
            "MINUTE",
            "NATIONAL",
            "NATURAL",
            "NCHAR",
            "NEXT",
            "NO",
            "NONE",
            "NOT",
            "NULL",
            "NULLIF",
            "NUMERIC",
            "NVARCHAR",
            "OF",
            "ON",
            "ONLY",
            "OPEN",
            "OPTION",
            "OR",
            "ORDER",
            "OUT",
            "OUTER",
            "OUTPUT",
            "OVERLAPS",
            "PAD",
            "PARTIAL",
            "PREPARE",
            "PRESERVE",
            "PRIMARY",
            "PRIOR",
            "PRIVILEGES",
            "PROCEDURE",
            "PUBLIC",
            "READ",
            "REAL",
            "REFERENCES",
            "RELATIVE",
            "RESTRICT",
            "REVOKE",
            "RIGHT",
            "ROLLBACK",
            "ROWS",
            "RTRIM",
            "SCHEMA",
            "SCROLL",
            "SECOND",
            "SELECT",
            "SESSION_USER",
            "SET",
            "SMALLINT",
            "SOME",
            "SPACE",
            "SQL",
            "SQLCODE",
            "SQLERROR",
            "SQLSTATE",
            "SUBSTR",
            "SUBSTRING",
            "SUM",
            "SYSTEM_USER",
            "TABLE",
            "TEMPORARY",
            "TIMEZONE_HOUR",
            "TIMEZONE_MINUTE",
            "TO",
            "TRAILING",
            "TRANSACTION",
            "TRANSLATE",
            "TRANSLATION",
            "TRIM",
            "TRUE",
            "UNION",
            "UNIQUE",
            "UNKNOWN",
            "UPDATE",
            "UPPER",
            "USER",
            "USING",
            "VALUES",
            "VARCHAR",
            "VARYING",
            "VIEW",
            "WHENEVER",
            "WHERE",
            "WINDOW",
            "WITH",
            "WORK",
            "WRITE",
            "XML",
            "XMLEXISTS",
            "XMLPARSE",
            "XMLQUERY",
            "XMLSERIALIZE",
            "YEAR",
            // end generated.
            // reserved by Derby, but missing from the word list the generated part was tested with
            "CURSORS",
        }));

        // reservedWordSet subset that CANNOT be used as valid column names
        // (i.e., without surrounding them with double-quotes)
        invalidColumnWordSet.addAll(invalidTableWordSet);
        // The following keywords used to be defined as reserved words in the past, but now seem to work
        // we still add them for compat reasons
        invalidColumnWordSet.addAll(Arrays.asList(new String[] {
            "COALESCE", "OVER", "ROW_NUMBER",
        }));
    }

    /**
     * Without a schema name, Derby needs much longer to find the columns of a table if the database has many tables.
     * The schemas that contain the table are therefore looked up first.
     */
    @Override
    public Column[] getColumns(
            DatabaseMetaData meta,
            DBIdentifier catalog,
            DBIdentifier schemaName,
            DBIdentifier tableName,
            DBIdentifier columnName,
            Connection conn)
            throws SQLException {
        if (DBIdentifier.isNull(tableName)
                || !supportsSchemaForGetColumns
                || getSchemaNameForMetadata(schemaName) != null) {
            return super.getColumns(meta, catalog, schemaName, tableName, columnName, conn);
        }

        List<Column> columns = new ArrayList<>();
        for (DBIdentifier schema : findSchemas(tableName, conn)) {
            columns.addAll(Arrays.asList(super.getColumns(meta, catalog, schema, tableName, columnName, conn)));
        }
        return columns.toArray(new Column[0]);
    }

    /**
     * Returns the schemas that contain a table matching the given name pattern.
     */
    private List<DBIdentifier> findSchemas(DBIdentifier tableName, Connection conn) throws SQLException {
        List<DBIdentifier> schemas = new ArrayList<>();
        try (PreparedStatement stmnt = prepareStatement(conn, TABLE_SCHEMAS_SQL)) {
            stmnt.setString(1, getTableNameForMetadata(tableName));
            setQueryTimeout(stmnt, conf.getQueryTimeout());
            try (ResultSet rs = executeQuery(conn, stmnt, TABLE_SCHEMAS_SQL)) {
                while (rs.next()) {
                    schemas.add(fromDBName(rs.getString(1), DBIdentifierType.SCHEMA));
                }
            }
        }
        return schemas;
    }

    /**
     * Derby has no EXTRACT, but a function per field. QUARTER is derived from the
     * month, and WEEK, the ISO-8601 week, is computed arithmetically from the year,
     * month and day.
     */
    @Override
    public String getExtractDateTimeFieldFunction(DateTimeExtractField extField) {
        switch (extField) {
            case QUARTER:
                return "((MONTH({1}) + 2) / 3)";
            case WEEK:
                return ISO_WEEK_FUNCTION;
            default:
                return extField.name() + "({1})";
        }
    }

    @Override
    public void connectedConfiguration(Connection conn) throws SQLException {
        super.connectedConfiguration(conn);
        if (versionEqualOrLaterThan(10, 5)) {
            supportsSelectStartIndex = true;
            supportsSelectEndIndex = true;
        }

        // Derby 10.6 introduced sequence objects (CREATE SEQUENCE and
        // NEXT VALUE FOR). Without a NextSequenceQuery a @SequenceGenerator
        // was backed by a row of the OpenJPA sequence table (OPENJPA-3014),
        // and the schema tool generated no CREATE SEQUENCE for it. A value
        // seen here was configured explicitly and is left alone, together
        // with the ALTER SEQUENCE handling that goes with it.
        if (nextSequenceQuery == null && versionEqualOrLaterThan(10, 6)) {
            nextSequenceQuery = "VALUES (NEXT VALUE FOR {0})";
            // Derby has no ALTER SEQUENCE, so the increment of a sequence
            // cannot be adjusted to the allocation size of its generator. The
            // sequences OpenJPA creates have INCREMENT BY set to the
            // allocation size; NativeJDBCSeq checks the increment of the
            // sequence (getSequenceIncrement) instead of altering it, and
            // only caches values if the increment is large enough.
            disableAlterSeqenceIncrementBy = true;
        }
    }

    /**
     * Derby creates a sequence of type <code>INTEGER</code> unless told
     * otherwise, which runs out at 2^31 - 1. Use <code>BIGINT</code>, as the
     * values are read as longs anyway. Derby accepts the sequence elements in
     * any order, so the clause is appended.
     */
    @Override
    protected String[] buildCreateSequenceSQL(Sequence seq) {
        String[] sql = super.buildCreateSequenceSQL(seq);
        if (sql != null) {
            for (int i = 0; i < sql.length; i++) {
                sql[i] = sql[i] + " AS BIGINT";
            }
        }
        return sql;
    }

    /**
     * Reads the increment of the sequence from <code>SYS.SYSSEQUENCES</code>.
     * Without a schema the sequence is looked up in the current schema, where
     * Derby resolves an unqualified name.
     */
    @Override
    public Long getSequenceIncrement(Connection conn, Sequence seq) throws SQLException {
        if (nextSequenceQuery == null) {
            return null;
        }
        boolean hasSchema = useSchemaName && !DBIdentifier.isNull(seq.getSchemaIdentifier());
        String sql = "SELECT S.INCREMENT FROM SYS.SYSSEQUENCES S, SYS.SYSSCHEMAS SC "
                + "WHERE S.SCHEMAID = SC.SCHEMAID AND S.SEQUENCENAME = ? AND SC.SCHEMANAME = "
                + (hasSchema ? "?" : "CURRENT SCHEMA");
        try (PreparedStatement stmnt = conn.prepareStatement(sql)) {
            stmnt.setString(1, toCatalogName(seq.getIdentifier()));
            if (hasSchema) {
                stmnt.setString(2, toCatalogName(seq.getSchemaIdentifier()));
            }
            try (ResultSet rs = stmnt.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    /**
     * The name of an identifier as Derby stores it in its catalog: an
     * undelimited name in upper case, a delimited one as it is.
     */
    private String toCatalogName(DBIdentifier id) {
        String name = toDBName(id);
        String lead = getLeadingDelimiter();
        String trail = getTrailingDelimiter();
        if (lead != null
                && trail != null
                && name.length() >= lead.length() + trail.length()
                && name.startsWith(lead)
                && name.endsWith(trail)) {
            return name.substring(lead.length(), name.length() - trail.length());
        }
        return name.toUpperCase(Locale.ROOT);
    }

    /**
     * Derby requires the <code>RESTRICT</code> keyword on
     * <code>DROP SEQUENCE</code>.
     */
    @Override
    public String[] getDropSequenceSQL(Sequence seq) {
        return new String[] {"DROP SEQUENCE " + getFullName(seq) + " RESTRICT"};
    }

    /**
     * Derby lists sequences in <code>SYS.SYSSEQUENCES</code>. Without a
     * schema the query is restricted to the current schema, as an unqualified
     * sequence lives there; the <code>SYS</code> schema holds the internal
     * sequences of identity columns, which never belong to the application.
     */
    @Override
    protected String getSequencesSQL(String schemaName, String sequenceName) {
        return getSequencesSQL(DBIdentifier.newSchema(schemaName), DBIdentifier.newSequence(sequenceName));
    }

    @Override
    protected String getSequencesSQL(DBIdentifier schemaName, DBIdentifier sequenceName) {
        if (nextSequenceQuery == null) {
            return null;
        }
        StringBuilder buf = new StringBuilder();
        buf.append("SELECT SC.SCHEMANAME AS SEQUENCE_SCHEMA, ")
                .append("S.SEQUENCENAME AS SEQUENCE_NAME ")
                .append("FROM SYS.SYSSEQUENCES S, SYS.SYSSCHEMAS SC ")
                .append("WHERE S.SCHEMAID = SC.SCHEMAID AND SC.SCHEMANAME <> 'SYS'");
        if (!DBIdentifier.isNull(schemaName)) {
            buf.append(" AND SC.SCHEMANAME = ?");
        } else {
            buf.append(" AND SC.SCHEMANAME = CURRENT SCHEMA");
        }
        if (!DBIdentifier.isNull(sequenceName)) {
            buf.append(" AND UPPER(S.SEQUENCENAME) = UPPER(?)");
        }
        return buf.toString();
    }

    /**
     * Appends a range to the given buffer.
     * <br>
     * A range query is never appended to a subselct clause.
     * <br>
     * If this dictionary supports {@link DBDictionary#supportsSelectStartIndex offset}
     * and {@link DBDictionary#supportsSelectEndIndex limit} on queries then the
     * syntax is <pre>
     * [ OFFSET {start} ROWS ]
     * [ FETCH NEXT {end-start} ROWS ONLY ]
     * </pre>
     * Otherwise, the offset is not used and the syntax is <pre>
     * [ FETCH FIRST {end} ROWS ONLY ]
     * </pre>
     * @param buf the SQL buffer to be appended
     * @param start starting offset. {@code 0} means offset is not used.
     * @param end number of rows to be fetched. {@code Long.MAX_VALUE} means no limit.
     * @param subselect flags if the buffer represents a SQL Subquery clause
     */
    @Override
    protected void appendSelectRange(SQLBuffer buf, long start, long end, boolean subselect) {
        // do not generate FETCH FIRST clause for subselect
        if (subselect) {
            return;
        }
        if (supportsSelectStartIndex && supportsSelectEndIndex) {
            if (isUsingOffset(start)) {
                buf.append(" OFFSET ").append(Long.toString(start)).append(" ROWS ");
            }
            if (isUsingLimit(end)) {
                long rowCount = end - start;
                buf.append(" FETCH NEXT ").append(Long.toString(rowCount)).append(" ROWS ONLY");
            }
        } else if (isUsingLimit(end)) {
            buf.append(" FETCH FIRST ").append(Long.toString(end)).append(" ROWS ONLY");
        }
    }

    /**
     * Derby rejects a VARCHAR without a length, so give the cast written for
     * CAST(... AS STRING) the same length as the other VARCHAR casts of this
     * dictionary.
     */
    @Override
    public String getStringCastTypeName() {
        return "VARCHAR(" + varcharCastLength + ")";
    }

    /**
     * Derby rejects a VARCHAR without a length, so give the casts written for
     * {@link #requiresCastForComparisons} and {@link #requiresCastForMathFunctions}
     * the same length as the other VARCHAR casts of this dictionary.
     */
    @Override
    protected void appendLength(SQLBuffer buf, int type) {
        if (type == Types.VARCHAR) {
            buf.append("(").append(Integer.toString(varcharCastLength)).append(")");
        }
    }

    /**
     * Derby has no LEFT function, so render it with SUBSTR. SUBSTR fails when
     * the length goes past the end of the string, where LEFT returns the whole
     * string, so that case is handled separately.
     */
    @Override
    public void left(SQLBuffer buf, FilterValue str, FilterValue length) {
        buf.append("CASE WHEN LENGTH(");
        appendStringValue(buf, str);
        buf.append(") <= ");
        appendIntegerValue(buf, length);
        buf.append(" THEN ");
        appendStringValue(buf, str);
        buf.append(" ELSE SUBSTR(");
        appendStringValue(buf, str);
        buf.append(", 1, ");
        appendIntegerValue(buf, length);
        buf.append(") END");
    }

    /**
     * Derby has no RIGHT function, so render it with SUBSTR. SUBSTR fails when
     * the start goes before the beginning of the string, where RIGHT returns
     * the whole string, so that case is handled separately.
     */
    @Override
    public void right(SQLBuffer buf, FilterValue str, FilterValue length) {
        buf.append("CASE WHEN LENGTH(");
        appendStringValue(buf, str);
        buf.append(") <= ");
        appendIntegerValue(buf, length);
        buf.append(" THEN ");
        appendStringValue(buf, str);
        buf.append(" ELSE SUBSTR(");
        appendStringValue(buf, str);
        buf.append(", LENGTH(");
        appendStringValue(buf, str);
        buf.append(") - ");
        appendIntegerValue(buf, length);
        buf.append(" + 1) END");
    }

    /**
     * Append a literal or parameter cast to VARCHAR, as Derby cannot infer its
     * type inside LENGTH or SUBSTR, and any other value as is.
     */
    private void appendStringValue(SQLBuffer buf, FilterValue val) {
        if (val.isConstant()) {
            buf.append("CAST(");
            val.appendTo(buf);
            buf.append(" AS VARCHAR(")
                    .append(Integer.toString(varcharCastLength))
                    .append("))");
        } else {
            val.appendTo(buf);
        }
    }

    /**
     * Append a number literal as is and any other value cast to INTEGER, as
     * Derby cannot infer the type of a parameter in these positions.
     */
    private void appendIntegerValue(SQLBuffer buf, FilterValue val) {
        if (val.getValue() instanceof Number) {
            buf.append(Long.toString(toLong(val)));
        } else {
            buf.append("CAST(");
            val.appendTo(buf);
            buf.append(" AS INTEGER)");
        }
    }

    @Override
    public void closeDataSource(DataSource dataSource) {
        super.closeDataSource(dataSource);

        if (!shutdownOnClose) {
            return;
        }

        // as well as closing the DataSource, we also need to
        // shut down the instance if we are using an embedded database, which
        // can only be done by connecting to the same URL with the
        // ";shutdown=true" string appended to the end
        // see: http://db.apache.org/derby/docs/dev/devguide/tdevdvlp40464.html
        if (conf != null
                && conf.getConnectionDriverName() != null
                && conf.getConnectionDriverName().indexOf("EmbeddedDriver") != -1) {
            try {
                DriverManager.getConnection(conf.getConnectionURL() + ";shutdown=true");
            } catch (SQLException e) {
                // we actually expect a SQLException to be thrown here:
                // Derby strangely uses that as a mechanism to report
                // a successful shutdown
            }
        }
    }

    @Override
    public boolean isFatalException(int subtype, SQLException ex) {
        int errorCode = ex.getErrorCode();
        if ((subtype == StoreException.LOCK || subtype == StoreException.QUERY) && errorCode <= 30000) {
            return false;
        }
        return super.isFatalException(subtype, ex);
    }

    /**
     * Applies range calculation on the actual number of rows selected by a
     * {@code COUNT(*)} query. A range query may use either only the limit or
     * both offset and limit based on database dictionary support and
     * accordingly the number of rows in the result set needs to be modified.
     *
     * @param select
     * @param count
     * @return
     */
    @Override
    public int applyRange(Select select, int count) {
        long start = select.getStartIndex();
        long end = select.getEndIndex();
        if (supportsSelectStartIndex) {
            if (start > 0) {
                count -= start;
            }
            if (end != Long.MAX_VALUE) {
                long size = end - start;
                count = (int) Math.min(count, size);
            }
        }
        return count;
    }

    /**
     * Derby doesn't support SQL-2003 'WITH TIMEZONE' nor the respective JDBC types.
     */
    @Override
    public int getPreferredType(int type) {
        switch (type) {
            case Types.TIME_WITH_TIMEZONE:
                return Types.TIME;
            case Types.TIMESTAMP_WITH_TIMEZONE:
                return Types.TIMESTAMP;
            default:
                return type;
        }
    }
}
