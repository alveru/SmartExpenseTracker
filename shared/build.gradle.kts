import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.ktorfit)
    alias(libs.plugins.kotlinx.serialization)

    id("app.cash.sqldelight")
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
        iosTarget.binaries.all {
            linkerOpts.add("-lsqlite3")
        }
    }
    android {
        namespace = "com.lexuga.smartexpensetracker.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)

            implementation(libs.ktor.client.okhttp)

            implementation("app.cash.sqldelight:android-driver:2.4.1")
            implementation("io.insert-koin:koin-android:4.2.2")
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)

            implementation("app.cash.sqldelight:native-driver:2.4.1")
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            // koin

            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)

            // ktor

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.content.negotiation)
            implementation(libs.ktor.kotlinx.json)

            // SQLdelight

            implementation("app.cash.sqldelight:coroutines-extensions:2.4.1")

            // for handling dates
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.8.0")
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

sqldelight {
    databases {
        create("ExpenseDatabase") {
            packageName.set("com.lexuga.smartexpensetracker.data.local")
        }
    }
}
dependencies {
    add("kspCommonMainMetadata", libs.ktorfit.compiler)
    add("kspIosSimulatorArm64", libs.ktor.client.okhttp)
    add("kspAndroid", libs.ktorfit.compiler)
    add("kspIosSimulatorArm64", libs.ktorfit.compiler)
    add("kspIosArm64", libs.ktorfit.compiler)

    androidRuntimeClasspath(libs.compose.uiTooling)
}

val generateSecretsTask = tasks.register("generateSecrets") {
    val outputDir = layout.buildDirectory.dir("generated/secrets/kotlin")
    val propsFile = rootProject.file("local.properties")
    val exists = propsFile.exists()
    inputs.files(propsFile)
    outputs.dir(outputDir)
    doLast {

        val apiKey = if (exists) {
            propsFile.readLines()
                .firstOrNull { it.trim().startsWith("GEMINI_API_KEY=") }
                ?.substringAfter("=")
                ?.trim()
                ?: ""
        } else {
            ""
        }

        val file = outputDir.get().file("com/lexuga/expensetracker/data/ai/Secrets.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package com.lexuga.expensetracker.data.ai

            object Secrets {
                const val GEMINI_API_KEY = "$apiKey"
            }
            """.trimIndent()
        )
    }
}

kotlin.sourceSets.commonMain {
    kotlin.srcDir(generateSecretsTask)
}

