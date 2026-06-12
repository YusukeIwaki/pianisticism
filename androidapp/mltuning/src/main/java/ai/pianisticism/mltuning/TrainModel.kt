package ai.pianisticism.mltuning

import java.io.File

/**
 * 学習 CLI: ./gradlew :mltuning:trainModel
 * データセットを合成（または build/dataset/train.csv を再利用）して MLP を学習し、
 * :core のリソース evaluator-model.txt へ書き出す。
 * 書き出したモデルは ./gradlew :mltuning:test のホールドアウト評価で検証する。
 */
fun main(args: Array<String>) {
    val modelOut = File(args.getOrElse(0) {
        "../core/src/main/resources/ai/pianisticism/analysis/evaluator-model.txt"
    })
    val cachedCsv = File("build/dataset/train.csv")

    val samples = if (cachedCsv.exists()) {
        println("Reusing dataset ${cachedCsv.absolutePath}")
        DatasetBuilder.readCsv(cachedCsv)
    } else {
        println("Collecting 1200 train samples (run :mltuning:generateDataset first to cache)...")
        DatasetBuilder.build(1200, seed = TRAIN_SEED) { n ->
            if (n % 100 == 0) println("  $n/1200")
        }
    }
    println("Training MLP on ${samples.size} samples...")
    val result = Trainer().train(samples)
    println("train MSE = ${result.trainMse}, validation MSE = ${result.validationMse}")

    modelOut.parentFile?.mkdirs()
    modelOut.bufferedWriter().use { result.model.save(it) }
    println("Wrote ${modelOut.absolutePath}")
    println("Next: ./gradlew :mltuning:test  (hold-out evaluation of the shipped model)")
}
