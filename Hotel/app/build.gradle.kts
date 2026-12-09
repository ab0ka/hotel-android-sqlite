plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.hotel"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.hotel"
        minSdk = 24
        targetSdk = 37
        versionCode = 5
        versionName = "5.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}

/* Сайт пен веб-панель (../web) APK ішіне assets/web ретінде көшіріледі: бір ғана нұсқа, қолмен көшіру қажет емес */
abstract class WebAssetsTask : DefaultTask() {
    @get:InputDirectory
    abstract val webDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile.resolve("web")
        out.deleteRecursively()
        out.mkdirs()
        val keep = setOf("html", "js", "webp", "jpg", "mp4")
        webDir.get().asFile.listFiles()!!.filter { it.isFile && it.extension in keep }
            .forEach { it.copyTo(out.resolve(it.name), overwrite = true) }
    }
}

val webAssets = tasks.register<WebAssetsTask>("webAssets") {
    webDir.set(rootProject.layout.projectDirectory.dir("../web"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(webAssets, WebAssetsTask::outputDir)
    }
}
