import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.artifacts.component.ComponentIdentifier
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

/**
 * Fails if a pure Kotlin module (e.g. :core:domain) depends, directly or transitively, on any Android
 * or AndroidX artifact (spec 000, AC-9). Keeps the domain layer portable to iOS.
 */
@CacheableTask
abstract class VerifyPureKotlinTask : DefaultTask() {
    @get:Input
    abstract val compileClasspath: Property<ResolvedComponentResult>

    @get:Input
    abstract val runtimeClasspath: Property<ResolvedComponentResult>

    @get:Input
    abstract val forbiddenGroupPrefixes: ListProperty<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val prefixes = forbiddenGroupPrefixes.get()
        val violations =
            listOf("compileClasspath" to compileClasspath.get(), "runtimeClasspath" to runtimeClasspath.get())
                .flatMap { (name, root) -> findViolations(root, prefixes).map { "  [$name] $it" } }
                .distinct()

        if (violations.isNotEmpty()) {
            throw GradleException(
                buildString {
                    appendLine("$path: pure Kotlin modules must not depend on Android or AndroidX (spec 000, AC-9).")
                    appendLine("Forbidden dependencies (with the path that pulled each one in):")
                    violations.forEach { appendLine(it) }
                    append("Move Android-specific code to an Android module such as :core:data or :core:playback.")
                },
            )
        }
        reportFile.get().asFile.writeText("OK: no dependencies with group prefixes $prefixes\n")
    }

    /** Breadth-first walk of the resolved graph, recording how each forbidden module was reached. */
    private fun findViolations(
        root: ResolvedComponentResult,
        prefixes: List<String>,
    ): List<String> {
        val parent = mutableMapOf<ComponentIdentifier, ComponentIdentifier>()
        val seen = mutableSetOf(root.id)
        val queue = ArrayDeque(listOf(root))
        val violations = mutableListOf<String>()
        while (queue.isNotEmpty()) {
            val component = queue.removeFirst()
            component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach { dependency ->
                val selected = dependency.selected
                if (seen.add(selected.id)) {
                    parent[selected.id] = component.id
                    val id = selected.id
                    if (id is ModuleComponentIdentifier && prefixes.any { id.group.startsWith(it) }) {
                        violations += pathTo(id, parent).joinToString(" -> ") { it.label() }
                    }
                    queue.addLast(selected)
                }
            }
        }
        return violations
    }

    private fun pathTo(
        id: ComponentIdentifier,
        parent: Map<ComponentIdentifier, ComponentIdentifier>,
    ): List<ComponentIdentifier> = generateSequence(id) { parent[it] }.toList().reversed()

    private fun ComponentIdentifier.label(): String =
        when (this) {
            is ModuleComponentIdentifier -> "$group:$module:$version"
            is ProjectComponentIdentifier -> projectPath
            else -> displayName
        }
}
