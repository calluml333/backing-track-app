import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Fails if the merged manifest of an app variant requests the INTERNET permission (spec 000, AC-12;
 * NFR-8). Checks the *merged* manifest, so a permission added by a library is caught too.
 */
@CacheableTask
abstract class VerifyNoInternetPermissionTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val variantName: Property<String>

    @get:OutputFile
    abstract val reportFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val document = factory.newDocumentBuilder().parse(mergedManifest.get().asFile)
        val requested =
            PERMISSION_TAGS.flatMap { tag ->
                val nodes = document.getElementsByTagName(tag)
                (0 until nodes.length).map { (nodes.item(it) as Element).getAttributeNS(ANDROID_NS, "name") }
            }

        if (INTERNET in requested) {
            val variant = variantName.get()
            throw GradleException(
                "$path: the merged manifest for variant '$variant' requests $INTERNET. " +
                    "This app must never use the network (NFR-8; spec 000, AC-12).\n" +
                    "To find which manifest added it, see build/outputs/logs/manifest-merger-$variant-report.txt " +
                    "in this module. If a library adds it, choose a different library rather than removing it silently.",
            )
        }
        reportFile.get().asFile.writeText("OK: no $INTERNET in merged manifest for '${variantName.get()}'\n")
    }

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
        const val INTERNET = "android.permission.INTERNET"
        val PERMISSION_TAGS = listOf("uses-permission", "uses-permission-sdk-23")
    }
}
