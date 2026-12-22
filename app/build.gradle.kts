import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.io.File
import javax.inject.Inject

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }
  sourceSets {
    getByName("main") {
      // These optional boss variants are downloaded through the in-app content updater.
      assets.exclude("models/Skeleton_Mage.glb", "models/Skeleton_Rogue.glb")
    }
  }

  defaultConfig {
    applicationId = "com.aistudio.starvale.mmoqrz"
    minSdk = 24
    targetSdk = 37
    versionCode = (project.findProperty("appVersionCode") as? String)?.toIntOrNull() ?: 1
    versionName = (project.findProperty("appVersionName") as? String)?.takeIf { it.isNotBlank() } ?: "1.0.0"

    val githubRepo = ((project.findProperty("githubRepo") as? String)?.takeIf { it.isNotBlank() } ?: "mansicin-droid/online")
      .replace("\"", "")
      .trim()
    buildConfigField("String", "GITHUB_REPO", "\"$githubRepo\"")

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/signing/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

val natives: Configuration by configurations.creating

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  // implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)

  // Firebase Spark (free plan): Realtime Database + Anonymous Authentication only
  implementation(libs.firebase.database)
  implementation(libs.firebase.auth)

  // libGDX + KTX + gdx-gltf (for CC0 Kenney .glb/.gltf models)
  implementation(libs.gdx.core)
  implementation(libs.gdx.backend.android)
  implementation(libs.ktx.app)
  implementation(libs.ktx.math)
  implementation(libs.ktx.graphics)
  implementation(libs.gdx.gltf)

  // Free P2P WebRTC voice chat (signaling via Firebase Realtime Database)
  implementation(libs.stream.webrtc.android)

  natives(variantOf(libs.gdx.platform) { classifier("natives-armeabi-v7a") })
  natives(variantOf(libs.gdx.platform) { classifier("natives-arm64-v8a") })
  natives(variantOf(libs.gdx.platform) { classifier("natives-x86") })
  natives(variantOf(libs.gdx.platform) { classifier("natives-x86_64") })

  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}

abstract class CopyNativesTask : DefaultTask() {
  @get:InputFiles
  abstract val nativeJars: ConfigurableFileCollection

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @get:Inject
  abstract val archiveOperations: ArchiveOperations

  @get:Inject
  abstract val fileSystemOperations: FileSystemOperations

  @TaskAction
  fun extractNatives() {
    val base = outputDir.get().asFile
    listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64").forEach { abi ->
      File(base, abi).mkdirs()
    }
    nativeJars.files.forEach { jar ->
      val targetAbi = when {
        jar.name.contains("armeabi-v7a") -> "armeabi-v7a"
        jar.name.contains("arm64-v8a") -> "arm64-v8a"
        jar.name.contains("x86_64") -> "x86_64"
        jar.name.contains("x86") -> "x86"
        else -> null
      }
      if (targetAbi != null) {
        fileSystemOperations.copy {
          from(archiveOperations.zipTree(jar))
          into(File(base, targetAbi))
          include("*.so")
        }
      }
    }
  }
}

val copyAndroidNatives by tasks.registering(CopyNativesTask::class) {
  nativeJars.from(natives)
  outputDir.set(layout.projectDirectory.dir("src/main/jniLibs"))
}

tasks.named("preBuild") { dependsOn(copyAndroidNatives) }
