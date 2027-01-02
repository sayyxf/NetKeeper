import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ktlint)
}

/** Runs git and returns trimmed stdout, or null when git fails. */
fun gitOutput(
    vararg args: String,
    workingDir: File = rootProject.projectDir,
): String? =
    runCatching {
        val process =
            ProcessBuilder("git", *args)
                .directory(workingDir)
                .redirectErrorStream(true)
                .start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        if (process.waitFor() == 0) output.trim() else null
    }.getOrNull()

/**
 * Derives versionName/versionCode from a release tag (vX.Y.Z) when building a clean tag checkout.
 * Falls back to the in-development version for local working trees and main branch builds.
 */
fun deriveVersion(): Pair<String, Int> {
    val tagRegex = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""")

    fun parseTag(tag: String?): Pair<String, Int>? {
        val match = tagRegex.matchEntire(tag?.trim() ?: return null) ?: return null
        val (major, minor, patch) = match.destructured
        return "$major.$minor.$patch-premium" to
            (major.toInt() * 100 + minor.toInt() * 10 + patch.toInt())
    }

    if (System.getenv("GITHUB_REF_TYPE") == "tag") {
        parseTag(System.getenv("GITHUB_REF_NAME"))?.let { return it }
    }
    val isDirty = gitOutput("status", "--porcelain")?.isNotBlank() ?: true
    if (!isDirty) {
        parseTag(gitOutput("describe", "--tags", "--exact-match", "HEAD"))?.let { return it }
    }
    return "2.4.0-premium" to 240
}

val (appVersionName, appVersionCode) = deriveVersion()

val releaseKeystorePath: String? = System.getenv("NETKEEPER_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }
val hasReleaseKeystore = releaseKeystorePath != null && file(releaseKeystorePath).exists()

android {
    namespace = "com.netoptimizer.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.netoptimizer.app"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = System.getenv("NETKEEPER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NETKEEPER_KEY_ALIAS")
                keyPassword = System.getenv("NETKEEPER_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ktlint {
    android.set(true)
}

tasks.withType<Test>().configureEach {
    // Optional Maven mirror for Robolectric's android-all runtime jar when Maven Central is unreachable.
    val mirror = System.getenv("MAVEN_MIRROR_URL").orEmpty()
    if (mirror.isNotBlank()) {
        systemProperty("robolectric.dependency.repo.url", mirror)
    }
}

tasks.register("printVersion") {
    val name = appVersionName
    val code = appVersionCode
    doLast {
        println("versionName=$name versionCode=$code")
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(composeBom)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.okhttp.tls)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
}
