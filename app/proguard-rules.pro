# ChargeClock — R8 / ProGuard rules
#
# リリースビルド（isMinifyEnabled = true）用。
# 署名は debug と同じ固定キー（リポジトリ外で管理し、環境変数か keystore.properties で渡す）を使うため、
# 既存の配布版 APK に上書きインストールできる。

# AndroidManifest から生成されるコンポーネントは名前を残す
# （フレームワークがクラス名でインスタンス化するため）
-keep class com.umeonigiri.chargescreensaver.MainActivity { *; }
-keep class com.umeonigiri.chargescreensaver.service.ChargeDreamService { *; }
-keep class com.umeonigiri.chargescreensaver.service.MediaNotificationListenerService { *; }
# v2.5.6: JobScheduler がクラス名でバインドする更新チェック用 JobService
-keep class com.umeonigiri.chargescreensaver.service.UpdateCheckJobService { *; }

# enum の name()/valueOf() は SharedPreferences に色モード名を保存するのに使う
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# デバッグ時のスタックトレースを読めるようにしておく
-keepattributes *Annotation*, InnerClasses, Signature, SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
