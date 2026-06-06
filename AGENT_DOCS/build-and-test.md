# ビルドと検証（エージェント向け詳細）

## 必須の環境変数（このマシン固有・リポジトリには無い）

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
```

`local.properties` は置いていない。`ANDROID_HOME` 環境変数で SDK を解決する。

## コマンド（Android アプリ）

Gradle プロジェクトは **`androidapp/`** 配下。必ず cd してから wrapper を使う。

```sh
cd androidapp
./gradlew :app:assembleDebug        # APK ビルド → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # JVM ユニットテスト
```

テスト結果 XML: `androidapp/app/build/test-results/testDebugUnitTest/*.xml`。

## 検証の方針（重要）

- 変更後は **`:app:testDebugUnitTest`（JVM ユニットテスト）で検証する**。これが信頼できるシグナル。
- **`adb install` や端末起動で「動作確認」しない**（明示的に頼まれない限り）。端末インストールはノイズが多く、ユーザ自身が実機で確認する。
- 純粋ロジック（`domain/` の Planner / GapAnalyzer / LessonRules、`mock/` の Evaluator/Extractor/Progress）はテスト容易に保つ。ViewModel はプラットフォーム非依存（Android 型に依存しない）に保つとテストしやすい。

## 固定ツールチェイン（キャッシュヒット・互換性のため）

- AGP **8.9.1**（androidx の core 1.18 / activity 1.13 が要求するため 8.9.1 以上必須）
- Gradle **8.11.1**（wrapper）
- Kotlin **2.2.21**（Compose コンパイラプラグインも同梱版を使用）
- Compose BOM **2026.04.01**
- compileSdk / targetSdk **36**、minSdk **26**
- パッケージ **`ai.pianisticism`**

## オフラインで解決できる依存バージョン（ローカル Gradle キャッシュにある）

バージョンを上げると未キャッシュで解決失敗しうる。基本はこのまま使う:

- androidx.lifecycle **2.9.4**
- navigation-compose **2.8.5**
- kotlinx-coroutines **1.9.0**（`-test` も）
- material3 **1.4.0**（BOM 経由）
- core-ktx **1.18.0**、activity-compose **1.13.0**

⚠️ **`androidx.compose.material:material-icons-extended` はキャッシュに無い**。同梱の `Icons.Default.*`（core）か、テキスト/絵文字で代替する。

## 設計ドキュメント（Docusaurus）

```sh
cd docs && npm install && npm run build   # 必ず exit 0 を確認
cd docs && npm run start                   # ローカルプレビュー
```

- `onBrokenLinks: 'throw'`。**ページを増減/リネームしたら** `docs/sidebars.ts` と `docs/docusaurus.config.ts`（footer/navbar のリンク）も更新する。忘れるとビルドが落ちる。
- Mermaid 有効。ノードラベルに `（…）` など括弧を含めるときは `"..."` で囲む。
