# 思路总揽

## 问题描述

假设有如下数据表(PostgreSQL 方言)

```sql
create table if not exists "users" (
    "id" serial primary key,
    "username" character varying(50) not null,
    "password" character varying(50) not null,
    "email" character varying(100),
    "age" integer,
    "create-time" timestamp default current_timestamp
);
```

现在我想要插入数据，在 **SQL** 中，我这样写

```sql
insert into "users" ("username", "password", "email", "age")
values
    ('张三', 'zhangsan123', 'zhangsan@example.com', 25),
    ('李四', 'lisi456', 'lisi@example.com', 30),
    ('王五', 'wangwu789', 'wangwu@example.com', 28);
```

在 **JDBC** 中，我这样写

```java
String sql = "INSERT INTO users (username, password, email, age) " +
             "VALUES ('张三', 'zhangsan123', 'zhangsan@example.com', 25)," + 
            "('李四', 'lisi456', 'lisi@example.com', 30)," +
            "('王五', 'wangwu789', 'wangwu@example.com', 28)"
Statement stmt = connection.createStatement();
int affectedRows = stmt.executeUpdate(sql);
System.out.println("插入了 " + affectedRows + " 行数据");
```

这本质上还是写 **SQL** 语句，而且使用 `Statement` 时，有可能完全不知道类型，只是在插入字符串，很容易造成 **SQL 注入**  
那换成 **PreparedStatement** 呢？

```java
String sql = "INSERT INTO users (username, password, email, age) VALUES (?, ?, ?, ?)";
PreparedStatement pstmt = connection.prepareStatement(sql);

// 设置参数
pstmt.setString(1, "赵六");
pstmt.setString(2, "zhaoliu123");
pstmt.setString(3, "zhaoliu@example.com");
pstmt.setInt(4, 32);

int affectedRows = pstmt.executeUpdate();
```

这样类型就能参与到插入数据中了，并且不需要将数据先转成字符串，再进行插入  
但是这里还有一个问题，我们知道，`username` 字段可以用 `java.lang.String` 类型插入，但其实，我们这样调用也是没问题的

```java
pstmt.setInt(1, 1);
```

这段代码会通过编译，并且只有在运行到这段代码时才会报错，也就是说，这段代码是基于 运行时 的，其类型检查 几乎没有  
这就好像，某个色情网站问题是否大于18岁，你只有15岁，为了你的下半身，你点击 "我大于18岁" ，这个限制措施 就好像 没有限制 一样

## 核心思想: 定义抽象泛型 `Column<T>`

那我们该如何改进这个做法呢？  
我们用一个抽象泛型类 `Column<T>` 来表示一个字段，在上述例子中

1. `username`, `password`, `email` 可以看作 `Column<String>`
2. `age` 可以看作 `Column<Integer>`
3. `create-time` 可以看作 `Column<java.time.LocalDateTime>`

我们规定，对 `Column<T>` 插入数据时，只能使用 `T` 类型的数据，用 java 表述，应该是

```java
public abstract class Column<T> {
    public abstract void write(@Nonnull T value) throws SQLException;
}
```

但是，这个 `Column` 只是用作描述，操作数据还是得用到 `PreparedStatement`，并且 `Column` 在插入数据时，他的顺序不唯一，以 "username" 字段为例，插入时，可能是

```sql
insert into "users" ("username", "email")
```

也可能是

```sql
insert into "users" ("email", "username")
```

他的索引位置不唯一，应该将定义改为

```java
public abstract void write(@Nonnull PreparedStatement statement, int index, @Nonnull T value) throws SQLException;
```

在后续我们会引入 `InsertStatement` 来表示插入操作，对 "username" 字段插入数据，可以表述为

```java
public class InsertStatement {
    public <T> void set(@Nonnull Column<T> column, @Nullable T value)
}
```

```java
// Column<String> username
insertStatement.set(username, "hello");
```

## 除了字段 Column，还有个东西叫做 Key/键

上述我们大略讲了一下 字段的描述，我们注意到这个字段

```sql
"id" serial primary key,
```

在 mysql 中，他应该是

```sql
`id` int auto_increment primary key
```

`serial` 这个字段类型，其实是 PostgreSQL 中对于 无符号整数(32位) + 自增 的简称

如果我们写的规范点，整个 sql 语句是

```sql
create table if not exists "users" (
    "id" serial not null,
    "username" character varying(50) not null,
    "password" character varying(50) not null,
    "email" character varying(100),
    "age" integer,
    "create-time" timestamp default current_timestamp,

    primary key ("id")
);
```

可以看到，我们是先声明了字段，再声明了 主键，那外键呢？  
我们假设有一个 存储这个用户 成绩的表 "scores"

```sql
create table if not exists "scores" (
    "id" serial not null,
    "score-math" integer not null,
    "score-english" integer not null,
    "score-physics" integer not null,

    check ("score-math" between 0 and 100),
    check ("score-english" between 0 and 100),
    check ("score-physics" between 0 and 100),
    primary key ("id")
);
```

我们创建一个外键去引用他

```sql
create table if not exists "users" (
    "id" serial not null,
    "username" character varying(50) not null,
    "password" character varying(50) not null,
    "email" character varying(100),
    "age" integer,
    "score-id" integer not null,
    "create-time" timestamp default current_timestamp,

    primary key ("id"),
    foreign key ("score-id") references "scores" ("id")
);
```

可以看到，我们也是先声明了 外键字段，再声明了外键引用，同时注意 外键字段 与 引用字段 类型一致  
其实还有一种特殊的主键--复合主键，指用 两个或多个 字段组合在一起，用作表的主键

在项目中，我们打算用组合的方式去表示 一个字段是 表的主键/外键，比如说

```java
public class PrimaryKey<T extends Column<?>> {
    @Nonnull
    public T fromColumn; // 用 `fromColumn` 作为主键
}

public class ForeignKey<T extends Column<?>> {
    @Nonnull
    public T referenceColumn; // 用 `referenceColumn` 作为 被引用的字段
}
```

并将 主键和 多个外键放到 表的声明中

```java
public class Table {
    @Nonnull
    public PrimaryKey<?> primaryKey;

    @Nonnull
    public List<ForeignKey<?>> foreignKeys;
}
```

## 数据查询如何描述

上述 我们讨论了 字段的描述 和 键的描述，接下来我们看看如何查询数据  
在 SQL 中，我们想查询数据时，会写

```sql
select
    ("id", "username", "age") from "users" 
where
    "age" > 10 and "age" < 100
order by "age" desc
limit 10 
offset 30;
```

可以看到，对一个表进行简单的查询操作时，有

1. 表的字段切片 slice，即 ("id", "username", "age")
2. 表的名称
3. 查询条件，用 `where` 指定

这样得到一个数据集后，我们又可以对这个数据集进行

1. 排序 order
2. 限制结果数量 limit
3. 跳过一些结果 offset

## 数据修改如何操作

## 我们的步骤