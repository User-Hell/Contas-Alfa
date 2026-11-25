plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
    id("com.google.devtools.ksp") version "2.2.21-2.0.4"
    id("androidx.room") version "2.8.4"
}
android {
    namespace = "br.com.contasalfa"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.com.contasalfa"
        minSdk = 26
        targetSdk = 36
        versionCode = 24
        versionName = "0.13.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures { compose = true }
    testOptions.unitTests.all { it.testLogging.events("passed", "failed", "skipped") }
    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("receipt-model"))

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
kotlin { jvmToolchain(17) }
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("com.google.android.material:material:1.13.0")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.12.2")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.10.0")
    implementation("androidx.datastore:datastore-preferences:1.1.7")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-gif:3.3.0")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    ksp("androidx.room:room-compiler:2.8.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.12.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}

val prepareReceiptModel by tasks.registering {
    val revision = "e12c65a915945e4c28e237a9b52bc4a8f39a0cec"
    val assetPath = layout.buildDirectory.dir("receipt-model")
    inputs.property("modelRevision", revision)
    outputs.dir(assetPath)
    doLast {
        val root = assetPath.get().asFile.apply { mkdirs() }
        val upstream = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_best/$revision"
        val assets = mapOf("script/Latin.traineddata" to "Latin.traineddata", "LICENSE" to "OCR-LICENSE.txt")
        for ((remote, asset) in assets) {
            val connection = uri("$upstream/$remote").toURL().openConnection()
            connection.connectTimeout = 30_000
            connection.readTimeout = 90_000
            val output = root.resolve(asset)
            connection.getInputStream().use { input -> output.outputStream().use { input.copyTo(it) } }
            check(output.length() > if (asset.endsWith(".traineddata")) 90_000_000L else 1_000L)
        }
    }
}
tasks.named("preBuild") { dependsOn(prepareReceiptModel) }
