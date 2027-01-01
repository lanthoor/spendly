import com.android.build.api.dsl.ApplicationExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.play.publisher)
    alias(libs.plugins.androidx.baselineprofile)
    jacoco
}

configure<ApplicationExtension> {
    namespace = "dev.lanthoor.spendly"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "dev.lanthoor.spendly"
        minSdk = 26
        targetSdk = 37
        ndkVersion = "30.0.14904198"
        versionCode = 108
        versionName = "2027.1.1"

        val localProperties = Properties().apply {
            val localPropsFile = rootProject.file("local.properties")
            if (localPropsFile.exists()) {
                localPropsFile.inputStream().use { load(it) }
            }
        }

        val integrityBackendUrl = System.getenv("INTEGRITY_BACKEND_URL")
            ?: localProperties.getProperty("integrity.backend.url") ?: ""
        val cloudProjectNumber = System.getenv("CLOUD_PROJECT_NUMBER")?.toLongOrNull()
            ?: localProperties.getProperty("cloud.project.number")?.toLongOrNull() ?: 0L

        buildConfigField("String", "INTEGRITY_BACKEND_URL", "\"$integrityBackendUrl\"")
        buildConfigField("Long", "CLOUD_PROJECT_NUMBER", "${cloudProjectNumber}L")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    sourceSets {
        // MigrationTest opens older databases from these exported schemas
        getByName("androidTest").assets.directories.add("$projectDir/schemas")
        // Fakes that both the unit tests and the emulator tests use
        listOf("test", "androidTest").forEach { getByName(it).kotlin.directories.add("src/sharedTest/java") }
    }

    testOptions {
        // Disable orchestrator on CI due to snapshot caching conflicts
        if (System.getenv("CI") != "true") {
            execution = "ANDROIDX_TEST_ORCHESTRATOR"
        }
        animationsDisabled = true
        // Lets unit tests reach code that writes to the Android log
        unitTests.isReturnDefaultValues = true
        // Robolectric draws screens in unit tests, with the app's own strings and themes
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // Screens are compared with the pictures in src/test/screenshots. See ScreenshotTest.
            val mode = if (project.hasProperty("recordScreenshots")) "record" else "verify"
            it.systemProperty("roborazzi.test.$mode", "true")
            it.systemProperty("roborazzi.output.dir", "build/outputs/roborazzi")
            it.inputs.dir("src/test/screenshots").withPathSensitivity(PathSensitivity.RELATIVE).optional()
        }
    }

    signingConfigs {
        create("release") {
            // Only require signing on CI with proper env vars
            val keystoreFile = System.getenv("KEYSTORE_FILE")
            if (keystoreFile != null && File(keystoreFile).exists()) {
                storeFile = file(keystoreFile)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Only apply signing config if it's properly configured
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

// Room schema export configuration
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Play Store publishing configuration
play {
    val credentialsPath = System.getenv("PLAY_STORE_CREDENTIALS_FILE")
        ?: "$projectDir/play-store-credentials.json"
    serviceAccountCredentials.set(file(credentialsPath))

    track.set("internal")
    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.COMPLETED)
    defaultToAppBundles.set(true)
}

dependencies {
    // Installs the baseline profile that ships with the app; see the baselineprofile module
    implementation(libs.androidx.profileinstaller)
    "baselineProfile"(project(":baselineprofile"))

    // Watches debug builds for leaks. It is never part of a release.
    debugImplementation(libs.leakcanary.android)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // DataStore
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore.core)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)

    // Phosphor Icons
    implementation(libs.phosphor.compose)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.view)
    implementation(libs.guava)

    // Coil for image loading
    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface)

    // WorkManager for recurring transactions
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.work.compiler)

    // Biometric authentication
    implementation(libs.androidx.biometric)

    // Kotlinx Serialization
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mlkit.genai.prompt)

    // Play Integrity
    implementation(libs.play.integrity)

    // Networking (for Play Integrity backend verification)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.espresso.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.room.testing)
    // Must match the coroutines version inside the app, or every Compose test on a device fails
    androidTestImplementation(libs.kotlinx.coroutines.test) {
        version { strictly("1.9.0") }
    }
    androidTestUtil(libs.androidx.orchestrator)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Jacoco configuration
jacoco {
    toolVersion = "0.8.12"
}

// Robolectric loads classes itself, and JaCoCo only counts them when told to
tasks.withType<Test>().configureEach {
    // Screen tests draw for real, so drawing code runs and pictures can be compared
    systemProperty("robolectric.graphicsMode", "NATIVE")
    extensions.configure(JacocoTaskExtension::class) {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.*", "sun.*", "org.jcp.*")
    }
}

// Task to generate coverage report from unit tests only (no AVD required)
tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }

    val fileFilter = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "android/**/*.*",
        "**/*\$ViewInjector*.*",
        "**/*\$ViewBinder*.*",
        "**/databinding/*",
        "**/android/databinding/*",
        "**/androidx/databinding/*",
        "**/BR.*",
        "**/di/*",
        "**/*_HiltModules*",
        "**/*_Hilt*",
        "**/*_Factory*",
        "**/*_MembersInjector*",
        "**/Hilt_*"
    )

    val javaTree = fileTree(layout.buildDirectory.dir("intermediates/javac/debug")) {
        exclude(fileFilter)
    }

    val kotlinTree = fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
        exclude(fileFilter)
    }

    classDirectories.setFrom(files(listOf(javaTree, kotlinTree)))
    
    val mainSrc = "${project.projectDir}/src/main/java"
    sourceDirectories.setFrom(files(listOf(mainSrc)))
    
    executionData.setFrom(fileTree(layout.buildDirectory) {
        include(
            "outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec"
        )
    })
}
