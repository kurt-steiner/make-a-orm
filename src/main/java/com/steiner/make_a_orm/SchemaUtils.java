package com.steiner.make_a_orm;

import com.steiner.make_a_orm.table.Table;
import com.steiner.make_a_orm.transaction.Transaction;
import com.steiner.make_a_orm.util.Quote;
import jakarta.annotation.Nonnull;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.*;

public class SchemaUtils {
    // 请自己手动指定创建顺序，这里不进行 依赖解析
    public static void createTables(@Nonnull Table... tables) {
        Connection connection = Transaction.currentConnection();

        try {
            Statement statement = connection.createStatement();
            List<String> sqls = Arrays.stream(tables)
                    .map(SchemaUtils::createStatement)
                    .toList();

            for (String sql: sqls) {
                statement.execute(sql);
            }

        } catch (SQLException exception) {
            throw Errors.CreateTableError.cause(exception);
        }
    }



    public static void dropTables(@Nonnull Table... tables) {
        Connection connection = Transaction.currentConnection();

        try {
            Statement statement = connection.createStatement();
            List<String> tableNames = Arrays.stream(tables)
                    .map(Quote::quoteTable)
                    .toList();

            List<String> sqls = tableNames.stream()
                    .map("drop table if exists %s"::formatted)
                    .toList();

            for (String sql: sqls) {
                statement.execute(sql);
            }
        } catch (SQLException exception) {
            throw Errors.DropTableError.cause(exception);
        }
    }

    @Nonnull
    static String createStatement(@Nonnull Table table) {
        return table.toSQL();
    }
}
