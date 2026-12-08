import java.awt.AlphaComposite
import java.awt.Color as AwtColor
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.util.Base64
import javax.imageio.ImageIO

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.example"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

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
      storeFile = file("${rootDir}/debug.keystore")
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
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all { test ->
        val cachedSdkDir = File("/home/appuser/.m2/repository/org/robolectric/android-all-instrumented/16-robolectric-13921718-i7")
        if (cachedSdkDir.isDirectory) {
          test.systemProperty("robolectric.offline", "true")
          test.systemProperty("robolectric.dependency.dir", cachedSdkDir.absolutePath)
        }
      }
    }
  }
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

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  val localSherpaAar = layout.projectDirectory.file("libs/sherpa-onnx-2.0.3.aar").asFile
  if (localSherpaAar.isFile && localSherpaAar.length() > 0L) {
    implementation(files(localSherpaAar))
  } else {
    implementation("com.k2fsa.sherpa.onnx:sherpa-onnx:2.0.3@aar")
  }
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
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // Uncomment to use Firestore:
  // implementation(libs.firebase.firestore)

  // Uncomment ALL FOUR of the following dependencies together to use Firebase Auth and Google
  // Sign-In via Credential Manager:
  // implementation(libs.firebase.auth)
  // implementation(libs.androidx.credentials)
  // implementation(libs.androidx.credentials.play.services)
  // implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation(libs.zxing.core)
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
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class EnsureDebugKeystoreTask : DefaultTask() {
  @get:Internal abstract val keystoreFile: RegularFileProperty
  @get:Internal abstract val base64KeystoreFile: RegularFileProperty

  @TaskAction
  fun ensureKeystore() {
    val keystore = keystoreFile.get().asFile
    if (keystore.exists()) return
    keystore.parentFile?.mkdirs()

    val base64File = base64KeystoreFile.get().asFile
    if (base64File.exists() && base64File.length() > 0L) {
      val cleaned = base64File.readText().replace(Regex("\\s+"), "")
      keystore.writeBytes(Base64.getDecoder().decode(cleaned))
      return
    }

    val javaHome = System.getProperty("java.home")
    val isWindows = System.getProperty("os.name").lowercase().contains("win")
    val keytoolName = if (isWindows) "keytool.exe" else "keytool"
    val keytoolFromHome = File(javaHome, "bin/$keytoolName")
    val keytoolExec = if (keytoolFromHome.exists()) keytoolFromHome.absolutePath else keytoolName

    val process =
      ProcessBuilder(
          keytoolExec,
          "-genkeypair",
          "-keystore",
          keystore.absolutePath,
          "-storepass",
          "android",
          "-alias",
          "androiddebugkey",
          "-keypass",
          "android",
          "-keyalg",
          "RSA",
          "-keysize",
          "2048",
          "-validity",
          "10000",
          "-dname",
          "CN=Android Debug,O=Android,C=US",
        )
        .redirectErrorStream(true)
        .start()
    val output = process.inputStream.bufferedReader().readText()
    val exitCode = process.waitFor()
    if (exitCode != 0) {
      throw GradleException("Failed to generate debug.keystore (exit $exitCode): $output")
    }
  }
}

val ensureDebugKeystore =
  tasks.register<EnsureDebugKeystoreTask>("ensureDebugKeystore") {
    keystoreFile.set(rootProject.layout.projectDirectory.file("debug.keystore"))
    base64KeystoreFile.set(rootProject.layout.projectDirectory.file("debug.keystore.base64"))
    outputs.upToDateWhen { (it as EnsureDebugKeystoreTask).keystoreFile.get().asFile.exists() }
  }

tasks
  .matching {
    it.name in setOf("validateSigningDebug", "writeDebugSigningConfigVersions", "packageDebug")
  }
  .configureEach { dependsOn(ensureDebugKeystore) }

abstract class GenerateAuraBrandResourcesTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val logoBase64File: RegularFileProperty

  @get:OutputDirectory
  abstract val outputResDir: DirectoryProperty

  @TaskAction
  fun generate() {
    System.setProperty("java.awt.headless", "true")
    val rawBase64 = logoBase64File.get().asFile.readText().replace(Regex("\\s+"), "")
    val jpgBytes = Base64.getDecoder().decode(rawBase64)

    val drawableNodpiDir = File(outputResDir.get().asFile, "drawable-nodpi")
    drawableNodpiDir.mkdirs()

    // In-app Aura Player brand logo (R.drawable.aura_app_logo)
    File(drawableNodpiDir, "aura_app_logo.jpg").writeBytes(jpgBytes)

    // Adaptive launcher foreground (R.drawable.ic_launcher_aura_fg)
    // 432x432 canvas with 312x312 rounded-square artwork centered in the adaptive icon safe zone.
    val fgCanvasSize = 432
    val fgArtSize = 312
    val fgOffset = (fgCanvasSize - fgArtSize) / 2
    val fgImage = BufferedImage(fgCanvasSize, fgCanvasSize, BufferedImage.TYPE_INT_ARGB)
    val g: Graphics2D = fgImage.createGraphics()
    try {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
      g.composite = AlphaComposite.Clear
      g.fillRect(0, 0, fgCanvasSize, fgCanvasSize)
      g.composite = AlphaComposite.SrcOver

      g.clip = RoundRectangle2D.Float(
        fgOffset.toFloat(),
        fgOffset.toFloat(),
        fgArtSize.toFloat(),
        fgArtSize.toFloat(),
        56f,
        56f
      )

      val decoded = ImageIO.read(ByteArrayInputStream(jpgBytes))
      if (decoded != null) {
        g.drawImage(decoded, fgOffset, fgOffset, fgArtSize, fgArtSize, null)
      } else {
        g.color = AwtColor(0x07, 0x0B, 0x14)
        g.fillRect(fgOffset, fgOffset, fgArtSize, fgArtSize)
      }
    } finally {
      g.dispose()
    }
    ImageIO.write(fgImage, "png", File(drawableNodpiDir, "ic_launcher_aura_fg.png"))
  }
}

androidComponents {
  onVariants { variant ->
    val capName = variant.name.replaceFirstChar { it.uppercase() }
    val brandTask = tasks.register<GenerateAuraBrandResourcesTask>("generate${capName}AuraBrandResources") {
      logoBase64File.set(layout.projectDirectory.file("aura_app_logo.jpg.base64"))
    }
    variant.sources.res?.addGeneratedSourceDirectory(
      brandTask,
      GenerateAuraBrandResourcesTask::outputResDir
    )
  }
}




