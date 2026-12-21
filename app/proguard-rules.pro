# R8 code shrinking and obfuscation are enabled for release builds to comply
# with Google Play Console optimization requirements (>= 25% obfuscation)
# and optimize DEX size and runtime performance.
-repackageclasses ''
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,Exceptions,*Annotation*
-renamesourcefileattribute SourceFile

# ---- Enums: Preserve values and valueOf for preferences and serialization ----
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    **[] $VALUES;
    public *;
}

# ---- Logging ------------------------------------------------------------------
# A release build writes nothing to logcat. Every call is removed, ours and every
# library's that goes through android.util.Log — Media3's included — and with it
# the string each one built, on threads like playback's and the analyzer's that
# log several times a second. Nobody reads logcat on a user's phone: what a bug
# report needs is Copy Log in the player, which reads TrackLog's own buffer and
# never touched logcat to begin with (see TrackLog's class doc).
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int wtf(...);
    public static int println(...);
}

# ---- Script engines and extractors ------------------------------------------
# NewPipe runs Rhino strictly in interpreted mode (Context.setInterpretedMode(true))
# and invokes its Java/YouTube/nanojson/jsoup code directly without Class.forName;
# InnerTubeX relies on QuickJS (rules in quickjs-release/proguard.txt) and
# kotlinx.serialization (rules in kotlinx-serialization-common.pro).
-dontwarn org.mozilla.classfile.**
-dontwarn org.mozilla.javascript.optimizer.**
-dontwarn org.mozilla.javascript.tools.**
-keep class org.mozilla.javascript.ContextFactory { *; }
-keep interface org.mozilla.javascript.Evaluator { *; }
-keep class org.mozilla.javascript.Interpreter { *; }
-keep interface org.mozilla.javascript.RegExpProxy { *; }
-keep class org.mozilla.javascript.regexp.RegExpImpl { *; }
-keep class org.mozilla.javascript.regexp.NativeRegExp { *; }
-keep class org.mozilla.javascript.NativeContinuation { *; }
-keep class org.mozilla.javascript.typedarrays.** { *; }
-keep class org.mozilla.javascript.LazilyLoadedCtor { *; }
-keepclassmembers class org.mozilla.javascript.TopLevel { *; }

# ---- Native, SMBJ, and crypto -----------------------------------------------
# QuickJS JNI hooks come from quickjs-release/proguard.txt; keep only SMBJ's
# direct BC provider, reflective authenticators, and mbassy @Handler dispatch
# so R8 can strip unused BouncyCastle packages (PQC, EC, ASN1, JCE).
-keep class com.hierynomus.security.bc.BCSecurityProvider { <init>(); }
-keep class com.hierynomus.smbj.auth.NtlmAuthenticator$Factory { <init>(); }
-keep class com.hierynomus.smbj.auth.SpnegoAuthenticator$Factory { <init>(); }
-keepclassmembers class com.hierynomus.** {
    @net.engio.mbassy.listener.Handler <methods>;
}
-keep class net.engio.mbassy.listener.Handler { *; }
-keep class net.engio.mbassy.dispatch.ReflectiveHandlerInvocation { *; }
-keepclassmembers class * implements net.engio.mbassy.dispatch.IHandlerInvocation {
    public <init>(net.engio.mbassy.subscription.SubscriptionContext);
    <methods>;
}
-keep class * implements net.engio.mbassy.listener.IMessageFilter { *; }
-dontwarn org.bouncycastle.jce.**
-dontwarn org.bouncycastle.pqc.**
-dontwarn org.bouncycastle.jsse.**
-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }
# The vendored FFmpeg extension's JNI calls back into this by name to grow
# its output buffer (native/ffmpeg/ffmpeg_jni.cc, JNI_OnLoad).
-keep,includedescriptorclasses class androidx.media3.decoder.ffmpeg.FfmpegAudioDecoder {
    private java.nio.ByteBuffer growOutputBuffer(androidx.media3.decoder.SimpleDecoderOutputBuffer, int);
}

# ---- Serialization --------------------------------------------------------------
# protobuf-lite reads its generated messages' fields reflectively.
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
# Ktor's own bundled META-INF/proguard/ktor.pro covers HttpClientEngineContainer
# and volatile fields; keep only serializable fields on reachable library models
# while kotlinx-serialization-common.pro covers generated Companion/serializers.
-keepclassmembers class com.metrolist.** {
    @kotlinx.serialization.SerialName <fields>;
    @kotlinx.serialization.Serializable <fields>;
}
# Our own @Serializable models, whole: kotlinx.serialization's bundled rules
# cover the generated serializers, and keeping the classes too costs little.
-keep @kotlinx.serialization.Serializable class com.cosbeats.music.** { *; }
-keepclassmembers class com.cosbeats.music.** {
    @kotlinx.serialization.SerialName <fields>;
    @kotlinx.serialization.Serializable <fields>;
}
-keep class * implements kotlinx.serialization.KSerializer {
    public static ** INSTANCE;
    public *;
}
-keepclassmembers class com.cosbeats.music.** {
    public static *** Companion;
    public static *** serializer(...);
}

# ---- Room Database --------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# ---- WebView bridges ------------------------------------------------------------
# PoToken minting and the Spotify token page call back into these from JavaScript.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ---- JVM-only APIs ------------------------------------------------------------
# Referenced by desktop-only paths in Rhino (JSR-223, java.beans, dynalink),
# mbassy's EL filters, SMBJ's Kerberos and Ktor's IntelliJ debugger probe. None
# of them exist on Android and none of those paths run here — the debug build,
# which R8 never touches, has always lived without them.
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn javax.el.**
-dontwarn javax.script.**
-dontwarn jdk.dynalink.**
-dontwarn org.ietf.jgss.**

# ---- "CosBeats for Wear OS": the ADB client that installs the watch app ----
-dontwarn io.github.muntashirakon.adb.**
