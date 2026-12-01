import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.googleServices)
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

// Diagnostic output is opt-in and stays under build/, outside the source tree.
composeCompiler {
    if (providers.gradleProperty("composeReports").orNull == "true") {
        reportsDestination.set(layout.buildDirectory.dir("compose-reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose-reports"))
    }
}

kotlin {
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {

        androidMain.dependencies {
            implementation(libs.androidx.profileinstaller)
            implementation(project.dependencies.platform(libs.firebase.bom))
            implementation(libs.firebase.analytics)
            implementation(compose.preview)
            implementation(libs.androidx.activity.compose)
        }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtime.compose)
        }
        androidInstrumentedTest.dependencies {
            implementation(libs.androidx.compose.ui.test)
            implementation(libs.androidx.test.junit)
            implementation(libs.androidx.test.runner)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

android {
    namespace = "ru.alex009.apps.parking.assistant"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "dev.icerock.parking.assistant"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 7
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Keep every translation available when the system language changes offline.
    bundle { language { enableSplit = false } }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        create("benchmark") {
            initWith(getByName("release"))
            applicationIdSuffix = ".benchmark"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
    val storePassword = providers.environmentVariable("PARKING_STORE_PASSWORD").orNull
    val keyPassword = providers.environmentVariable("PARKING_KEY_PASSWORD").orNull
    val keyAlias = providers.environmentVariable("PARKING_KEY_ALIAS").orNull
    if (!storePassword.isNullOrBlank() && !keyPassword.isNullOrBlank() && !keyAlias.isNullOrBlank()) {
        signingConfigs.create("upload") {
            storeFile = rootProject.file(providers.environmentVariable("PARKING_KEYSTORE").getOrElse("android-release.jks"))
            this.storePassword = storePassword
            this.keyPassword = keyPassword
            this.keyAlias = keyAlias
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("upload")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// Reuse the provided client configuration in the isolated benchmark app.
// Collection is deactivated in its manifest; no test events reach production reports.
androidComponents.onVariants(androidComponents.selector().withBuildType("benchmark")) {
    tasks.named<com.google.gms.googleservices.GoogleServicesTask>("processBenchmarkGoogleServices") {
        applicationId.set("dev.icerock.parking.assistant")
    }
}

dependencies {
    debugImplementation(compose.uiTooling)
}

