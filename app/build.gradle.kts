plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.leovonix.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.leovonix.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "2.0.1"
        vectorDrawables.useSupportLibrary = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // nextlib-media3ext and ffmpeg-kit both bundle FFmpeg .so — pick first to avoid duplicate.
    packaging {
        jniLibs {
            pickFirsts += listOf(
                "**/libavcodec.so", "**/libavformat.so", "**/libavutil.so",
                "**/libavfilter.so", "**/libswscale.so", "**/libswresample.so",
                "**/libavdevice.so"
            )
        }
    }
}

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE*",
                "/META-INF/NOTICE*",
                "/META-INF/INDEX.LIST",
                "/META-INF/versions/*/OSGI-INF/MANIFEST.MF"
            )
        }
    }
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        optIn.addAll(
            "kotlin.uuid.ExperimentalUuidApi",
            "kotlin.time.ExperimentalTime",
            "com.leovonix.core.InternalAPI",
            "com.leovonix.core.Prerelease",
            "kotlinx.serialization.ExperimentalSerializationApi",
            "kotlinx.serialization.InternalSerializationApi"
        )
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")

    implementation(platform("androidx.compose:compose-bom:2026.06.00"))

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.annotation:annotation:1.10.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.5")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Media3 (ExoPlayer) + OkHttp DataSource + DASH + NextLib FFmpeg Decoders
    implementation("androidx.media3:media3-exoplayer:1.9.3")
    implementation("androidx.media3:media3-exoplayer-hls:1.9.3")
    implementation("androidx.media3:media3-exoplayer-dash:1.9.3")
    implementation("androidx.media3:media3-datasource-okhttp:1.9.3")
    implementation("androidx.media3:media3-ui:1.9.3")
    implementation("androidx.media3:media3-common:1.9.3")
    implementation("io.github.anilbeesetti:nextlib-media3ext:1.9.3-0.12.0")

    // QR (Resume-Everywhere handoff)
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // Clip Maker (FFmpeg-kit maintained fork)
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.9")

    // Networking, DoH, CloudStream Plugin Runtime, Parsing & JS Unpacking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")
    implementation("com.github.Blatzar:NiceHttp:0.4.18")
    implementation("org.conscrypt:conscrypt-android:2.5.2")
    implementation("org.jsoup:jsoup:1.22.1")
    implementation("com.fleeksoft.ksoup:ksoup:0.2.6")
    implementation("org.mozilla:rhino:1.8.1")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.13.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-io-core:0.9.1")
    implementation("org.jetbrains.kotlin:kotlin-reflect:2.4.21")
    implementation("io.ktor:ktor-http:3.5.0")
    implementation("dev.whyoleg.cryptography:cryptography-core:0.6.0")
    implementation("dev.whyoleg.cryptography:cryptography-provider-optimal:0.6.0")
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.26.3")

    // Compatibility UI/JSON runtime libraries referenced by external .cs3 plugin DEX classes
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.fragment:fragment-ktx:1.8.6")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    implementation("io.coil-kt.coil3:coil-compose:3.4.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.4.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
