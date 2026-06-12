package ai.pianisticism.mltuning

import java.io.File

/**
 * データセット収集 CLI: ./gradlew :mltuning:generateDataset
 * 合成演奏 → 特徴量 CSV（train/eval）を出力する。
 * 学習だけやり直したいとき・特徴量分布を眺めたいときに使う。
 */
fun main(args: Array<String>) {
    val outDir = File(args.getOrElse(0) { "build/dataset" })
    val trainCount = args.getOrNull(1)?.toInt() ?: 1200
    val evalCount = args.getOrNull(2)?.toInt() ?: 240

    println("Collecting $trainCount train samples (synthesized performances)...")
    val train = DatasetBuilder.build(trainCount, seed = TRAIN_SEED) { n ->
        if (n % 100 == 0) println("  train $n/$trainCount")
    }
    println("Collecting $evalCount eval samples...")
    val eval = DatasetBuilder.build(evalCount, seed = EVAL_SEED) { n ->
        if (n % 100 == 0) println("  eval $n/$evalCount")
    }

    val trainCsv = File(outDir, "train.csv")
    val evalCsv = File(outDir, "eval.csv")
    DatasetBuilder.writeCsv(train, trainCsv)
    DatasetBuilder.writeCsv(eval, evalCsv)
    println("Wrote ${trainCsv.absolutePath} (${train.size} rows)")
    println("Wrote ${evalCsv.absolutePath} (${eval.size} rows)")
}

/** 学習データの seed。評価側と必ず分ける。 */
const val TRAIN_SEED = 42L

/** ホールドアウト評価の seed（:mltuning:test も同じ流儀で別 seed を使う）。 */
const val EVAL_SEED = 4242L
