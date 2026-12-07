import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    // iOS: 핵심 기능 완성 후 iosArm64() / iosSimulatorArm64() 추가 예정

    sourceSets {
        commonMain.dependencies {
            implementation(projects.shared)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.resources)
        }
        // Android 와 PC(JVM) 가 함께 쓰는 코드 (zip 골라내기 등)
        androidMain { kotlin.srcDir("src/jvmShared/kotlin") }
        jvmMain { kotlin.srcDir("src/jvmShared/kotlin") }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.work)
            implementation(libs.kotlinx.coroutines.android)
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}

android {
    namespace = "world.looin.app"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "world.looin.app"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 10
        versionName = "0.8.0"
    }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1,INDEX.LIST,io.netty.versions.properties}" } }
    buildTypes { getByName("release") { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

compose.resources {
    packageOfResClass = "world.looin.app.generated.resources"
}

compose.desktop {
    application {
        mainClass = "world.looin.app.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            packageName = "Akael"
            packageVersion = "1.0.0"
            windows { menuGroup = "Akael"; upgradeUuid = "6f1f6c1e-5b8a-4a8e-9d1e-1c0a8f5b7a21" }
        }
    }
}

// 채팅 화면을 이미지로 그려보는 개발용 작업: ./gradlew :composeApp:showcase
tasks.register<JavaExec>("showcase") {
    val jvmCompilation = kotlin.jvm().compilations["main"]
    classpath(jvmCompilation.output.allOutputs, jvmCompilation.runtimeDependencyFiles)
    mainClass.set("world.looin.app.debug.ShowcaseKt")
    args(layout.buildDirectory.dir("showcase").get().asFile.absolutePath)
    dependsOn(jvmCompilation.compileTaskProvider)
}

// 실제 앱을 서버에 붙여 화면을 차례로 캡처: ./gradlew :composeApp:tour -Ptour="url token outDir [redditPostId dcPostId]"
tasks.register<JavaExec>("tour") {
    val jvmCompilation = kotlin.jvm().compilations["main"]
    classpath(jvmCompilation.output.allOutputs, jvmCompilation.runtimeDependencyFiles)
    mainClass.set("world.looin.app.debug.AppTourKt")
    args((project.findProperty("tour") as String? ?: "").split(" ").filter { it.isNotBlank() })
    dependsOn(jvmCompilation.compileTaskProvider)
}

// 개발용: ./gradlew :composeApp:importCheck -Pargs="url token file"
tasks.register<JavaExec>("importCheck") {
    val jvmCompilation = kotlin.jvm().compilations["main"]
    classpath(jvmCompilation.output.allOutputs, jvmCompilation.runtimeDependencyFiles)
    mainClass.set("world.looin.app.debug.ImportCheckKt")
    jvmArgs("-Xmx128m")
    args((project.findProperty("args") as String? ?: "").split(" ").filter { it.isNotBlank() })
    dependsOn(jvmCompilation.compileTaskProvider)
}
