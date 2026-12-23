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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.sql.Types;

import org.apache.openjpa.jdbc.conf.JDBCConfiguration;
import org.apache.openjpa.jdbc.conf.JDBCConfigurationImpl;
import org.apache.openjpa.jdbc.identifier.DBIdentifier;
import org.apache.openjpa.jdbc.identifier.DBIdentifierUtilImpl;
import org.apache.openjpa.jdbc.schema.CheckConstraint;
import org.apache.openjpa.jdbc.schema.Column;
import org.apache.openjpa.jdbc.schema.Table;
import org.apache.openjpa.util.UserException;
import org.jmock.Expectations;
import org.jmock.Mockery;
import org.jmock.junit5.JUnit5Mockery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class TestDBDictionaryGeneratedSQL {

    @RegisterExtension
    public Mockery context = new JUnit5Mockery();

    @Test
    void createTableLongNameException() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(mockConfiguration);
        dict.maxTableNameLength = 10;

        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("NameIsTooLong"));

        try {
            dict.getCreateTableSQL(table);
            fail("Expected a UserException");
        } catch (UserException ue) {
            // expected - check message in case a different UserException is thrown.
            assertTrue(ue.getMessage().contains("Table name \"NameIsTooLong\""));
        }
    }

    @Test
    void throwsExceptionWithSchemaSet() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(mockConfiguration);
        dict.maxTableNameLength = 10;

        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("NameIsTooLong"));
        table.setSchemaIdentifier(DBIdentifier.newSchema("IAmASchema"));

        try {
            dict.getCreateTableSQL(table);
            fail("Expected a UserException");
        } catch (UserException ue) {
            // expected - check message in case a different UserException is thrown.
            assertTrue(ue.getMessage().contains("Table name \"IAmASchema.NameIsTooLong\""));
        }
    }

    @Test
    void schemaNameIsNotConsidered() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(mockConfiguration);
        dict.maxTableNameLength = 12;

        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("NameIsRight"));
        table.setSchemaIdentifier(DBIdentifier.newSchema("IAmASchema"));

        String[] sqls = dict.getCreateTableSQL(table);
        assertEquals(1, sqls.length);
        assertTrue(sqls[0].contains("NameIsRight"));
        assertTrue(sqls[0].contains("IAmASchema"));
    }

    @Test
    void overrideProperty() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(mockConfiguration);
        dict.tableLengthIncludesSchema = true;
        dict.maxTableNameLength = 12;

        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("NameIsTooLong"));
        table.setSchemaIdentifier(DBIdentifier.newSchema("IAmASchema"));

        try {
            dict.getCreateTableSQL(table);
            fail("Expected a UserException");
        } catch (UserException ue) {
            // expected - check message in case a different UserException is thrown.
            assertTrue(ue.getMessage().contains("Table name \"IAmASchema.NameIsTooLong\""));
        }
    }

    @Test
    void overridePropertyShortName() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setConfiguration(mockConfiguration);
        dict.tableLengthIncludesSchema = true;
        dict.maxTableNameLength = 18;

        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("NameIsRight"));
        table.setSchemaIdentifier(DBIdentifier.newSchema("schema"));

        String[] sqls = dict.getCreateTableSQL(table);
        assertEquals(1, sqls.length);
        assertTrue(sqls[0].contains("NameIsRight"));
        assertTrue(sqls[0].contains("schema"));
    }

    @Test
    void dropColumnWithDelimiters() {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });

        DBDictionary dict = new DBDictionary();
        dict.setDelimitIdentifiers(true);
        dict.setSupportsDelimitedIdentifiers(true);
        dict.setLeadingDelimiter("`");
        dict.setTrailingDelimiter("`");
        dict.setConfiguration(mockConfiguration);
        Table table = new Table();
        table.setIdentifier(dict.fromDBName("NameIsRight", DBIdentifier.DBIdentifierType.TABLE));

        Column column = new Column(dict.fromDBName("MyColumn", DBIdentifier.DBIdentifierType.COLUMN), table);

        String[] sqls = dict.getDropColumnSQL(column);
        assertEquals(1, sqls.length);
        assertEquals("ALTER TABLE `NameIsRight` DROP COLUMN `MyColumn`", sqls[0]);
    }

    @Test
    void checkConstraintsAndComments() {
        DBDictionary dict = newDictionary(new DBDictionary());
        dict.supportsCommentOn = true;
        Table table = newCheckCommentTable();

        String[] sqls = dict.getCreateTableSQL(table, null);
        assertEquals(3, sqls.length);
        assertEquals(
                "CREATE TABLE CC_ITEM (ID BIGINT, CC_AMOUNT INTEGER, "
                        + "CONSTRAINT CC_MIN_CHK CHECK (CC_AMOUNT >= 0), CHECK (CC_AMOUNT < 1000))",
                sqls[0]);
        assertEquals("COMMENT ON TABLE CC_ITEM IS 'Table ''comment'''", sqls[1]);
        assertEquals("COMMENT ON COLUMN CC_ITEM.CC_AMOUNT IS 'Column comment'", sqls[2]);

        // no comments and no check constraints if the database does not support them
        dict.supportsCommentOn = false;
        dict.supportsCheckConstraints = false;
        sqls = dict.getCreateTableSQL(table, null);
        assertEquals(1, sqls.length);
        assertEquals("CREATE TABLE CC_ITEM (ID BIGINT, CC_AMOUNT INTEGER)", sqls[0]);
    }

    @Test
    void checkConstraintNameAfter() {
        DBDictionary dict = newDictionary(new DBDictionary());
        dict.constraintNameMode = DBDictionary.CONS_NAME_AFTER;
        String[] sqls = dict.getCreateTableSQL(newCheckCommentTable());
        assertTrue(sqls[0].contains("CHECK (CC_AMOUNT >= 0) CONSTRAINT CC_MIN_CHK"), sqls[0]);
    }

    @Test
    void checkConstraintNameTooLong() {
        DBDictionary dict = newDictionary(new DBDictionary());
        dict.maxConstraintNameLength = 5;
        for (String mode : new String[] {DBDictionary.CONS_NAME_BEFORE, DBDictionary.CONS_NAME_AFTER}) {
            dict.constraintNameMode = mode;
            UserException ue = assertThrows(
                    UserException.class, () -> dict.getCreateTableSQL(newCheckCommentTable()), "mode " + mode);
            assertTrue(ue.getMessage().contains("CC_MIN_CHK"), ue.getMessage());
        }
    }

    @Test
    void solidDBCheckConstraints() {
        DBDictionary dict = newDictionary(new SolidDBDictionary());
        String[] sqls = dict.getCreateTableSQL(newCheckCommentTable(), null);
        assertTrue(
                sqls[0].contains("CONSTRAINT CC_MIN_CHK CHECK (CC_AMOUNT >= 0), CHECK (CC_AMOUNT < 1000)) STORE"),
                sqls[0]);
    }

    @Test
    void duplicateCheckConstraintsAreWrittenOnce() {
        DBDictionary dict = newDictionary(new DBDictionary());
        Table table = newCheckCommentTable();
        Column other = table.addColumn(DBIdentifier.newColumn("CC_OTHER"));
        other.setType(Types.INTEGER);
        other.addCheckConstraint(new CheckConstraint(DBIdentifier.NULL, "CC_AMOUNT < 1000", null));
        String[] sqls = dict.getCreateTableSQL(table);
        assertEquals(
                sqls[0].indexOf("CHECK (CC_AMOUNT < 1000)"), sqls[0].lastIndexOf("CHECK (CC_AMOUNT < 1000)"), sqls[0]);
    }

    @Test
    void mySQLInlineComments() {
        DBDictionary dict = new MySQLDictionary();
        dict.setConfiguration(new JDBCConfigurationImpl(false));
        String[] sqls = dict.getCreateTableSQL(newCheckCommentTable(), null);
        assertEquals(1, sqls.length);
        assertTrue(sqls[0].contains("CC_AMOUNT INTEGER COMMENT 'Column comment'"), sqls[0]);
        assertTrue(sqls[0].endsWith(" COMMENT = 'Table ''comment'''"), sqls[0]);
        assertTrue(sqls[0].contains("CONSTRAINT CC_MIN_CHK CHECK (CC_AMOUNT >= 0)"), sqls[0]);
    }

    private DBDictionary newDictionary(DBDictionary dict) {
        final JDBCConfiguration mockConfiguration = context.mock(JDBCConfiguration.class);
        final DBIdentifierUtilImpl idImpl = new DBIdentifierUtilImpl();

        context.checking(new Expectations() {
            {
                allowing(mockConfiguration).getIdentifierUtilInstance();
                will(returnValue(idImpl));

                allowing(mockConfiguration);
            }
        });
        dict.setConfiguration(mockConfiguration);
        return dict;
    }

    private static Table newCheckCommentTable() {
        Table table = new Table();
        table.setIdentifier(DBIdentifier.newTable("CC_ITEM"));
        table.setComment("Table 'comment'");
        table.addCheckConstraint(new CheckConstraint(DBIdentifier.newConstraint("CC_MIN_CHK"), "CC_AMOUNT >= 0", null));

        Column id = table.addColumn(DBIdentifier.newColumn("ID"));
        id.setType(Types.BIGINT);
        Column amount = table.addColumn(DBIdentifier.newColumn("CC_AMOUNT"));
        amount.setType(Types.INTEGER);
        amount.setComment("Column comment");
        amount.addCheckConstraint(new CheckConstraint(DBIdentifier.NULL, "CC_AMOUNT < 1000", null));
        return table;
    }
}
