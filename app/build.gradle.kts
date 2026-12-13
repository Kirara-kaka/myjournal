plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.android.compose.screenshot")
}
android {
    namespace = "com.myjournal"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "com.myjournal"
        minSdk = 26
        targetSdk = 36
        versionCode = 19
        versionName = "0.6.1"
        manifestPlaceholders["appLabel"] = "日记"
    }
    buildTypes {
        create("preview") {
            initWith(getByName("release"))
            applicationIdSuffix = ".preview"
            versionNameSuffix = "-preview"
            manifestPlaceholders["appLabel"] = "日记试用"
            matchingFallbacks += "release"
        }
    }
    buildFeatures { compose = true }
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
androidComponents.onVariants(androidComponents.selector().withBuildType("preview")) { variant ->
    val previewCode = providers.gradleProperty("previewVersionCode").map(String::toInt)
    variant.outputs.forEach { output ->
        previewCode.orNull?.let { output.versionCode.set(it) }
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.13.0")
    add("screenshotTestImplementation", "androidx.compose.ui:ui-tooling:1.13.0")
    add("screenshotTestImplementation", "androidx.compose.animation:animation-core:1.13.0")
    add("screenshotTestImplementation", "com.android.tools.screenshot:screenshot-validation-api:0.0.1-alpha16")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
