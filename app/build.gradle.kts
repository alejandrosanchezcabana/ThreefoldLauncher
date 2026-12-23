plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The commit a build comes from ("-dirty" with uncommitted changes) and its commit time in epoch
// seconds; "unknown" and 0 outside a git checkout. The commit time, not the build time, so an
// unchanged tree doesn't recompile on every build.
fun git(vararg args: String): Provider<String> =
    providers.exec {
        commandLine("git", *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.map { it.trim() }

val gitCommit = git("describe", "--always", "--dirty", "--abbrev=8", "--exclude=*").map { it.ifEmpty { "unknown" } }
val gitCommitTime = git("log", "-1", "--format=%ct").map { it.toLongOrNull() ?: 0L }

// The Play upload key, from Gradle properties (~/.gradle/gradle.properties, or ORG_GRADLE_PROJECT_*
// environment variables in CI), never from the repo. Without them a release build comes out unsigned,
// so anyone can still build one. See docs/WORKFLOW.md § Release.
val uploadKeyProps = listOf(
    "threefoldUploadStoreFile",
    "threefoldUploadStorePassword",
    "threefoldUploadKeyAlias",
    "threefoldUploadKeyPassword",
).associateWith { providers.gradleProperty(it).orNull?.takeIf(String::isNotBlank) }
val uploadKey = uploadKeyProps.values.filterNotNull()
check(uploadKey.isEmpty() || uploadKey.size == uploadKeyProps.size) {
    "Release signing needs all of ${uploadKeyProps.keys.joinToString()}; missing " +
        uploadKeyProps.filterValues { it == null }.keys.joinToString() + "."
}

// Release version from the release tag on HEAD: vMAJOR.MINOR.PATCH, MAJOR up to 209999, MINOR and PATCH below 100,
// not v0.0.0.
// The version code is MAJOR·10000 + MINOR·100 + PATCH, so v0.1.0 is 100 and v1.2.3 is 10203, and each
// release tag must be higher than the last. Builds of an untagged commit, and every debug build, are
// version "dev" with code 1, so the debug build on a phone never counts as a downgrade.
// Every v<digit>… tag on HEAD, of which exactly one must be a release tag; out-of-range ones (v0.0.0, v1.100.0, v210000.0.0)
// and others (v1.2.3-rc1) don't count.
val headTags = git("tag", "--points-at", "HEAD", "--list", "v[0-9]*").get().lines().filter(String::isNotBlank)
val releaseVersions: Map<String, Pair<Int, String>> = headTags.mapNotNull { tag ->
    Regex("""v(\d+)\.(\d+)\.(\d+)""").matchEntire(tag)
        ?.destructured?.toList()?.map { it.toIntOrNull() ?: Int.MAX_VALUE }
        // MAJOR up to 209999 keeps the code under Play's limit of 2100000000.
        // v0.0.0 would be code 0, which Android doesn't allow.
        ?.takeIf { (major, minor, patch) -> major <= 209_999 && minor < 100 && patch < 100 && major + minor + patch > 0 }
        ?.let { (major, minor, patch) -> tag to ((major * 10_000 + minor * 100 + patch) to "$major.$minor.$patch") }
}.toMap()
val releaseVersion: Pair<Int, String>? = releaseVersions.values.singleOrNull()
// Untracked files count too: Gradle builds a new source file whether or not it's committed.
// Ignored files (build output, local.properties) don't show here. Read only when checkSignedRelease
// runs: read at configuration, every edit would invalidate the configuration cache.
val treeStatus = git("status", "--porcelain")

// A bundle signed with the upload key goes to Play, so it must come from a clean, tagged commit:
// otherwise two uploads could share a version code, or a bundle could hold changes no commit has.
// Checked only when a release bundle is built, so debug builds and a signed release APK (for the
// pre-upload check on an emulator) work on any commit.
val signedReleaseProblem: String? = when {
    uploadKey.isEmpty() -> null
    releaseVersions.size > 1 -> "HEAD has more than one release tag (${releaseVersions.keys.joinToString()})"
    releaseVersion == null -> "HEAD has no release tag (vMAJOR.MINOR.PATCH, MAJOR up to 209999, MINOR and PATCH below 100, not v0.0.0)" +
        (if (headTags.isEmpty()) "" else "; ${headTags.joinToString()} isn't one")
    else -> null
}

android {
    namespace = "app.threefoldlauncher"
    // 37.2: Compose 1.13 and Coil 3.7 need Android 17 QPR APIs (37.1+) at compile time.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.threefoldlauncher"
        minSdk = 35
        targetSdk = 37
        // Debug builds and untagged release builds; a tagged release build gets its version from the
        // tag (see androidComponents below).
        versionCode = 1
        versionName = "dev"

        // Shown on the About screen, to tell which build is installed after a sideload.
        buildConfigField("String", "GIT_COMMIT", "\"${gitCommit.get()}\"")
        buildConfigField("long", "GIT_COMMIT_TIME", "${gitCommitTime.get()}L")

        // Refuses to run on a real device: see EmulatorOnlyRunner.
        testInstrumentationRunner = "app.threefoldlauncher.EmulatorOnlyRunner"
        // Every test starts from a fresh install: the orchestrator clears the app's data between tests.
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
        // A headless emulator the build downloads and manages itself, for a reproducible run:
        // ./gradlew pixel9Api36DebugAndroidTest
        managedDevices {
            localDevices {
                create("pixel9Api36") {
                    device = "Pixel 9"
                    apiLevel = 36
                    systemImageSource = "google"
                }
            }
        }
    }

    signingConfigs {
        if (uploadKey.isNotEmpty()) {
            create("upload") {
                val (storeFile, storePassword, keyAlias, keyPassword) = uploadKey
                this.storeFile = file(storeFile)
                this.storePassword = storePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        debug {
            // An app of its own, "Threefold Dev", so it installs next to the Play version: the two are signed
            // with different keys, and one can't replace the other.
            applicationIdSuffix = ".dev"
        }
        release {
            // R8 shrinks and optimises the code, then drops resources nothing uses. Libraries bring
            // their own keep rules; proguard-rules.pro holds ours.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        val version = releaseVersion ?: return@onVariants
        variant.outputs.forEach { output ->
            output.versionCode.set(version.first)
            output.versionName.set(version.second)
        }
    }
}

// The release bundle, the one thing uploaded to Play, can't be signed or finished before this passes.
val checkSignedRelease = tasks.register("checkSignedRelease") {
    // Local copies: the action must not capture the build script (configuration cache).
    val tagProblem = signedReleaseProblem
    val signed = uploadKey.isNotEmpty()
    val status = treeStatus
    doLast {
        val problem = tagProblem
            ?: "the working tree has uncommitted changes or untracked files".takeIf { signed && status.get().isNotEmpty() }
        if (problem != null) {
            throw GradleException(
                "A release bundle signed with the upload key must come from a clean, tagged commit: $problem. " +
                    "See docs/WORKFLOW.md § Release.",
            )
        }
    }
}
tasks.named { it == "signReleaseBundle" || it == "bundleRelease" }.configureEach {
    dependsOn(checkSignedRelease)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigationevent)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.car.app)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kxml2)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestUtil(libs.androidx.test.services)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Instrumented tests wipe the app's data before every test and AGP uninstalls the app afterwards,
// which on the phone would lose favorites, widgets and settings. connected*AndroidTest therefore only
// runs with ANDROID_SERIAL pointing at an emulator; scripts/emulator.sh sets it.
val androidSerial = providers.environmentVariable("ANDROID_SERIAL")
tasks.matching { it.name.startsWith("connected") && it.name.endsWith("AndroidTest") }.configureEach {
    // A local copy: the action must not capture the build script (configuration cache).
    val serialProvider = androidSerial
    doFirst {
        val serial = serialProvider.orNull
        // AGP reads a comma-separated list: every serial in it must be an emulator.
        val serials = serial?.split(',')?.map(String::trim).orEmpty()
        check(serials.isNotEmpty() && serials.all { it.matches(Regex("emulator-\\d+")) }) {
            "Instrumented tests only run on an emulator (they wipe the app's data and uninstall it). " +
                "Use scripts/emulator.sh test, or set ANDROID_SERIAL=emulator-NNNN. ANDROID_SERIAL is ${serial ?: "unset"}."
        }
    }
}

// BrandMarkTest reads the icon files, which aren't otherwise inputs of the unit tests: declare them so
// editing one reruns the tests instead of finding them up to date.
tasks.withType<Test>().configureEach {
    inputs.files(
        "src/main/res/drawable/ic_launcher_foreground.xml",
        "src/main/res/drawable/ic_launcher_monochrome.xml",
        "../docs/icon.svg",
    ).withPathSensitivity(PathSensitivity.RELATIVE).withPropertyName("brandMarkFiles")
}
