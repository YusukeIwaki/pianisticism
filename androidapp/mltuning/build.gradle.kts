plugins {
    alias(libs.plugins.kotlin.jvm)
}

// AI レッスンモデル（Evaluator）のチューニングパイプライン。アプリを起動せずに
//   1. データセット収集: ./gradlew :mltuning:generateDataset
//   2. 学習:            ./gradlew :mltuning:trainModel   （:core のリソースへモデルを書き出す）
//   3. 単体評価:        ./gradlew :mltuning:test         （ホールドアウトでモデル品質を検証）
// が完結する。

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
    implementation(project(":core"))
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("generateDataset") {
    group = "mltuning"
    description = "合成演奏からラベル付き特徴量データセット（CSV）を build/dataset/ に生成する"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("ai.pianisticism.mltuning.GenerateDatasetKt")
    args(layout.buildDirectory.dir("dataset").get().asFile.absolutePath)
}

tasks.register<JavaExec>("trainModel") {
    group = "mltuning"
    description = "Evaluator モデルを学習し、:core のリソース（evaluator-model.txt）へ書き出す"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("ai.pianisticism.mltuning.TrainModelKt")
    args(
        rootProject.layout.projectDirectory
            .file("core/src/main/resources/ai/pianisticism/analysis/evaluator-model.txt")
            .asFile.absolutePath,
    )
}
