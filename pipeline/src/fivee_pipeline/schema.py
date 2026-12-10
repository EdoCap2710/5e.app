"""SQLite DDL of the shipped database (data-format §3.2), the single place it is defined.

Statements use Room's formatting (one line, backticks, `index_<table>_<cols>` names) so they can
be compared verbatim with the app's exported Room schema.
"""

SCHEMA_VERSION = 1
"""`PRAGMA user_version`, `meta.schema_version` and Room `@Database(version)`."""

TABLES: tuple[str, ...] = (
    "CREATE TABLE IF NOT EXISTS `entry` ("
    "`pk` INTEGER NOT NULL, `id` TEXT NOT NULL, `kind` TEXT NOT NULL, `name` TEXT NOT NULL, "
    "`source` TEXT NOT NULL, `page` INTEGER, `edition` TEXT NOT NULL, `parent_id` TEXT, "
    "`subtitle` TEXT, `flags` INTEGER NOT NULL, `header` TEXT NOT NULL, `facets` TEXT NOT NULL, "
    "`body` TEXT NOT NULL, PRIMARY KEY(`pk`))",
    "CREATE VIRTUAL TABLE IF NOT EXISTS `entry_fts` USING FTS4("
    "`name` TEXT NOT NULL, `body_text` TEXT NOT NULL, tokenize=unicode61)",
    "CREATE TABLE IF NOT EXISTS `entry_facet` ("
    "`entry_pk` INTEGER NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, `num` REAL, "
    "PRIMARY KEY(`entry_pk`, `key`, `value`))",
    "CREATE TABLE IF NOT EXISTS `reprint` ("
    "`old_pk` INTEGER NOT NULL, `new_pk` INTEGER NOT NULL, PRIMARY KEY(`old_pk`, `new_pk`))",
    "CREATE TABLE IF NOT EXISTS `link` ("
    "`from_pk` INTEGER NOT NULL, `to_pk` INTEGER NOT NULL, PRIMARY KEY(`from_pk`, `to_pk`))",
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
    "CREATE INDEX IF NOT EXISTS `index_entry_facet_key_value` ON `entry_facet` (`key`, `value`)",
    "CREATE INDEX IF NOT EXISTS `index_entry_facet_key_num` ON `entry_facet` (`key`, `num`)",
    "CREATE INDEX IF NOT EXISTS `index_reprint_new_pk` ON `reprint` (`new_pk`)",
    "CREATE INDEX IF NOT EXISTS `index_link_to_pk` ON `link` (`to_pk`)",
)

STATEMENTS: tuple[str, ...] = TABLES + INDICES
"""Every DDL statement, in execution order."""
