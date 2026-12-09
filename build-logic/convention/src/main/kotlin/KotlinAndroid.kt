import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** SDK levels, build-tools and Java/Kotlin targets shared by every Android module (AC-10, AC-11). */
internal fun Project.configureAndroidCommon(extension: CommonExtension) {
    val minorApiLevel = libs.intVersionOf("android-compileSdkMinor")
    extension.apply {
        compileSdk {
            version =
                release(libs.intVersionOf("android-compileSdk")) {
                    this.minorApiLevel = minorApiLevel
                }
        }
        buildToolsVersion = libs.versionOf("android-buildTools")
        defaultConfig.minSdk = libs.intVersionOf("android-minSdk")
        compileOptions.sourceCompatibility = javaVersion()
        compileOptions.targetCompatibility = javaVersion()
    }
    configureKotlinJvmTarget()
}

internal fun Project.javaVersion(): JavaVersion = JavaVersion.toVersion(libs.versionOf("jvmTarget"))

internal fun Project.configureKotlinJvmTarget() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions.jvmTarget.set(JvmTarget.fromTarget(libs.versionOf("jvmTarget")))
    }
}
