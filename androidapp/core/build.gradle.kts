plugins {
    alias(libs.plugins.kotlin.jvm)
}

// アプリ（:app）と ML パイプライン（:mltuning）の双方から使う純粋 Kotlin（Android 非依存）。
// domain（モデル・seam インターフェース）、analysis（音響解析・学習済み評価器）、
// synth（データセット生成用の演奏シンセサイザ）を含む。

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    testImplementation(libs.junit)
}
