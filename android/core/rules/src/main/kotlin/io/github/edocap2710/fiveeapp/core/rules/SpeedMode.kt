package io.github.edocap2710.fiveeapp.core.rules

/** The ways to move besides walking, in the order stat blocks list them. */
enum class SpeedMode(
    val id: String,
) {
    Burrow("burrow"),
    Climb("climb"),
    Fly("fly"),
    Swim("swim"),
    ;

    companion object {
        /** The mode with this [id] (`fly`), or null. */
        fun fromId(id: String): SpeedMode? = entries.firstOrNull { it.id == id }
    }
}
