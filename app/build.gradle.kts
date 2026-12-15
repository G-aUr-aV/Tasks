plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}
android {
    namespace = "dev.gaurav.tasks"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "dev.gaurav.tasks"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    val signingKey = providers.environmentVariable("TASKS_KEYSTORE").orNull
    if (signingKey != null) {
        signingConfigs.create("personal") {
            storeFile = file(signingKey)
            storePassword = providers.environmentVariable("TASKS_STORE_PASSWORD").get()
            keyAlias = "tasks"
            keyPassword = storePassword
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("personal")
    }
    lint { warningsAsErrors = true }
    testBuildType = "release"
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
val lintToolSecurity = configurations.dependencyScope("lintToolSecurity")
configurations.named("androidLintTool") {
    extendsFrom(lintToolSecurity.get())
}
dependencies {
    add(lintToolSecurity.name, platform("org.bouncycastle:bc-jdk18on-bom:1.85"))
    implementation("com.google.android.gms:play-services-auth:22.0.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")
    // Room, Robolectric and lint resolve Guava on separate classpaths.
    constraints {
        add("ksp", "com.google.guava:guava:33.7.2-jre") {
            because("GHSA-xxph-c9ww-hj94")
        }
        testImplementation("com.google.guava:guava:33.7.2-jre") {
            because("GHSA-xxph-c9ww-hj94")
        }
        add(lintToolSecurity.name, "com.google.guava:guava:33.7.2-jre") {
            because("GHSA-xxph-c9ww-hj94")
        }
        add(lintToolSecurity.name, "org.apache.commons:commons-lang3:3.18.0") {
            because("GHSA-j288-q9x7-2f5v")
        }
        add(lintToolSecurity.name, "org.apache.httpcomponents:httpclient:4.5.14") {
            because("GHSA-7r82-7xv7-xcpj")
        }
        testImplementation("org.bouncycastle:bcprov-jdk18on:1.85") {
            because("GHSA-qp49-qgx5-5m26 and GHSA-9pwp-9qqc-pr26")
        }
    }
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
}

ksp { arg("room.schemaLocation", file("schemas").path) }
