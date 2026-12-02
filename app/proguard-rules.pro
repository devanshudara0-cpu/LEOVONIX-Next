-dontwarn org.conscrypt.**
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }

# Coil 3 Image Loading
-keep class coil3.** { *; }
-dontwarn coil3.**
-keep interface coil3.** { *; }

# OkHttp
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-keep class okio.** { *; }
-dontwarn okio.**

# Kotlin Coroutines
-keep class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# JSON
-keep class org.json.** { *; }

# Our data classes - keep for serialization/navigation
-keep class com.leovonix.app.data.Media { *; }
-keep class com.leovonix.app.data.Season { *; }
-keep class com.leovonix.app.data.Episode { *; }
-keep class com.leovonix.app.data.ExtensionInfo { *; }
-keep class com.leovonix.app.data.ExtensionKind { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginApi { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginManifest { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginCatalog { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginMeta { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginCatalogResult { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginSearchResult { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginStreamsResult { *; }
-keep class com.leovonix.app.data.PluginLoader$PluginStream { *; }
-keep class com.leovonix.app.data.DownloadedItem { *; }
-keep class com.leovonix.app.data.ActiveDownload { *; }
-keep class com.leovonix.app.data.AppPreferences { *; }
-keep class com.leovonix.app.data.ExtensionStore { *; }
-keep class com.leovonix.app.data.CatalogRepository { *; }
-keep class com.leovonix.app.data.MediaRegistry { *; }
-keep class com.leovonix.app.data.Network { *; }
-keep class com.leovonix.app.data.StremioProvider$StremioManifest { *; }
-keep class com.leovonix.app.data.StremioProvider$StremioCatalog { *; }
-keep class com.leovonix.app.data.InternetArchiveProvider { *; }
-keep class com.leovonix.app.data.M3uProvider { *; }

# Plugin classes loaded via DexClassLoader
-keep class com.hindmoviez.** { *; }
-keep class com.hdhub4u.** { *; }
-keep class com.vegamovies.** { *; }
-keep class com.moviesdrive.** { *; }
-keep class com.moviesmod.** { *; }
-keep class com.movies4u.** { *; }
-keep class com.multimoviesprovider.** { *; }
-keep class com.uhdmoviesprovider.** { *; }
-keep class com.zinkmovies.** { *; }
-keep class com.fourkhdhub.** { *; }
-keep class com.hdmovie2.** { *; }
-keep class com.desicinemas.** { *; }
-keep class com.dudefilms.** { *; }
-keep class com.allmovielandprovider.** { *; }
-keep class com.movieboxprovider.** { *; }
-keep class com.tamilblasters.** { *; }
-keep class com.fivemovierulz.** { *; }
-keep class com.masstamilanprovider.** { *; }
-keep class com.zdkserials.** { *; }
-keep class com.xonprovider.** { *; }
-keep class com.banglaplex.** { *; }
-keep class com.cinefreak.** { *; }
-keep class com.superstream.** { *; }
-keep class com.sorastream.** { *; }
-keep class com.stremiox.** { *; }
-keep class com.stremioaddon.** { *; }
-keep class com.showbox.** { *; }
-keep class com.streamplay.** { *; }
-keep class com.goojara.** { *; }
-keep class com.cinemacity.** { *; }
-keep class com.torrastream.** { *; }
-keep class com.yts.** { *; }
-keep class com.xdmovies.** { *; }
-keep class com.yomoviesprovider.** { *; }
-keep class com.movierulzhd.** { *; }
-keep class com.filmpalast.** { *; }
-keep class com.kinoger.** { *; }
-keep class com.loklok.** { *; }
-keep class com.moflix.** { *; }
-keep class com.moviehab.** { *; }
-keep class com.idlixprovider.** { *; }
-keep class com.layarkacaprovider.** { *; }
-keep class com.cinemathek.** { *; }
-keep class com.hianime.** { *; }
-keep class com.animedekhoprovider.** { *; }
-keep class com.animedubhindi.** { *; }
-keep class com.animepahe.** { *; }
-keep class com.anivortex.** { *; }
-keep class com.anichi.** { *; }
-keep class com.anikage.** { *; }
-keep class com.anikoto.** { *; }
-keep class com.anilight.** { *; }
-keep class com.dorabash.** { *; }
-keep class com.kartoons.** { *; }
-keep class com.toonhub.** { *; }
-keep class com.toonstream.** { *; }
-keep class com.toontales.** { *; }
-keep class com.topcartoons.** { *; }
-keep class com.piratexplay.** { *; }
-keep class com.ringz.** { *; }
-keep class com.yugenanime.** { *; }
-keep class com.kickassanime.** { *; }
-keep class com.kisskhprovider.** { *; }
-keep class com.kissasian.** { *; }
-keep class com.iptvplayer.** { *; }
-keep class com.publicsportsiptv.** { *; }
-keep class com.quickiptv.** { *; }
-keep class com.topdocumentaryfilms.** { *; }
-keep class com.timefourtv.** { *; }
-keep class com.tvtwofourseven.** { *; }

# Keep plugin entry point classes & CloudStream 3 SDK ABI for dynamic PathClassLoader plugins
-keep class com.lagradost.** { *; }
-keep interface com.lagradost.** { *; }
-keep enum com.lagradost.** { *; }
-dontwarn com.lagradost.**

-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-keep class com.fleeksoft.ksoup.** { *; }
-dontwarn com.fleeksoft.ksoup.**
-keep class org.mozilla.** { *; }
-dontwarn org.mozilla.**
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**
-keep class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**
-keep class kotlinx.datetime.** { *; }
-dontwarn kotlinx.datetime.**
-keep class kotlinx.io.** { *; }
-dontwarn kotlinx.io.**
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-keep class org.schabi.newpipe.** { *; }
-dontwarn org.schabi.newpipe.**
-keep class dev.whyoleg.cryptography.** { *; }
-dontwarn dev.whyoleg.cryptography.**
-keep class io.github.anilbeesetti.** { *; }
-dontwarn io.github.anilbeesetti.**
-keep class kotlin.reflect.** { *; }
-keep class * extends com.lagradost.cloudstream3.plugins.BasePlugin { *; }
-keep class * extends com.lagradost.cloudstream3.MainAPI { *; }
-keep class * extends com.lagradost.cloudstream3.utils.ExtractorApi { *; }

-keep class * implements com.leovonix.app.data.PluginLoader$PluginApi { *; }
-keepclassmembers class * implements com.leovonix.app.data.PluginLoader$PluginApi {
    public <methods>;
    public <fields>;
}

# Keep names for reflection
-keepnames class * { *; }

# JSON / Kotlin serialization
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# UI & AndroidX runtime classes referenced inside .cs3 plugins
-keep class androidx.appcompat.** { *; }
-dontwarn androidx.appcompat.**
-keep class androidx.fragment.** { *; }
-dontwarn androidx.fragment.**
-keep class com.google.android.material.** { *; }
-dontwarn com.google.android.material.**
-keep class androidx.core.view.** { *; }
-keep class androidx.core.graphics.** { *; }
# Kotlin stdlib ABI for dynamically loaded .cs3 plugins.
# Without these, R8 strips Intrinsics.checkNotNullParameter() & co. because the host never calls them.
-keep class kotlin.jvm.internal.** { *; }
-keep class kotlin.Metadata { *; }
-keep class kotlin.coroutines.** { *; }
-keep class kotlin.** { *; }
-dontwarn kotlin.**
