# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile
# ---------------------------------------------------------------- GestBov
# Modelos lidos/gravados pelo Gson por reflexão (API e sessão salva): o R8 não
# pode renomear nem remover os campos, senão o JSON deixa de casar.
-keep class br.com.alura.gestbov.api.** { *; }
-keep class br.com.alura.gestbov.data.SessaoSalva { *; }

# Gson 2.10: genéricos (TypeToken<List<ItemSanitario>>) e anotações @SerializedName
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class * extends com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken

# Logs de depuração não vão para o app publicado (os de aviso/erro continuam)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
