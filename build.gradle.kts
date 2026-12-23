plugins {
    id("com.android.application") version "9.1.1" apply false
    // AGP 9 は Kotlin を内蔵しているため org.jetbrains.kotlin.android は不要。
    // Compose コンパイラのプラグインだけを KGP と同じ 2.2.10 で適用する。
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
