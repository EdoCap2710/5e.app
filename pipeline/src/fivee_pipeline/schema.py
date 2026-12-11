"""SQLite DDL of the shipped database (data-format §3.2), the single place it is defined.

Statements use Room's formatting (one line, backticks, `index_<table>_<cols>` names) so they can
be compared verbatim with the app's exported Room schema. `WITHOUT ROWID` tables have no secondary
index: Room 3.0.3 reads one with the primary key columns SQLite appends and rejects the file.
"""

SCHEMA_VERSION = 2
"""`PRAGMA user_version`, `meta.schema_version` and Room `@Database(version)`."""

JSON_DICTIONARY_KEY = "json_dictionary"
"""`meta` key of the base64 dictionary of the compressed JSON columns (§3.5)."""

TABLES: tuple[str, ...] = (
    "CREATE TABLE IF NOT EXISTS `entry` ("
    "`pk` INTEGER NOT NULL, `id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, "
    "`source` TEXT NOT NULL, `page` INTEGER, `edition` TEXT NOT NULL, `parent_id` TEXT, "
    "`subtitle` TEXT, `flags` INTEGER NOT NULL, `header` BLOB NOT NULL, `facets` BLOB NOT NULL, "
    "`body` BLOB NOT NULL, PRIMARY KEY(`pk`))",
    "CREATE VIRTUAL TABLE IF NOT EXISTS `entry_fts` USING FTS4("
    "`name` TEXT NOT NULL, `body` TEXT NOT NULL, tokenize=unicode61, content=`entry`, "
    "matchinfo=fts3)",
    "CREATE TABLE IF NOT EXISTS `entry_facet` ("
    "`entry_pk` INTEGER NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `num` REAL, "
    "PRIMARY KEY(`key`, `entry_pk`, `value`)) WITHOUT ROWID",
    "CREATE TABLE IF NOT EXISTS `reprint` ("
    "`old_pk` INTEGER NOT NULL, `new_pk` INTEGER NOT NULL, PRIMARY KEY(`old_pk`, `new_pk`))",
    "CREATE TABLE IF NOT EXISTS `link` ("
    "`from_pk` INTEGER NOT NULL, `to_pk` INTEGER NOT NULL, PRIMARY KEY(`to_pk`, `from_pk`)) "
    "WITHOUT ROWID",
    "CREATE TABLE IF NOT EXISTS `source` ("
    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `abbreviation` TEXT NOT NULL, "
    "`edition` TEXT NOT NULL, `published` TEXT, `group_name` TEXT NOT NULL, "
    "`is_adventure` INTEGER NOT NULL, `entry_count` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE TABLE IF NOT EXISTS `meta` ("
    "`key` TEXT NOT NULL, `value` TEXT NOT NULL, PRIMARY KEY(`key`))",
)

INDICES: tuple[str, ...] = (
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_entry_id` ON `entry` (`id`)",
    "CREATE INDEX IF NOT EXISTS `index_entry_kind_name` ON `entry` (`kind`, `name`)",
    "CREATE INDEX IF NOT EXISTS `index_entry_source` ON `entry` (`source`)",
    "CREATE INDEX IF NOT EXISTS `index_entry_parent_id` ON `entry` (`parent_id`)",
    "CREATE INDEX IF NOT EXISTS `index_reprint_new_pk` ON `reprint` (`new_pk`)",
)

STATEMENTS: tuple[str, ...] = TABLES + INDICES
"""Every DDL statement, in execution order.

Room's content-sync triggers of `entry_fts` are not created: the database is read-only, and Room
adds them itself (`CREATE TRIGGER IF NOT EXISTS`) every time it opens the file.
"""
