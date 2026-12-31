plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.zenkit.video"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = project.property("APP_ID").toString()
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = project.property("VERSION_CODE").toString().toInt()
        versionName = project.property("VERSION_NAME").toString()
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kover {
    reports {
        variant("debug") {
            verify {
                rule {
                    // 当前 JVM 单测行覆盖率基线约 28.29%（2014 / 7118 行），门槛设为 24% 行覆盖率（留约 4.3 个百分点余量），防止覆盖率回退
                    minBound(24)
                }
            }
        }
    }
}

dependencies {
    implementation(libs.bundles.compose)
    implementation(libs.bundles.lifecycle)
    implementation(libs.media3.exoplayer)
    implementation(libs.zenkit.common)

    testImplementation(kotlin("test-junit"))
}
