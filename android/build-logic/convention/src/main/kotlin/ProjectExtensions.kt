import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** SDK levels shared by every Android module. */
internal object AndroidConfig {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2
    const val MIN_SDK = 26
    const val TARGET_SDK = 37
    val javaVersion: JavaVersion = JavaVersion.VERSION_17
}

/** Base package of every module; the namespace of `:a:b` is `<this>.a.b`. */
internal const val BASE_PACKAGE = "io.github.edocap2710.fiveeapp"

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.library(alias: String) = libs.findLibrary(alias).get()

internal fun Project.plugin(alias: String): String =
    libs
        .findPlugin(alias)
        .get()
        .get()
        .pluginId

internal val Project.moduleNamespace: String
    get() = "$BASE_PACKAGE." + path.removePrefix(":").replace(':', '.')
