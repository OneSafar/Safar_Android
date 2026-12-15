plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.google.services)
}

import java.util.Properties

val localProps = Properties()
val localPropsFile = rootProject.file("local.properties")
if (localPropsFile.exists()) {
    localPropsFile.inputStream().use { localProps.load(it) }
}

val releaseStoreFile = providers.gradleProperty("SAFAR_RELEASE_STORE_FILE")
    .orElse(providers.environmentVariable("SAFAR_RELEASE_STORE_FILE"))
    .orElse(providers.provider { localProps.getProperty("SAFAR_RELEASE_STORE_FILE") })
val releaseStorePassword = providers.gradleProperty("SAFAR_RELEASE_STORE_PASSWORD")
    .orElse(providers.environmentVariable("SAFAR_RELEASE_STORE_PASSWORD"))
    .orElse(providers.provider { localProps.getProperty("SAFAR_RELEASE_STORE_PASSWORD") })
val releaseKeyAlias = providers.gradleProperty("SAFAR_RELEASE_KEY_ALIAS")
    .orElse(providers.environmentVariable("SAFAR_RELEASE_KEY_ALIAS"))
    .orElse(providers.provider { localProps.getProperty("SAFAR_RELEASE_KEY_ALIAS") })
val releaseKeyPassword = providers.gradleProperty("SAFAR_RELEASE_KEY_PASSWORD")
    .orElse(providers.environmentVariable("SAFAR_RELEASE_KEY_PASSWORD"))
    .orElse(providers.provider { localProps.getProperty("SAFAR_RELEASE_KEY_PASSWORD") })
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it.isPresent }

fun normalizeBaseUrl(raw: String): String {
    var trimmed = raw.trim()
    if (trimmed.isEmpty()) return trimmed
    if (!trimmed.endsWith("/")) trimmed += "/"
    // Retrofit uses BASE_URL + "plans/..." — must end with api/
    if (!trimmed.endsWith("api/", ignoreCase = true)) {
        trimmed += "api/"
    }
    return trimmed
}

gradle.taskGraph.whenReady {
    // Only "real" release APK/AAB tasks need keystore — not intermediate `bundle*Release*Jar`
    // tasks (e.g. `bundleQaReleaseClassesToRuntimeJar`) that also match `bundle*`.
    val requiresReleaseSigning = allTasks.any { task ->
        task.path.startsWith(":app:") &&
            task.name.contains("Release") &&
            !task.name.contains("UnitTest") &&
            (task.name.startsWith("assemble") || task.name.startsWith("bundle")) &&
            task.name.endsWith("Release")
    }
    if (requiresReleaseSigning && !hasReleaseSigning) {
        logger.warn(
            "Release signing is not configured. Falling back to debug signing for this release build."
        )
    }
}

android {
    namespace = "com.safarparmar.app"
    compileSdk = 37
    val defaultApiRoot = providers.gradleProperty("SAFAR_PROD_BASE_URL").orNull
        ?: providers.environmentVariable("SAFAR_PROD_BASE_URL").orNull
        ?: localProps.getProperty("SAFAR_PROD_BASE_URL")
        ?: "https://safar.parmarssc.in/"
    val apiBaseUrl = normalizeBaseUrl(defaultApiRoot)
    val qaBaseUrl = normalizeBaseUrl(
        providers.gradleProperty("SAFAR_QA_BASE_URL").orNull
            ?: providers.environmentVariable("SAFAR_QA_BASE_URL").orNull
            ?: localProps.getProperty("SAFAR_QA_BASE_URL")
            ?: defaultApiRoot,
    )
    val prodBaseUrl = apiBaseUrl
    val aiSyllabusImportEnabled = providers.gradleProperty("AI_SYLLABUS_IMPORT_ENABLED")
        .map { it.equals("true", ignoreCase = true).toString() }
        .orElse("true")
        .get()

    val googleWebClientId = providers.gradleProperty("GOOGLE_WEB_CLIENT_ID")
        .orElse(providers.environmentVariable("GOOGLE_WEB_CLIENT_ID"))
        .orElse(providers.provider { localProps.getProperty("GOOGLE_WEB_CLIENT_ID") })
        .orElse("your_web_oauth_client_id.apps.googleusercontent.com")
        .get()

    defaultConfig {
        applicationId = "com.safarparmar.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 92
        versionName = "1.6.92"
        val compactSummary = providers.gradleProperty("dashboardMonthlySummary").getOrElse("false")
        require(compactSummary in setOf("true", "false")) { "dashboardMonthlySummary must be true or false" }
        buildConfigField("boolean", "DASHBOARD_MONTHLY_SUMMARY_ENABLED", compactSummary)
        // Titli guidance is available in normal debug and release builds; opt out only when explicitly requested.
        val titliTutorialsEnabled = providers.gradleProperty("titliTutorialsEnabled").getOrElse("true")
        require(titliTutorialsEnabled in setOf("true", "false")) { "titliTutorialsEnabled must be true or false" }
        buildConfigField("boolean", "TITLI_TUTORIALS_ENABLED", titliTutorialsEnabled)
        val shabdkoshEnabled = providers.gradleProperty("shabdkoshEnabled").getOrElse("false")
        require(shabdkoshEnabled in setOf("true", "false")) { "shabdkoshEnabled must be true or false" }
        buildConfigField("boolean", "SHABDKOSH_ENABLED", shabdkoshEnabled)
        val kavachStudySchedulesEnabled = providers.gradleProperty("kavachStudySchedulesEnabled").getOrElse("false")
        require(kavachStudySchedulesEnabled in setOf("true", "false")) { "kavachStudySchedulesEnabled must be true or false" }
        buildConfigField("boolean", "KAVACH_STUDY_SCHEDULES_ENABLED", kavachStudySchedulesEnabled)
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Compile-time override for manual comparison; normal builds select by device capabilities.
        val effects = providers.gradleProperty("safarEffects").getOrElse("auto")
        require(effects in setOf("auto", "constrained", "full")) { "safarEffects must be auto, constrained, or full" }
        buildConfigField("String", "PERFORMANCE_EFFECTS", "\"$effects\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
        ndk {
            debugSymbolLevel = "FULL"
        }
    }

    // In-app language selection must work immediately, including for users whose
    // device language was English when Play installed the app.
    bundle {
        language {
            enableSplit = false
        }
    }

    flavorDimensions += "env"

    productFlavors {
        create("qa") {
            dimension = "env"
            applicationIdSuffix = ".qa"
            versionNameSuffix = "-qa"
            buildConfigField("String", "BASE_URL", "\"$qaBaseUrl\"")
            buildConfigField("boolean", "AI_SYLLABUS_IMPORT_ENABLED", aiSyllabusImportEnabled)
            manifestPlaceholders["allowBackup"] = "false"
            manifestPlaceholders["usesCleartextTraffic"] = "true"
            resValue("string", "app_name", "Safar QA")
        }
        create("prod") {
            dimension = "env"
            buildConfigField("String", "BASE_URL", "\"$prodBaseUrl\"")
            buildConfigField("boolean", "AI_SYLLABUS_IMPORT_ENABLED", aiSyllabusImportEnabled)
            manifestPlaceholders["allowBackup"] = "false"
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            resValue("string", "app_name", "Safar")
        }
    }

    // Opt-in Play-Protect-safe QA build: ./gradlew :app:assembleQaDebug -PstripKavach=true
    // Swaps in a manifest overlay that drops the permission trio Play Protect
    // reads as stalkerware (usage stats + draw-over + notification listener),
    // which is what makes a sideloaded debug APK fail with "App blocked".
    // KAVACH is non-functional in such a build; everything else works.
    // Without the flag, builds are completely unaffected.
    if (providers.gradleProperty("stripKavach").orNull?.toBoolean() == true) {
        sourceSets.getByName("qa").manifest.srcFile("src/qa/AndroidManifestStripped.xml")
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFile.get())
                storePassword = releaseStorePassword.get()
                keyAlias = releaseKeyAlias.get()
                keyPassword = releaseKeyPassword.get()
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Bundle native debug symbols so Play Console can symbolicate native
            // crashes/ANRs (silences the "no debug symbols" upload warning).
            ndk {
                debugSymbolLevel = "FULL"
            }
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

configurations.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name == "kotlin-metadata-jvm") {
            useVersion("2.4.0")
        }
    }
}

dependencies {
    implementation("androidx.emoji2:emoji2-emojipicker:1.7.0")
    implementation("com.composables:ui:0.2.0")
    implementation("com.composables:composeunstyled:2.7.0")
    implementation("com.composables:compose-interaction-capabilities:1.1.0")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.vico.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(libs.google.material)

    //socket
    implementation("io.socket:socket.io-client:2.1.0")
    implementation("org.json:json:20231013")

    //animation
    implementation("androidx.compose.animation:animation")
    implementation("com.airbnb.android:lottie-compose:6.4.1")

    //di
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0")
    annotationProcessor("org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.0")
    implementation(libs.androidx.hilt.navigation.compose)

    //networking
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    implementation(libs.okhttp.urlconnection)

    //coroutine
    implementation(libs.kotlinx.coroutines.android)

    //offline store
    implementation(libs.datastore.preferences)
    implementation(libs.androidx.security.crypto)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    //image loading
    implementation(libs.coil.compose)
    implementation(libs.coil.gif)
    implementation("androidx.compose.ui:ui-text-google-fonts")

    //work manager
    implementation(libs.androidx.work.runtime.ktx)

    //firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging.ktx)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.crashlytics)

    //system
    implementation(libs.accompanist.systemuicontroller)
    implementation(libs.accompanist.permissions)
    
    //payments
    implementation("com.razorpay:checkout:1.6.39")

    // Google Play Install Referrer
    implementation("com.android.installreferrer:installreferrer:2.2")

    //credentials / google sign in
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    //testing
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

val copyApksToOutputs = tasks.register<Copy>("copyApksToOutputs") {
    group = "build"
    description = "Copy built APKs and AABs into Safar_Android/Outputs/"
    from(layout.buildDirectory.dir("outputs"))
    include("**/*.apk", "**/*.aab")
    into(rootProject.file("Outputs"))
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

listOf(
    "assembleProdRelease",
    "assembleQaRelease",
    "assembleProdDebug",
    "assembleQaDebug",
    "bundleProdRelease",
    "bundleQaRelease",
).forEach { taskName ->
    tasks.matching { it.name == taskName }.configureEach {
        finalizedBy(copyApksToOutputs)
    }
}
