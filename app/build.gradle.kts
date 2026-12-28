import java.security.KeyStore
import java.security.MessageDigest

plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
    id("com.google.devtools.ksp") version "2.2.21-2.0.4"
    id("androidx.room") version "2.8.4"
}
val arcanumKey = providers.environmentVariable("ARCANUM_KEYSTORE")
val arcanumPassword = providers.environmentVariable("ARCANUM_KEYSTORE_PASSWORD")
val testSigning = providers.gradleProperty("arcanum.ciTestSigning").orNull == "true"
val ciAllowed = providers.environmentVariable("GITHUB_ACTIONS").orNull == "true"
check(!testSigning || ciAllowed) { "A chave temporária serve apenas para a automação de testes do GitHub." }

val previewBuild = providers.gradleProperty("arcanum.preview").orNull == "true"
check(!previewBuild || (ciAllowed && testSigning)) { "O Preview só pode ser gerado no CI com assinatura de teste." }

val registrationTest = providers.gradleProperty("arcanum.registrationTest").orNull == "true"
check(!registrationTest || (ciAllowed && testSigning)) { "O APK de teste de cadastros exige assinatura de teste no CI." }

android {
    testBuildType = providers.gradleProperty("arcanum.testBuildType").orElse("debug").get()
    signingConfigs {
        create("arcanum") {
            val key = arcanumKey.orNull ?: error("Defina ARCANUM_KEYSTORE com o caminho do seu arquivo .p12.")
            storeFile = file(key)
            check(storeFile?.isFile == true) { "Arquivo de assinatura não encontrado." }
            storeType = "PKCS12"
            storePassword = arcanumPassword.orNull ?: error("Defina ARCANUM_KEYSTORE_PASSWORD.")
            keyAlias = "arcanum"
            keyPassword = storePassword
            if (!testSigning) {
                val certificate = KeyStore.getInstance("PKCS12").apply {
                    checkNotNull(storeFile).inputStream().use { load(it, checkNotNull(storePassword).toCharArray()) }
                }.getCertificate("arcanum")
                val fingerprint = MessageDigest.getInstance("SHA-256").digest(checkNotNull(certificate).encoded)
                    .joinToString("") { "%02x".format(it.toInt() and 0xff) }
                check(fingerprint == "ebd9917f49d9dec5780d09c083c852f34680fe58034b4e7620942c836970be91") {
                    "Esta chave não é a chave fixa do Arcanum e não pode ser usada para atualizar o app."
                }
            }
        }
    }
    buildTypes {
        getByName("debug") { signingConfig = signingConfigs.getByName("arcanum") }
        getByName("release") { signingConfig = signingConfigs.getByName("arcanum") }
    }
    namespace = "br.com.contasalfa"
    compileSdk = 36

    defaultConfig {
        check(!previewBuild || !registrationTest)
        manifestPlaceholders["launcherLabel"] = if (previewBuild) "Preview Arcanum" else "@string/app_name"
        applicationId = when {
            registrationTest -> "br.com.contasalfa.cadastros.test"
            previewBuild -> "br.com.contasalfa.preview"
            else -> "br.com.contasalfa"
        }
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("arcanum.versionCode").orNull?.toInt() ?: 39
        versionName = providers.gradleProperty("arcanum.versionName").orNull ?: "0.20.7"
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
    implementation("androidx.work:work-runtime-ktx:2.10.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
    implementation("io.coil-kt.coil3:coil-gif:3.3.0")
    implementation("androidx.room:room-runtime:2.8.4")
    implementation("androidx.room:room-ktx:2.8.4")
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    ksp("androidx.room:room-compiler:2.8.4")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2025.12.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation(platform("androidx.compose:compose-bom:2025.12.00"))
    debugImplementation("androidx.compose.ui:ui-test-manifest")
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
