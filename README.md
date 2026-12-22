# Make A ORM

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

## 介绍

写这个项目，其实是对mybatis的不满，并用自己的理解，参考 Kotlin Exposed 框架，用Java和自己的理解写了一个ORM出来

## 已经实现的字段，类型对照

日期类型

|column字段类型|Java类型|对应JDBC类型|
|:--|:--|:--|
|`DateColumn`|`LocalDate`| `Types.DATE`|
|`TimeColumn`|`LocalTime`| `Types.TIME`|
|`TimestampColumn`| |`LocalDateTime`| `Types.TIMESTAMP` |

数字类型
|column字段类型|Java类型|对应JDBC类型|
|:--|:--|:--|
|`BigIntColumn`|`Long`|`Types.BIGINT`|
|`DecimalColumn`|`BigDecimal`| `Types.DECIMAL`|
|`DoubleColumn`|`Double`| `Types.DOUBLE` |
|`FloatColumn`|`Float`| `Types.FLOAT` |
|`IntegerColumn`|`Integer`| `Types.INTEGER` |
|`SmallIntColumn`|`Short`| `Types.SMALLINT` |
|`TinyIntColumn`|`Byte`| `Types.TINYINT` |

字符串类型
|column字段类型|Java类型|对应JDBC类型|
|:--|:--|:--|
|`CharacterColumn`|`String`| `Types.CHAR`|
|`CharacterVaryingColumn`|`String`| `Types.VARCHAR` |
|`TextColumn`|`String`| `Types.LONGNVARCHAR` |


## 用法

### 连接数据库

```java
import com.steiner.make_a_orm.database.Database;

Database database = Database.builder(builder -> {
    builder.driver = new Driver();
    builder.url = environment.url;
    builder.username = environment.username;
    builder.password = environment.password;
});
```

其中`Database`的结构是

```java
private Database(@Nonnull java.sql.Driver driver, @Nonnull String url, @Nullable String username, @Nullable String password)
```

### 声明数据表


```java
import com.steiner.make_a_orm.table.impl.IntIdTable;
import com.steiner.make_a_orm.vendor.dialect.Dialects;

class Employees2 extends IntIdTable {
    public final TextColumn name;
    public final TextColumn department;
    public final DecimalColumn salary;

    public Employees2() {
        // 指定表名和数据库方言
        super("employees2", Dialects.PostgreSQL);

        name = text("name"); // 字段名 "name"
        department = text("department"); // 字段名 "department"
        salary = decimal("salary", 10, 2); // 字段名 "salary"
    }
}
```

在这个示例中，表的主键类型是`integer`，并且主键名默认是`id`，你也可以调用\
`super("employees2", "myidname", Dialects.PostgreSQL)` 来指定主键名


你也可以在表中**声明外键**，添加唯一限制，添加检查限制

```java
var Scores = new IntIdTable("scores", Dialects.PostgreSQL) {
    public final IntegerColumn score = integer("score").uniqueIndex()
            .check("check_score", column -> column.greaterEq(0)
                    .and(column.lessEq(100)));
};

var Users = new IntIdTable("users", Dialects.PostgreSQL) {
    public final CharacterVaryingColumn name = characterVarying("name", 50);
    public final CharacterVaryingColumn password = characterVarying("password", 50);
    public final ForeignKey<IntegerColumn> score = reference("score", Scores.score);
};
```

你也可以声明**联合主键**

```java
class Users extends Table {
    public final CharacterVaryingColumn name;
    public final CharacterVaryingColumn password;
    public final ForeignKey<IntegerColumn> score;

    public Users() {
        super("users", Dialects.PostgreSQL);
        this.name = characterVarying("name", 50);
        this.password = characterVarying("password", 50);
        this.score = reference("score", Scores.score);
        // primaryKey(name, password);
    }

    @Override
    public @Nullable PrimaryKey primaryKey() {
        return new PrimaryKey.Composite(name, password);
    }
}
```

你也可以在声明时为字段添加默认值

```java
class NumberCollectionTable extends IntIdTable {
    public IntegerColumn column1 = integer("integer").withDefault(1);
    public DoubleColumn column2 = float64("double").withDefault(1.1);
    public SmallIntColumn column3 = smallint("short").withDefault((short) 1);
    public TinyIntColumn column4 = tinyint("byte").withDefault((byte) 2);

    public NumberCollectionTable() {
        super("numbers", Dialects.PostgreSQL);
    }
}

```

**需要注意的是**，每个字段声明是都是默认**非空**的，如何要让字段可空，可以这样声明

```java
public IntegerColumn column1 = integer("integer").nullable();
```


### 执行创建表

在执行时，需要连接数据库事务才能执行操作

```java
import com.steiner.make_a_orm.transaction.Transaction;

Employees2 employees = new Employees2();

Transaction.transaction(database, () -> {
    SchemaUtils.createTables(employees);
});
```

### 执行删除表

```java
Transaction.transaction(database, () -> {
    SchemaUtils.dropTables(employees);
});
```

### 执行插入操作

```java
Transaction.transaction(database, () -> {
    employees.insert(statement -> {
        statement.set(employees.name, "Alice");
        statement.set(employees.department, "Engineering");
        statement.set(employees.salary, new BigDecimal("8000.00"));
    });

    employees.insert(statement -> {
        statement.set(employees.name, "Bob");
        statement.set(employees.department, "Engineering");
        statement.set(employees.salary, new BigDecimal("9000.00"));
    });

    employees.insert(statement -> {
        statement.set(employees.name, "Charlie");
        statement.set(employees.department, "Marketing");
        statement.set(employees.salary, new BigDecimal("6000.00"));
    });
});
```

在执行插入操作时，如果指定了**自增主键**字段，那会抛出错误，例如以下的例子就会抛出错误

```java
employees.insert(statement -> {
    statement.set(employees.id, 1); // throws an error here
    statement.set(employees.name, "Charlie");
    statement.set(employees.department, "Marketing");
    statement.set(employees.salary, new BigDecimal("6000.00"));
});
```

### 执行查询操作

指定查询字段

```java
Transaction.transaction(database, () -> {
    employees.select(employees.department, employees.salary)
            .stream()
            .forEach(resultRow -> {
                String department = resultRow.get(employees.department);
                BigDecimal salary = resultRow.get(employees.salary);

                System.out.println("department: %s, salary: %s".formatted(department, salary));
            });
});
```

也可以一股脑查询所有字段

```java
Transaction.transaction(database, () -> {
    employees.selectAll()
            .stream()
            .forEach(resultRow -> {
                String department = resultRow.get(employees.department);
                BigDecimal salary = resultRow.get(employees.salary);

                System.out.println("department: %s, salary: %s".formatted(department, salary));
            });
});
```

添加条件查询语句




```java
Transaction.transaction(database, () -> {
numbers.selectAll().where(numbers.column1.less(8)).stream().forEach(resultRow -> {
        Integer column1 = resultRow.get(numbers.column1);
        Double column2 = resultRow.get(numbers.column2);
        Short column3 = resultRow.get(numbers.column3);
        Byte column4 = resultRow.get(numbers.column4);

        System.out.println("%s %s %s %s".formatted(column1, column2, column3, column4));
    });
});

```
或者是
```java
Transaction.transaction(database, () -> {
    // search with where combination
    WhereStatement whereStatement = numbers.column1.greater(5).and(numbers.column2.less(10.0));
    numbers.selectAll().where(whereStatement).stream().forEach(resultRow -> {
        Integer column1 = resultRow.get(numbers.column1);
        Double column2 = resultRow.get(numbers.column2);
        Short column3 = resultRow.get(numbers.column3);
        Byte column4 = resultRow.get(numbers.column4);

        System.out.println("%s %s %s %s".formatted(column1, column2, column3, column4));
    });
});
```


### 执行聚合查询操作

`sum`和`avg`

```java
Transaction.transaction(database, () -> {
    employees.select(employees.department, employees.salary.sum(), employees.salary.avg(2))
        .groupBy(employees.department)
        .stream()
        .forEach(resultRow -> {
            String department = resultRow.get(employees.department);
            BigDecimal sum = resultRow.get(employees.salary.sum());
            BigDecimal avg = resultRow.get(employees.salary.avg());

            System.out.println("department: %s, sum: %s, avg: %s".formatted(department, sum, avg));
        });
})
```

`min`,`max`,`count`

```java
Transaction.transaction(database, () -> {
    employees.select(employees.department, employees.salary.min(), employees.salary.max(), employees.salary.sum(), employees.salary.avg(), employees.department.count())
        .groupBy(employees.department)
        .stream()
        .forEach(resultRow -> {
            String department = resultRow.get(employees.department);
            BigDecimal sum = resultRow.get(employees.salary.sum());
            BigDecimal avg = resultRow.get(employees.salary.avg(2));
            BigDecimal max = resultRow.get(employees.salary.max());
            BigDecimal min = resultRow.get(employees.salary.min());
            long count = resultRow.get(employees.department.count());
            System.out.println("count: %s, department: %s, sum: %s, avg: %s, max: %s, min: %s".formatted(count, department, sum, avg, max, min));
        });
});
```

### 执行join查询

```java
var Customers = new IntIdTable("customers", Dialects.PostgreSQL) {
    public final TextColumn name = text("name");
    public final TextColumn email = text("email");
};

var Orders = new IntIdTable("orders", Dialects.PostgreSQL) {
    public final IntegerColumn customerId = integer("customer_id");
    public final TextColumn product = text("product");
    public final IntegerColumn amount = integer("amount");
};

Transaction.transaction(database, () -> {
    Orders.leftJoin(Customers, Orders.customerId, Customers.id())
            .select(Orders.id(), Customers.name, Orders.product, Orders.amount)
            .stream()
            .forEach(resultRow -> {
                System.out.println("order id: %s, customer name: %s, order amount: %s"
                    .formatted(resultRow.get(Orders.id()), 
                        resultRow.getOrNull(Customers.name), 
                        resultRow.get(Orders.amount)));
            });
});
```

### 执行修改操作


```java
NumberCollectionTable numbers = new NumberCollectionTable();

Transaction.transaction(database, () -> {
    numbers.update(statement -> {
        statement.plus(employees., 1); // 修改操作

        statement.where(numbers.id().equal(1)); // 条件子句
    });
});
```

### 执行删除操作

对表`numbers`，删除主键在`18,19,20`中的表项

```java
Transaction.transaction(database, () -> {
    numbers.delete(statement -> {
        statement.where(numbers.id().inList(List.of(18, 19, 20)));
    });
});
```

## 补充: 已经实现的字段查询函数

+ `between`
+ `compare`
  + `greater`
  + `greaterEq`
  + `less`
  + `lessEq`
+ `equal`
  + `equal`
  + `notEqual`
+ `inList`
+ `like`
+ `isNull`
+ `isNotNull`

如何使用？\
对以一个字段`column`，可以在`where`子句中写 `where(column.between(0, 100))`
## 更多细节

更多实现细节和详情请看[overview](./docs/overview.typ)