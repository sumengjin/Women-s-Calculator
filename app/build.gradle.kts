import java.util.Base64

plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
android {
 namespace = "app.atelier.womenscalculator.nativeapp"
 compileSdk = 35
 defaultConfig {
  applicationId = "app.atelier.womenscalculator.nativeapp"
  minSdk = 26
  targetSdk = 35
  versionCode = 1
  versionName = "1.0.0-alpha01"
  testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 }
 // This project has its own signing key. Never commit the keystore or passwords.
 // GitHub Actions secrets (or local environment variables) are read only when all
 // three values are present. ANDROID_KEY_PASSWORD is intentionally used for both
 // storePassword and keyPassword, as configured for this project.
 val signingKeyBase64 = System.getenv("ANDROID_KEYSTORE_BASE64")
 val signingKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
 val signingKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
 val hasReleaseSigning = listOf(signingKeyBase64, signingKeyAlias, signingKeyPassword).all { !it.isNullOrBlank() }

 if (hasReleaseSigning) {
  val signingDirectory = layout.buildDirectory.dir("secure-signing").get().asFile
  val signingFile = signingDirectory.resolve("womens-calculator-release.jks")
  signingDirectory.mkdirs()
  signingFile.writeBytes(Base64.getDecoder().decode(signingKeyBase64))
  signingConfigs {
   create("release") {
    storeFile = signingFile
    storePassword = signingKeyPassword
    keyAlias = signingKeyAlias
    keyPassword = signingKeyPassword
   }
  }
 }

 buildTypes {
  debug { applicationIdSuffix = ".debug" }
  release {
   isMinifyEnabled = true
   proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
   if (hasReleaseSigning) signingConfig = signingConfigs.getByName("release")
  }
 }
 buildFeatures { compose = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
 val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
 implementation(composeBom)
 androidTestImplementation(composeBom)
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
 implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
 implementation("androidx.datastore:datastore-preferences:1.1.2")
 implementation("androidx.room:room-runtime:2.6.1")
 implementation("androidx.room:room-ktx:2.6.1")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
 implementation("com.squareup.okhttp3:okhttp:4.12.0")
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
 androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
 androidTestImplementation("androidx.compose.ui:ui-test-junit4")
 debugImplementation("androidx.compose.ui:ui-tooling")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
