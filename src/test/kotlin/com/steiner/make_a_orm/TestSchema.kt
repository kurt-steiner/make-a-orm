package com.steiner.make_a_orm

import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.Index
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.jupiter.api.Test

private object Customers: IntIdTable("customers") {
    val name = text("name")
    val email = text("email")
}

private object Orders: IntIdTable("orders") {
    val customerId = integer("customer_id")
    val product = text("product")
    val amount = integer("amount")
}

class TestSchema {
    val resource = javaClass.classLoader.getResourceAsStream("environment.yaml") ?: error("cannot find environment.yaml")
    val environment = Environment.loadFrom(resource)
    val database = Database.connect(url = environment.url, user = environment.username!!, password = environment.password!!)

    @Test
    fun testSchema() {
        transaction(database) {
            /**
             * alter table
             * 1. index
             * 2. foreign key
             */
        }
    }
}