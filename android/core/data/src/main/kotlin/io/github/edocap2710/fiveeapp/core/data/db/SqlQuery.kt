package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.RoomRawQuery

/** SQL text with positional `?` parameters and their values (`String`, `Long` or `Double`). */
internal data class SqlQuery(
    val sql: String,
    val args: List<Any>,
) {
    fun toRoomQuery(): RoomRawQuery =
        RoomRawQuery(sql) { statement ->
            args.forEachIndexed { index, arg ->
                when (arg) {
                    is String -> statement.bindText(index + 1, arg)
                    is Long -> statement.bindLong(index + 1, arg)
                    is Int -> statement.bindLong(index + 1, arg.toLong())
                    is Double -> statement.bindDouble(index + 1, arg)
                    else -> error("Unsupported SQL argument type: ${arg::class}")
                }
            }
        }
}

/** Builds a [SqlQuery], keeping SQL text and arguments in the same order. */
internal class SqlBuilder {
    private val sql = StringBuilder()
    private val args = mutableListOf<Any>()

    /** Appends [text], whose `?` placeholders take [values] in order. */
    fun append(
        text: String,
        vararg values: Any,
    ): SqlBuilder {
        check(text.count { it == '?' } == values.size) { "Placeholder count mismatch in: $text" }
        sql.append(text)
        args.addAll(values)
        return this
    }

    /** Appends `(?, ?, …)` for [values]; an empty collection gives `()`, which SQLite accepts. */
    fun appendList(values: Collection<Any>): SqlBuilder {
        sql.append(values.joinToString(prefix = "(", postfix = ")") { "?" })
        args.addAll(values)
        return this
    }

    fun build(): SqlQuery = SqlQuery(sql.toString(), args.toList())
}
