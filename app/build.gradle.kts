import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 署名鍵とパスワードはリポジトリに置かない。
// 公開版（v1.0.0〜）は専用のリリース署名鍵で署名する（鍵は git 管理外・配布用）。
// 次の順で読む:
//   1. 環境変数 KEYSTORE_PATH / KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD
//   2. リポジトリ直下の keystore.properties（storeFile / storePassword / keyAlias / keyPassword）
// どちらも無い環境では debug はローカルのデバッグ鍵（あれば）、release は署名なしにして、
// 鍵を持たない人でも assembleDebug やテストが回るようにする。
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

fun signingSetting(envName: String, propertyName: String): String? =
    (System.getenv(envName) ?: keystoreProperties.getProperty(propertyName))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

// 歌詞提供元 lrc.red の利用条件（User-Agent に連絡先メールアドレス）に使う連絡先。
// v2.3.0: ユーザーが公開用と指定した連絡先を既定値にする（個人用メールは使わない）。
// ビルド時に環境変数 LYRICS_CONTACT_EMAIL または Gradle プロパティ lyricsContactEmail で
// 差し替え可能。明示的に空を渡した場合は空文字になり、lrc.red の利用条件は満たさない。
val defaultLyricsContactEmail = "umeonigiri334@gmail.com"
val lyricsContactEmail: String = (System.getenv("LYRICS_CONTACT_EMAIL")
    ?: project.findProperty("lyricsContactEmail") as String?
    ?: defaultLyricsContactEmail)
    .trim()

val fixedKeyPath = signingSetting("KEYSTORE_PATH", "storeFile")
val fixedKeyStorePassword = signingSetting("KEYSTORE_PASSWORD", "storePassword")
val fixedKeyAlias = signingSetting("KEY_ALIAS", "keyAlias")
val fixedKeyPassword = signingSetting("KEY_PASSWORD", "keyPassword") ?: fixedKeyStorePassword

// 相対パスはリポジトリ直下から（CI の KEYSTORE_PATH と同じ扱い）、無ければモジュール直下から。
val fixedKeyStoreFile: File? = fixedKeyPath
    ?.let { listOf(rootProject.file(it), project.file(it)).firstOrNull { candidate -> candidate.exists() } }
val hasFixedKey: Boolean =
    fixedKeyStoreFile != null && fixedKeyStorePassword != null && fixedKeyAlias != null && fixedKeyPassword != null

// v2.3.18: リリースビルドで署名鍵の欠落を見逃さないガード。
// 個人開発の debug ビルドやテストは鍵なしでも回せるよう、既定は従来どおり。
// 配布用のリリースビルドでは `-PrequireReleaseSigning=true` を渡し、鍵が無ければ明確に失敗させる。
val requireReleaseSigning: Boolean =
    (project.findProperty("requireReleaseSigning") as? String)?.toBoolean() ?: false

if (requireReleaseSigning && !hasFixedKey) {
    throw org.gradle.api.GradleException(
        "release ビルドには固定署名鍵が必要です（-PrequireReleaseSigning=true が指定されています）。" +
            "KEYSTORE_PATH / KEYSTORE_PASSWORD / KEY_ALIAS / KEY_PASSWORD の環境変数か、" +
            "リポジトリ直下の keystore.properties（storeFile / storePassword / keyAlias / keyPassword）を用意してください。"
    )
}

// 固定鍵が無いときの debug 用: 各自の環境の標準デバッグ鍵（パスワードは Android 共通の既定値）。
// user.home が使えない環境（この作業環境では "?" になる）でも壊れないよう存在確認してから使う。
val localDebugKeystore: File? = listOfNotNull(
    System.getenv("ANDROID_SDK_HOME")?.let { File(it, ".android/debug.keystore") },
    System.getProperty("user.home")?.let { File(it, ".android/debug.keystore") },
    rootProject.file(".android/debug.keystore"),
).firstOrNull { it.isFile }

logger.lifecycle(
    when {
        hasFixedKey -> "署名: 固定鍵 ${fixedKeyStoreFile?.name}（alias ${fixedKeyAlias}）で署名します。"
        localDebugKeystore != null -> "署名: 固定鍵なし。debug はローカルのデバッグ鍵、release は署名なしです。"
        else -> "署名: 固定鍵なし・デバッグ鍵なし（release は署名なしでビルドします）。"
    }
)

android {
    // namespace はソースのパッケージ名（変更しない）。
    namespace = "com.umeonigiri.chargescreensaver"
    // Compose 1.12 / material3 1.5.0 は compileSdk 37 が必須。
    compileSdk = 37

    defaultConfig {
        // 公開版 v1.0.0: 別アプリ（applicationId: com.umeonigiri.chargescreensaver）と共存できる専用のアプリ ID。
        applicationId = "com.umeonigiri.chargeclock"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"

        val escapedContact = lyricsContactEmail
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
        buildConfigField("String", "LYRICS_CONTACT_EMAIL", "\"$escapedContact\"")
    }

    signingConfigs {
        if (hasFixedKey) {
            create("releaseKey") {
                storeFile = fixedKeyStoreFile
                storePassword = fixedKeyStorePassword
                keyAlias = fixedKeyAlias
                keyPassword = fixedKeyPassword
            }
        } else if (localDebugKeystore != null) {
            create("localDebug") {
                storeFile = localDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        getByName("debug") {
            // 鍵が無い環境（鍵を持たない人のビルド）はローカルのデバッグ鍵で通す（無ければ署名なし）。
            signingConfig = when {
                hasFixedKey -> signingConfigs.getByName("releaseKey")
                else -> signingConfigs.findByName("localDebug")
            }
        }
        release {
            // 公開用のリリース署名鍵で署名する（公開後の更新も同じ鍵で上書きできるように固定）。
            // 鍵が無い環境では署名なし（app-release-unsigned.apk）にして、ビルド自体は止めない。
            if (hasFixedKey) {
                signingConfig = signingConfigs.getByName("releaseKey")
            } else if (requireReleaseSigning) {
                // 上の設定時チェックで既に失敗するが、念のためここでも止める。
                throw org.gradle.api.GradleException("release ビルドの署名鍵が見つかりません。")
            } else {
                logger.lifecycle(
                    "署名鍵が見つからないため release は署名なしでビルドします。" +
                        "KEYSTORE_* 環境変数か keystore.properties を用意してください。"
                )
            }
            // v1.0.10: R8 で縮小・最適化（未使用コード削除）
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // v1.6.10: 歌詞の中央寄せを実際のテキスト計測（Robolectric の本物の Android テキスト）で確かめる。
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // テスト用 JVM のヒープも控えめにする（Robolectric は既定だと大きめに取る）。
        unitTests.all {
            it.maxHeapSize = "1200m"
            // Robolectric は android-all の jar（約150MB）を一時ファイルに落とすため、
            // 一時領域の小さい環境では `-PccTestTmpDir=...` で広い場所を指せるようにする。
            val tmp = project.findProperty("ccTestTmpDir") as String?
                ?: System.getProperty("java.io.tmpdir")
            it.jvmArgs("-Djava.io.tmpdir=$tmp")
        }
    }

    buildFeatures {
        compose = true
        // v1.6.0: 歌詞の User-Agent に版を入れるため、BuildConfig.VERSION_NAME を使う。
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    // v2.5.6: バックグラウンド更新チェックは Android 標準の JobScheduler を使う。
    //   v2.5.5 で足した androidx.work:work-runtime-ktx:2.10.5 は、リリースビルドの R8 が
    //   Room 生成クラス（androidx.work.impl.WorkDatabase_Impl）のコンストラクタを消してしまい、
    //   起動時に WorkManager の初期化が失敗してアプリが起動直後にクラッシュしたため外した。

    // Compose BOM 2026.11.01 は Compose UI 1.13.0 を指し、compileSdk 37.1 が必要になる。
    // AGP 9.1 は API 37.0 までのため、material3 1.5.0 が要求する Compose 1.12 系を直接指定する。
    implementation("androidx.compose.ui:ui:1.12.1")
    implementation("androidx.compose.ui:ui-graphics:1.12.1")
    implementation("androidx.compose.material3:material3:1.5.0")
    // material-icons-extended（全アイコン）は APK の大部分を占めるため使わない。
    // 必要なアイコンだけを ui/AppIcons.kt に ImageVector で持つ。
    implementation("androidx.compose.material:material-icons-core:1.7.8")

    testImplementation("junit:junit:4.13.2")
    // ユニットテストでも本物の org.json を使う（Android の実装は JVM テストでは動かない）
    testImplementation("org.json:json:20240303")
    // v1.6.10: Compose の TextMeasurer を JVM で動かして、中央揃えの行位置を検証する。
    testImplementation("org.robolectric:robolectric:4.18.1")
    // v1.6.11: 実際に描いた画素で「左右が切れない」「歌った所が白い」を確かめる。
    testImplementation("androidx.compose.ui:ui-test-junit4:1.12.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.12.1")
}
