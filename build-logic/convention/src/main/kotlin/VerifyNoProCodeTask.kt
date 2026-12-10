import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFile
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.util.zip.ZipFile

/**
 * Fails if a Lite variant contains any Pro-only class (spec 001, AC-7; ADR-0004).
 *
 * Reads every class that goes into the variant: the app's own classes and those of all its dependencies
 * (Variant API, scope ALL). So a Pro-only class leaks whether it was put in a shared source set or
 * pulled in by a wrong `implementation(...)` of a Pro-only module.
 */
@CacheableTask
abstract class VerifyNoProCodeTask : DefaultTask() {
    @get:Classpath
    @get:InputFiles
    abstract val allJars: ListProperty<RegularFile>

    @get:Classpath
    @get:InputFiles
    abstract val allDirectories: ListProperty<Directory>

    /** Class-file path prefix, for example `com/jetoh/trackdeck/pro/`. */
    @get:Input
    abstract val forbiddenPackagePath: Property<String>

    @get:Input
    abstract val variantName: Property<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val prefix = forbiddenPackagePath.get()
        val leaks =
            allJars.get().flatMap { jar -> classesInJar(jar.asFile, prefix) } +
                allDirectories.get().flatMap { dir -> classesInDirectory(dir.asFile, prefix) }

        val variant = variantName.get()
        if (leaks.isNotEmpty()) {
            val listing = leaks.sorted().joinToString(separator = "\n") { "  - $it" }
            throw GradleException(
                "$path: Pro-only class found in Lite variant '$variant' (spec 001, AC-7).\n" +
                    "Classes in ${prefix.replace('/', '.')}* must only reach TrackDeck Pro:\n$listing\n" +
                    "Move them to app/src/pro/, or add their module with proImplementation, not implementation.",
            )
        }
        reportFile.get().asFile.writeText("OK: no class under $prefix in '$variant'\n")
    }

    private fun classesInJar(
        jar: File,
        prefix: String,
    ): List<String> =
        ZipFile(jar).use { zip ->
            zip
                .entries()
                .asSequence()
                .map { it.name }
                .filter { it.startsWith(prefix) && it.endsWith(CLASS_SUFFIX) }
                .map { "${it.removeSuffix(CLASS_SUFFIX).replace('/', '.')} (from ${jar.name})" }
                .toList()
        }

    private fun classesInDirectory(
        dir: File,
        prefix: String,
    ): List<String> =
        dir
            .walkTopDown()
            .filter { it.isFile && it.name.endsWith(CLASS_SUFFIX) }
            .map { it.relativeTo(dir).invariantSeparatorsPath }
            .filter { it.startsWith(prefix) }
            .map { it.removeSuffix(CLASS_SUFFIX).replace('/', '.') }
            .toList()

    private companion object {
        const val CLASS_SUFFIX = ".class"
    }
}
