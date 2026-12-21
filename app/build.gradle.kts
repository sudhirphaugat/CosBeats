import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("org.jetbrains.kotlin.kapt")
}

/**
 * Signing details, kept out of the repository in `keystore.properties`
 * (see keystore.properties.example). Absent on a fresh checkout, in which case
 * the release build still runs and simply comes out unsigned rather than
 * failing — only whoever holds the key can produce a shippable APK.
 */
val signing = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
// See the root build.gradle.kts: one version for the phone and its watch app.
val betaSuffix = rootProject.extra["cosbeatsBetaSuffix"] as String

android {
    namespace = "com.cosbeats.music"
    // InnerTubeX's AAR requires compiling against 37; targetSdk (runtime behaviour) stays 36.
    compileSdk = 37

    val isBundleTask = gradle.startParameter.taskNames.any { it.contains("bundle", ignoreCase = true) }
    val isProdSplitBuild = !isBundleTask &&
        gradle.startParameter.taskNames.any { it.contains("Prod") || it.contains("Release") } &&
        gradle.startParameter.taskNames.none { it.contains("Dev") }

    defaultConfig {
        // The package name is deliberately suffixed with ".music": Nothing OS
        // classifies an active AudioTrack as Music only when its package name
        // contains "music" or "mp3". Without it, a Chrome PWA's silent audio
        // tracks make Nothing's Dirac scene service switch the whole output
        // to Movie mode, audibly changing tone and stereo placement.
        applicationId = "com.cosbeats.music"
        // 26 keeps reach wide; real-time blur (RenderEffect) kicks in on API 31+,
        // Haze falls back to a translucent scrim below that.
        minSdk = 26
        targetSdk = 36
        if (!isProdSplitBuild) {
            ndk {
                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
            }
        }
        androidResources {
            localeFilters += listOf(
                "en", "de", "es", "fr", "he", "iw", "hi", "id", "in", "it",
                "ja", "ko", "pl", "pt", "ru", "th", "tr", "vi",
                "zh", "zh-rHK", "zh-rTW", "b+zh+Hant",
            )
        }
        versionCode = rootProject.extra["cosbeatsVersionCode"] as Int
        versionName = rootProject.extra["cosbeatsVersionName"] as String

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    // applicationId can only be overridden per flavor, not per build type, so a
    // dev/prod dimension exists purely to let both sit installed side by side
    // on the same device instead of the dev build overwriting the prod one.
    flavorDimensions += "env"
    productFlavors {
        create("dev") {
            dimension = "env"
            // The trailing "music" is deliberate: Nothing OS classifies a
            // package as a music app only when its package name contains
            // "music" or "mp3". Without it, a Chrome PWA's silent audio track
            // makes Nothing's Dirac scene service switch to Movie mode.
            applicationId = "com.cosbeats.music.dev"
            resValue("string", "app_name", "CosBeats Dev")
            // Keep x86_64 on dev builds so Android Studio emulators stay supported
            // while prod release APKs ship phone ABIs only.
            if (!isProdSplitBuild) {
                ndk {
                    abiFilters += "x86_64"
                }
            }
        }
        create("prod") {
            dimension = "env"
            // Matches defaultConfig. The ".music" suffix is deliberate: see the
            // Nothing OS audio-classification note above.
        }
    }

    signingConfigs {
        // Both halves have to be there, not just the properties file: it *names*
        // the keystore rather than containing it, and both are gitignored
        // separately, so a checkout can easily end up with the one and not the
        // other. A signing config pointing at a keystore that is not on disk
        // fails the release build outright at validateSigningRelease — which is
        // exactly the failure the unsigned fallback above exists to avoid, so
        // the keystore has to be looked for rather than assumed.
        val store = signing.getProperty("storeFile")?.let { rootProject.file(it) }
        if (store != null && store.exists()) {
            create("release") {
                storeFile = store
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            if (betaSuffix.isNotEmpty()) versionNameSuffix = "-$betaSuffix"
        }
        release {
            // Carried here too — see [betaSuffix]. A sideloaded beta is a
            // release build, and it is the one that most needs the marker.
            if (betaSuffix.isNotEmpty()) versionNameSuffix = "-$betaSuffix"
            /*
             * R8 optimization, shrinking, and obfuscation are enabled for release
             * builds to ensure maximum UI performance, reduced DEX size, and
             * compliance with Google Play Store code optimization thresholds.
             *
             * Reflection-sensitive libraries and serialization models are guarded
             * in proguard-rules.pro.
             */
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Null without a keystore to sign with: the build then produces
            // app-release-unsigned.apk instead of failing outright.
            signingConfig = signingConfigs.findByName("release")
        }
        /*
         * The release build, installable next to the dev and prod apps: same R8,
         * same non-debuggable runtime, signed with the debug key under its own
         * package so it never replaces either. For measuring startup the way
         * users get it and for checking that shrinking broke nothing — a debug
         * build is interpreted and verified at runtime and says little about
         * either. `./gradlew installDevBenchmark`.
         */
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".benchmark"
            matchingFallbacks += listOf("release")
        }
    }
    splits {
        abi {
            isEnable = isProdSplitBuild
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging {
        resources {
            // SMBJ's BouncyCastle and jspecify both ship this descriptor.
            excludes += setOf(
                "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
                "org/bouncycastle/pqc/**",
                "org/bouncycastle/x509/**",
            )
            // The three BouncyCastle jars (bcprov, bcutil, bcpkix) ship one licence between them.
            pickFirsts += setOf("META-INF/LICENSE.md", "META-INF/LICENSE.txt", "META-INF/NOTICE.md")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        // The fork's legacy warnings are cleared; keep lint fatal for new ones.
        abortOnError = true
    }
    testOptions {
        unitTests {
            // Unit tests run against a stub android.jar whose methods throw
            // rather than return. That is the right default for anything whose
            // behaviour depends on the framework, and wrong for android.util.Log
            // — which [TrackLog] calls on every decision the source layer makes,
            // so a test of that layer fails on the logging rather than on the
            // logic it was written to check.
            isReturnDefaultValues = true
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

/*
 * NewPipeExtractor ships its own org.schabi.newpipe.extractor.utils.Utils, and
 * app/src/main/java carries a patched copy at the same package path (see that
 * file for why it exists). A debug build keeps project and library dex separate,
 * so the project copy simply wins at class-load time and the two coexist; a
 * release build merges every input into one dex set, where D8 rejects the
 * duplicate type outright ("Utils is defined multiple times"). So the library's
 * copy is stripped from its jar before it reaches dexing, leaving exactly one
 * definition of the class in the build.
 *
 * The artifact is resolved on its own and non-transitive purely to re-jar it;
 * the transitive dependencies it would otherwise have carried are declared by
 * hand in the dependencies block below, since dropping the module drops them too.
 */
val newPipeExtractorRaw: Configuration by configurations.creating {
    isTransitive = false
    isCanBeConsumed = false
}
dependencies {
    newPipeExtractorRaw("com.github.TeamNewPipe:NewPipeExtractor:v0.26.3")
}
val newPipeExtractorStripped = tasks.register<org.gradle.api.tasks.bundling.Jar>(
    "stripNewPipeExtractorUtils"
) {
    archiveFileName.set("NewPipeExtractor-v0.26.3-noutils.jar")
    destinationDirectory.set(layout.buildDirectory.dir("stripped-libs"))
    from(provider { newPipeExtractorRaw.map { zipTree(it) } }) {
        // The class itself, plus any nested or synthetic siblings the upstream
        // compiler emitted alongside it, so nothing from the jar's Utils survives.
        exclude("org/schabi/newpipe/extractor/utils/Utils.class")
        exclude("org/schabi/newpipe/extractor/utils/Utils\$*.class")
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":sharedUi"))

    // ---- Compose (Material 3) ----
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    // Pinned above the BOM's 1.7.6: [IosOverscroll] uses OverscrollFactory,
    // which that version doesn't have. Newer foundation alongside the BOM's
    // older ui/material3 is a combination Compose supports deliberately —
    // foundation depends on ui, not the reverse — and this exact pairing was
    // already in effect (foundation was reaching 1.10.0 transitively through
    // the liquid-glass library before that dependency was removed).
    // The Compose stack stays on the 1.10 line for the BOM/material3 pairing
    // described above; newer foundation releases move ui/runtime with them.
    //noinspection GradleDependency
    implementation("androidx.compose.foundation:foundation:1.10.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    // 2.11 requires AGP 9.1; 2.10 is the newest for this toolchain.
    //noinspection GradleDependency
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")
    //noinspection GradleDependency
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    // ProcessLifecycleOwner: whether the app is on screen, for the open-app count.
    //noinspection GradleDependency
    implementation("androidx.lifecycle:lifecycle-process:2.10.0")
    // The scheduled check behind "Keep playlists updated"; see PlaylistSync.
    // 1.19 requires AGP 9.1; 1.18 is the newest for this toolchain.
    //noinspection GradleDependency
    implementation("androidx.core:core-ktx:1.18.0")
    implementation("androidx.appcompat:appcompat:1.8.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ---- Media playback: Media3 / ExoPlayer ----
    implementation("androidx.media3:media3-exoplayer:1.11.1")
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.11.1")
    // Audio is progressive, but Apple serves its motion artwork as HLS — this
    // is what lets the animated sleeve play it. See CanvasArtworkPlayer.
    implementation("androidx.media3:media3-exoplayer-hls:1.11.1")
    // Addon servers hand back manifests rather than files, and which kind is
    // the backend's choice, not ours: some serve `.m3u8`, others `.mpd`, for
    // the same track and the same request. Without this artifact a DASH
    // manifest is not merely unplayed — DefaultMediaSourceFactory cannot build
    // a source for it, falls back to progressive, and the extractors try to
    // sniff XML as audio (ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED). See
    // withResolvedStreamType.
    implementation("androidx.media3:media3-exoplayer-dash:1.11.1")
    // FFmpeg audio decoding for what the phone has no decoder of its own for:
    // ALAC on every phone, and AC-4, E-AC-3 / AC-3 (Dolby Atmos music),
    // TrueHD and DTS on phones without Dolby or DTS licensed in. Added as the
    // *last* audio renderer in silenceSkippingRenderers, so a platform decoder
    // still wins wherever one exists. No artifact: the extension's Java half is
    // vendored under app/src/main/java/androidx/media3/decoder/ffmpeg, and
    // libffmpegJNI.so under src/main/jniLibs is built from librempeg (the only
    // FFmpeg line with an AC-4 decoder) by native/ffmpeg/build.sh. It needs
    // media3-decoder, which media3-exoplayer already brings.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-guava:1.11.0")

    // ---- Images: Coil 3 + Palette (dominant colors for the mesh gradient) ----
    implementation("io.coil-kt.coil3:coil-compose:3.0.4")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.0.4")
    implementation("androidx.palette:palette-ktx:1.1.0")

    // ---- Frosted glass / progressive blur (Telegram-style bars) ----
    // Pinned: 1.7+ changes the effect API, and 2.x needs a newer Compose
    // baseline than the rest of the app. Revisit as one dedicated UI pass.
    //noinspection GradleDependency
    implementation("dev.chrisbanes.haze:haze:1.3.1")
    //noinspection GradleDependency
    implementation("dev.chrisbanes.haze:haze-materials:1.3.1")

    // ---- Innertube (YouTube Music) client: Ktor + kotlinx.serialization ----
    // Ktor and serialization are held at InnerTubeX's versions (below) so the
    // upgrade it forces is explicit rather than resolved behind our backs.
    implementation("io.ktor:ktor-client-core:3.5.2")
    implementation("io.ktor:ktor-client-okhttp:3.5.2")
    implementation("io.ktor:ktor-client-content-negotiation:3.5.2")
    implementation("io.ktor:ktor-serialization-kotlinx-json:3.5.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // ---- YouTube stream extraction: live-benchmarked client catalog + cipher tiers ----
    implementation("com.github.MetrolistGroup.innertubex:innertubex-android:v0.7.0")

    // ---- Stream resolution: NewPipe solves YouTube's signature + `n` throttling ----
    // Pinned to v0.26.3, not the newer v0.26.4: v0.26.4's player-JS parser fails with
    // "Could not parse deobfuscation function" on the current player build, which blocks
    // WEB_REMIX's ciphered formats entirely. v0.26.3 solves the same signatures cleanly
    // against the same player JS — confirmed side by side against PixelMusic-ref, which
    // pins v0.26.3 and doesn't hit the parse failure.
    //
    // Consumed as a stripped jar rather than as the module, so its own
    // Utils.class does not reach dexing. See newPipeExtractorStripped above; the
    // transitive dependencies the module would have brought are listed here
    // because dropping its artifact drops them too. If the version changes,
    // re-derive this list with
    //   ./gradlew :app:dependencies --configuration prodReleaseRuntimeClasspath
    implementation(files(newPipeExtractorStripped))
    implementation("com.github.TeamNewPipe:nanojson:e9d656ddb49a412a5a0a5d5ef20ca7ef09549996")
    implementation("org.jsoup:jsoup:1.22.2")
    // Required by InnerTubeX's player-client metadata at runtime, even though
    // the app no longer has a canvas protobuf parser of its own.
    implementation("com.google.protobuf:protobuf-javalite:4.35.0")
    implementation("com.google.code.findbugs:jsr305:3.0.2")
    implementation("org.mozilla:rhino:1.8.1")

    // ---- Auth/session storage ----
    implementation("androidx.security:security-crypto:1.1.0")

    // ---- SMB file shares: pure-Java SMB2/3 client (listing + streaming) ----
    implementation("com.hierynomus:smbj:0.15.0")


    // ---- Casting: Google Cast sender + the route discovery it sits on ----
    // The framework and the router only. media3-cast is left out on purpose:
    // its CastPlayer hands the receiver whatever URI a MediaItem carries, and
    // ours are `cosbeats://` addresses that only the service's resolver can
    // turn into a real stream — see [com.cosbeats.music.playback.cast.CastPlayback].
    // Cast 23 is a sender API break; keep the tested 22.x pairing until the
    // receiver path can be re-run on devices.
    //noinspection GradleDependency
    implementation("com.google.android.gms:play-services-cast-framework:22.2.0")
    // 1.9 also needs AGP 9.1; stay on the router that pairs with Cast 22.
    //noinspection GradleDependency
    implementation("androidx.mediarouter:mediarouter:1.8.1")

    // ---- Room Database ----
    val room_version = "2.8.5"
    implementation("androidx.room:room-runtime:$room_version")
    implementation("androidx.room:room-ktx:$room_version")
    kapt("androidx.room:room-compiler:$room_version")

    // ---- Background import jobs ----
    // 2.10 is the newest line that pairs with this project's AGP/Compose toolchain.
    //noinspection GradleDependency
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    testImplementation("junit:junit:4.13.2")
    // A real HTTP server for the addon tests. The addon protocol is entirely
    // "what does this app send, and what does it do with what comes back", and
    // a hand-rolled fake of the client would be a test of the fake. Pinned to
    // the OkHttp version already on the runtime classpath.
    testImplementation("com.squareup.okhttp3:mockwebserver:5.3.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}

/*
 * A debug APK lands on the device uncompiled — `dumpsys package dexopt` reports
 * it as run-from-apk — so every launch verifies the whole app's classes at
 * runtime before a line of our code runs. Measured on the BlueStacks box, that
 * was about two seconds of every cold start and most of why the dev build felt
 * so much slower than a release one. `verify` is the cheapest filter that
 * removes it (~15s once per install), and unlike `speed` it leaves the debug
 * build debuggable exactly as before.
 *
 * Runs after `installDevDebug` from the command line. Android Studio's Run
 * button deploys on its own and never reaches this task, so from there run
 * `./gradlew verifyDevInstall` after installing.
 */
/*
 * A release that is not signed with the release key is not a release. This
 * used to fall through to AGP's unsigned APK, which looks successful until
 * somebody tries to install or upload it. Fail the assembled/bundled release
 * tasks before packaging when the keystore is absent.
 */
val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    group = "verification"
    description = "Fails release packaging when no release keystore is configured."
    doLast {
        if (android.signingConfigs.findByName("release") == null) {
            throw GradleException(
                "Release signing is not configured. Add keystore.properties and the JKS " +
                    "named by storeFile before running a release build.",
            )
        }
    }
}
tasks.matching {
    (it.name.startsWith("assemble") || it.name.startsWith("bundle")) &&
        it.name.endsWith("Release")
}.configureEach { dependsOn(validateReleaseSigning) }

val verifyDevInstall = tasks.register("verifyDevInstall") {
    group = "install"
    description = "Pre-verifies the installed dev build on every connected device."
    val adb = androidComponents.sdkComponents.adb
    doLast {
        val adbPath = adb.get().asFile.absolutePath
        val serials = ProcessBuilder(adbPath, "devices").start()
            .inputStream.bufferedReader().readLines()
            .drop(1)
            .mapNotNull { line -> line.split('\t').takeIf { it.size == 2 && it[1] == "device" }?.get(0) }
        serials.forEach { serial ->
            logger.lifecycle("verifyDevInstall: compiling com.cosbeats.music.dev on $serial")
            ProcessBuilder(
                adbPath, "-s", serial, "shell", "cmd", "package", "compile",
                "-m", "verify", "-f", "com.cosbeats.music.dev",
            ).inheritIO().start().waitFor()
        }
    }
}
tasks.matching { it.name == "installDevDebug" }.configureEach { finalizedBy(verifyDevInstall) }

/*
 * The debug packager updates an existing APK in place when only some DEX
 * entries changed. When entries shrink or are renumbered, the old local-entry
 * space is left behind as zero-filled gaps between DEX files, which can add
 * close to a megabyte to the APK even though no new classes were added.
 *
 * Write the dev-debug APK fresh every time so it can never inherit that stale
 * space. Only the packaging step is repeated; compilation and dexing keep their
 * normal incremental behaviour.
 */
val devDebugApkDir = layout.buildDirectory.dir("outputs/apk/dev/debug")
val devDebugPackagingIncrementalDir = layout.buildDirectory.dir("intermediates/incremental/packageDevDebug")
tasks.matching { it.name == "packageDevDebug" }.configureEach {
    outputs.upToDateWhen { false }
    doFirst {
        devDebugApkDir.get().asFile
            .listFiles { file -> file.isFile && file.extension == "apk" }
            ?.forEach { it.delete() }
        devDebugPackagingIncrementalDir.get().asFile.deleteRecursively()
    }
}
