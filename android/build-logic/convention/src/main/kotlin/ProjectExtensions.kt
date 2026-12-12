import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType
import java.io.StringReader
import java.util.Properties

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

/** Version of the build: from the release tag in `-Pfivee.releaseTag`, else the dev version. */
internal fun Project.releaseVersion(): ReleaseVersion {
    val tag =
        providers.gradleProperty("fivee.releaseTag").orNull?.takeIf(String::isNotBlank)
            ?: return ReleaseVersion.DEV
    val allTags =
        providers
            .exec { commandLine("git", "-C", rootDir.path, "tag", "--list", "v*") }
            .standardOutput.asText
            .get()
            .lines()
            .map(String::trim)
            .filter(String::isNotEmpty)
    return ReleaseVersion.fromTag(tag, allTags)
}

/**
 * Release signing credentials from the environment variables or Gradle properties named in
 * [SigningCredentials], or from the file `ANDROID_SIGNING_PROPERTIES` points at; null when absent.
 * A relative keystore path is relative to the `android/` directory.
 */
internal fun Project.releaseSigning(): SigningCredentials? =
    SigningCredentials.resolve(
        lookup = { name -> providers.gradleProperty(name).orNull ?: providers.environmentVariable(name).orNull },
        readPropertiesFile = { path ->
            val text =
                providers.fileContents(layout.projectDirectory.file(path)).asText.orNull
                    ?: error("The file named by ${SigningCredentials.PROPERTIES_FILE} cannot be read")
            val properties = Properties().apply { load(StringReader(text)) }
            properties.stringPropertyNames().associateWith { properties.getProperty(it) }
        },
    )
