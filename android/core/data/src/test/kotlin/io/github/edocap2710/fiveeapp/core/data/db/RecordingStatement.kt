package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.RoomRawQuery
import androidx.sqlite.SQLiteStatement

/** A statement that only records the values bound to it, to inspect a [RoomRawQuery] in unit tests. */
class RecordingStatement : SQLiteStatement {
    private val bound = sortedMapOf<Int, Any?>()

    val args: List<Any?> get() = bound.values.toList()

    override fun bindBlob(
        index: Int,
        value: ByteArray,
    ) {
        bound[index] = value
    }

    override fun bindDouble(
        index: Int,
        value: Double,
    ) {
        bound[index] = value
    }

    override fun bindLong(
        index: Int,
        value: Long,
    ) {
        bound[index] = value
    }

    override fun bindText(
        index: Int,
        value: String,
    ) {
        bound[index] = value
    }

    override fun bindNull(index: Int) {
        bound[index] = null
    }

    override fun getBlob(index: Int): ByteArray = unsupported()

    override fun getDouble(index: Int): Double = unsupported()

    override fun getLong(index: Int): Long = unsupported()

    override fun getText(index: Int): String = unsupported()

    override fun isNull(index: Int): Boolean = unsupported()

    override fun getColumnCount(): Int = 0

    override fun getColumnName(index: Int): String = unsupported()

    override fun getColumnType(index: Int): Int = unsupported()

    override fun step(): Boolean = false

    override fun reset() = Unit

    override fun clearBindings() = bound.clear()

    override fun close() = Unit

    private fun unsupported(): Nothing = throw UnsupportedOperationException("RecordingStatement only records bindings")

    companion object {
        /** The values [query] binds, in parameter order. */
        fun bind(query: RoomRawQuery): List<Any?> =
            RecordingStatement().also { query.getBindingFunction().invoke(it) }.args
    }
}
