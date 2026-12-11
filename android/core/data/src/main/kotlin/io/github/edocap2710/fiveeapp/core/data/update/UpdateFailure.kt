package io.github.edocap2710.fiveeapp.core.data.update

/** Why a data update check did not install anything new. */
enum class UpdateFailure {
    /** The server could not be reached or answered with an HTTP error. */
    Network,

    /** The release list or the manifest is malformed or incomplete. */
    InvalidResponse,

    /** The manifest's schema version differs from the app's. */
    SchemaMismatch,

    /** The manifest's build is not newer than the data the app already has. */
    NotNewer,

    /** A downloaded or decompressed file does not have the announced size. */
    SizeMismatch,

    /** A downloaded or decompressed file does not have the announced SHA-256. */
    ChecksumMismatch,

    /** The download does not decompress, or the result is not a readable database. */
    CorruptFile,

    /** The database opens but `PRAGMA user_version`/`meta` disagree with the manifest or Room rejects it. */
    InvalidDatabase,

    /** Not enough free storage for the download and the decompressed database, or writing failed. */
    Storage,
}

/** A check stopped by a §8.2 rule or a transport error; the current database is kept. */
internal class UpdateRejectedException(
    val failure: UpdateFailure,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
