import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

// ─── AdMob-IDs ──────────────────────────────────────────────────────────────
// Debug nutzt Googles Test-IDs. Release braucht die echten IDs der Spielzettel-App:
//   ./gradlew bundleRelease -PadmobAppId=ca-app-pub-…~… -PadmobBannerId=ca-app-pub-…/…
val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
val testAdmobBannerId = "ca-app-pub-3940256099942544/6300978111"
val admobAppId = providers.gradleProperty("admobAppId").orNull
val admobBannerId = providers.gradleProperty("admobBannerId").orNull

android {
    namespace = "de.flinkeldein.spielzettel"
    // compileSdk 37 verlangen die AndroidX-Bibliotheken, das Laufzeitverhalten hängt an targetSdk.
    compileSdk = 37

    defaultConfig {
        // Nach der ersten Veröffentlichung nie mehr ändern.
        applicationId = "de.flinkeldein.spielzettel"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    signingConfigs {
        // Nur vorhanden, wenn die Umgebungsvariablen gesetzt sind (wie bei Bilder-Sudoku).
        val storePassword = System.getenv("SIGNING_STORE_PASSWORD")
        if (storePassword != null) {
            create("release") {
                storeFile = file("keystore.jks")
                this.storePassword = storePassword
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = testAdmobAppId
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$testAdmobBannerId\"")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            manifestPlaceholders["admobAppId"] = admobAppId ?: ""
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${admobBannerId ?: ""}\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

// Ohne gültige App-ID stürzt das AdMob-SDK beim Start ab. Lieber den Build abbrechen.
val checkAdmobIds by tasks.registering {
    val complete = admobAppId != null && admobBannerId != null
    doLast {
        if (!complete) throw GradleException("Release-Build braucht -PadmobAppId=… und -PadmobBannerId=…")
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkAdmobIds) }

// ─── Spielzettel einbauen ───────────────────────────────────────────────────
// Die Web-App liegt im Hauptordner des Repos und wird bei jedem Build in die App kopiert.
abstract class CopyWebApp : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val web: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.sync {
            from(web.asFileTree)
            into(outputDir.dir("web"))
        }
    }
}

val copyWebApp by tasks.registering(CopyWebApp::class) {
    web.from(fileTree(rootDir.parentFile) {
        include("index.html", "manifest.webmanifest", "css/**", "js/**", "icons/**")
    })
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyWebApp, CopyWebApp::outputDir)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.webkit)
    implementation(libs.install.referrer)
    implementation(libs.play.services.ads)
    implementation(libs.google.ump.consent)

    testImplementation(libs.junit)
}
