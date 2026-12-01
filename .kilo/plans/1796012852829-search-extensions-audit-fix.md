# LEOVONIX-Next — End-to-End Search / Extensions Audit & Fix Plan

Scope: Android app `/root/LEOVONIX-Next` + scraper repos `/root/leovonix-extensions` and `/root/CSX`.
Goal: fix Bug A (40–50s hang → "No results"), Bug B (extensions auto-ON / can't toggle OFF), Bug C (crashes). No UI screens deleted.

---

## 1. Root-Cause Audit (evidence)

### Bug A — Search hangs 40–50s then "No results found"
| # | Location | Problem |
|---|---|---|
| A1 | `CatalogRepository.kt:236` `val channel = Channel<Media>()` + `:258` `for (result in channel)` | Channel is **never closed** → the receive loop blocks forever; `doSearch` only ends via the outer 5s timeout, then the fallback runs (adds ~4s+). |
| A2 | `Network.kt:57` and `:93` `Thread.sleep(delay)` with `MAX_RETRIES=2` (`:17`) | Non-cancellable blocking sleep + 3 attempts × (4s connect + 4s read) ≈ **27–31s per dead URL**. `withTimeoutOrNull` cannot interrupt `Thread.sleep`, so threads leak and the IO pool saturates. |
| A3 | `PluginLoader.kt:140-146` client `connectTimeout(15) readTimeout(30) writeTimeout(30)` | Downloading a `.cs3` from a dead/blocked GitHub raw URL blocks up to ~45s per extension. |
| A4 | `LeoVonixPluginBridge.kt:273-278` new client `15s/30s` per `downloadPlugin` call | Same 45s stall, duplicated per plugin. |
| A5 | `PluginLoader.kt:359,367` `runBlocking { mainAPI.search(...) }` | `runBlocking` is non-cancellable; blocks the IO thread even after `withTimeoutOrNull` fires. |
| A6 | `CatalogRepository.kt:160` `runBuiltInScrapers` uses `coroutineScope` (not `supervisorScope`) + `awaitAll` | One scraper throwing cancels all siblings; no per-source status logging. |
| A7 | `CatalogRepository.kt:356-366` `searchStream` primary loop is **sequential** `for` with `withTimeoutOrNull(3500)` each | 10 providers × 3.5s = up to 35s serial. |
| A8 | `ExtensionStore.kt:218-228` `fetchRemoteExtensions()` launches a **new coroutine on every `extensions` read** | Constant background `refreshRemoteExtensions` network storm competes for threads/bandwidth during search. |
| A9 | `LeoScrapers.kt` all scrapers call `Network.getText` (shared 4s client + retries) | 15 scrapers in parallel each doing up to 3×8s blocking → pool starvation. |

Net effect: `search()` = 5s (doSearch channel hang) + ~4s (built-in fallback) + thread-pool starvation from leaked `Thread.sleep`/`runBlocking` threads → 40–50s observed.

### Bug B — Extensions auto-ON & cannot be toggled OFF
| # | Location | Problem |
|---|---|---|
| B1 | `ExtensionStore.kt:36-37` `builtInDefault = builtInExtensions.firstOrNull{...}?.enabled ?: true` then `shouldEnable = !userDisabled && (ext.enabled \|\| builtInDefault)` | For **any non-built-in** extension `builtInDefault` defaults to `true`, so `shouldEnable = !userDisabled` → **always ON** regardless of stored `enabled=false`. User toggle to OFF is ignored. |
| B2 | `ExtensionStore.kt:154-203` `refreshRemoteExtensions` re-adds every remote ext with `enabled = true` + `saveCustom(...)` on each sync | Re-enables on every sync; overwrites user state. |
| B3 | `ExtensionStore.kt:218-228` `fetchRemoteExtensions` side-effect on every `extensions` getter read | Endless re-sync; `extensions` getter is impure. |
| B4 | `Extensions.kt:32-43` `defaultEnabledIds` (10) + `builtInExtensions` all `enabled=true` for first 10 | 40+ remote + 10 built-in auto-enable on first launch. |
| B5 | `Screens.kt:1472` `onToggle = { store.toggle(extension.id) }` + `ExtensionStore.toggle` (`:104-116`) only writes `disabledIds` for non-custom | Custom/remote path toggles `enabled` in custom list, but B1's `|| builtInDefault` overrides it back ON. |

### Bug C — Crash surface
| # | Location | Problem |
|---|---|---|
| C1 | whole app | **No `CoroutineExceptionHandler`** anywhere; an uncaught exception in any `launch`/`async` crashes the process. |
| C2 | `PluginLoader.kt:23-136` `parsePluginManifest/…/extractPluginManifest` | `JSONObject(json)` / `JarFile` throw on malformed/empty input; not wrapped. |
| C3 | `PluginLoader.kt:279-330`, `LeoVonixPluginBridge.kt:302-504` reflection `invoke`/`getField` | `InvocationTargetException`/`NoSuchFieldException`/`NPE` not fully guarded. |
| C4 | `LeoVonixPluginBridge.kt:359,367` `runBlocking` | Rethrows uncaught exceptions to caller. |
| C5 | `ExtensionStore.saveCustom` (`:242-262`) mutates `mutableStateOf` from IO coroutines | Compose snapshot mutation off-main can crash. |
| C6 | `CatalogRepository.doSearch` `channel` + `coroutineScope` | A failing child cancels the whole scope and rethrows. |

---

## 2. Required Fixes (implementation-ready)

### Fix 1 — Strict per-scraper isolation + fast timeout (Bug A)
**`Network.kt`**
- Client: `connectTimeout(5, SECONDS)`, `readTimeout(6, SECONDS)`, `writeTimeout(6, SECONDS)`, `callTimeout(8, SECONDS)`.
- Replace `Thread.sleep(delay)` (lines 57, 93) with `kotlinx.coroutines.delay(delay)` (suspending, cancellable) — make `getTextWithRetry`/`postJsonWithRetry` `suspend`.
- `MAX_RETRIES = 1` (was 2).

**`PluginLoader.kt`**
- Client (lines 140-146): `connectTimeout(5)`, `readTimeout(6)`, `writeTimeout(6)`, `callTimeout(8)`.
- `LeoVonixPluginAdapter` (lines 332-379): make `getCatalog`/`search` `suspend` and call `mainAPI.getMainPage(...)`/`mainAPI.search(...)` **directly** (they are already `suspend`) — remove `runBlocking`. Keep `getStreams` returning empty.

**`LeoVonixPluginBridge.kt`**
- `downloadPlugin` (lines 273-278): delete the per-call client; reuse `Network.client` (now 5s/6s/8s).

**`CatalogRepository.kt`**
- `runScraperSafe` (lines 181-192): timeout `4000` → `6000`; wrap body in `runCatching`; log `"$name -> ${results.size} results"` or `"$name failed/timeout"`.
- `runBuiltInScrapers` (lines 160-179): `coroutineScope` → `supervisorScope`; keep `async` + `awaitAll`; each `runScraperSafe` isolated.
- `doSearch` (lines 207-319): **remove the `Channel`** (lines 236-260). Replace primary-extension fan-out with:
  ```kotlin
  val primaryResults = supervisorScope {
      primaryExtensions.map { ext -> async {
          runCatching {
              withTimeoutOrNull(6000) { searchExtension(ext, normalizedQuery) }
                  ?: fallbackScraperSearch(ext.id, normalizedQuery)
          }.getOrDefault(emptyList())
      } }.awaitAll().flatten()
  }
  ```
- `search()` (lines 195-205): keep outer `withTimeoutOrNull(5000)` but it now returns fast because `doSearch` no longer hangs; fallback `runBuiltInScrapers` bounded to ~6s.
- `searchStream` (lines 322-388): convert the sequential primary `for` loop (lines 356-366) and remaining loop (lines 370-380) to `supervisorScope` + `async` + `withTimeoutOrNull(6000)` + `awaitAll`, then `send` results.

### Fix 2 — Verify & fix live working scrapers + per-source logging (Bug A)
- Built-in scrapers in `LeoScrapers.kt` already use `Network.getText`; after Fix 1 they inherit 5s/6s/8s + single retry. No selector rewrite required to compile, but add per-source result logging (done in `runScraperSafe`).
- Extensions repo (`/root/leovonix-extensions` + `/root/CSX`): in the 5 source providers (`BollyflixProvider`, `MoviesDriveProvider`, `MoviesmodProvider`, `VegaMoviesProvider`, `CineStreamProvider`) add a shared `OkHttpClient` with `connectTimeout(5)/readTimeout(6)/callTimeout(8)` and wrap each `app.get(...)` in `runCatching`. Fix `TopMoviesProvider` empty base URL (add `topmovies` key to `domains.json` or hardcoded fallback `https://topmovies.pet`). **Note:** these `.cs3` are prebuilt; app-side `withTimeoutOrNull(6000)` (Fix 1) is the immediate guard. Rebuild+republish is required for the repo change to reach the app — mark as secondary.
- Verification queries: `"Game of Thrones"`, `"Pushpa 2"` must return >0 results from at least one of: Cinemeta (public API `v3-cinemeta.strem.io`), YouTube, YTS (`yts.mx/api/v2`), HiAnime.

### Fix 3 — Extension toggle persistence (Bug B)
**`ExtensionStore.kt`**
- Replace getter logic (lines 33-39) with explicit-preference model:
  ```kotlin
  private val enabledOverrides = loadEnabled()   // NEW key KEY_ENABLED
  val extensions: List<ExtensionInfo>
      get() = (builtInExtensions + remotePluginsCache.orEmpty() + customExtensions).map { ext ->
          val enabled = when {
              ext.id in disabledIds -> false
              ext.id in enabledOverrides -> true
              builtInExtensions.any { it.id == ext.id } -> builtInExtensions.first { it.id == ext.id }.enabled
              else -> ext.enabled            // respect stored custom state; default OFF for unknown
          }
          ext.copy(enabled = enabled)
      }
  ```
  Remove the `|| builtInDefault` forcing and the `?: true` default.
- `toggle(id)` (lines 104-116): update both `disabledIds` and `enabledOverrides` symmetrically; persist both.
- `refreshRemoteExtensions` (lines 119-216): **do not force `enabled=true`**; preserve existing `enabled` from `customExtensions`/`builtInExtensions`; only set default for brand-new IDs (default OFF unless in a verified-working set). Remove the unconditional `add(ExtensionInfo(... enabled=true ...))` at lines 189-203 (it duplicates the custom add).
- `fetchRemoteExtensions` (lines 218-228): make `extensions` getter **pure** — no coroutine launch. Trigger `refreshRemoteExtensions` once from `MainActivity`/`LeoVoniXApp` init (or lazily with a `@Volatile` guard + TTL), not on every read.
- Add `loadEnabled()/saveEnabled()` with `KEY_ENABLED = "enabled_servers"`.

**`Extensions.kt`**
- Trim `defaultEnabledIds` to verified-working set only (e.g. `cinemeta` is not an ExtensionInfo; keep `youtube`, `yts`, `hianime`, `cinemacity`, `hindmoviez`) OR set all `builtInExtensions.enabled=false` and rely on `enabledOverrides`. Respect saved state 100%.

### Fix 4 — Crash-proofing (Bug C)
- Add a shared scope with handler (new top-level in `data`, e.g. `AppScope.kt`):
  ```kotlin
  val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO +
      CoroutineExceptionHandler { _, e -> Log.e("LEOVONIX", "uncaught", e) })
  ```
  Use it for all fire-and-forget work (replace `CoroutineScope(Dispatchers.IO).launch` in `ExtensionStore.fetchRemoteExtensions`).
- Wrap `PluginLoader` top-level parse fns (`parsePluginManifest`, `parsePluginCatalogResult`, `parsePluginSearchResult`, `parsePluginStreamsResult`, `extractPluginManifest`) bodies in `runCatching(...).getOrDefault(...)`.
- Wrap every reflection `invoke` in `LeoVonixPluginAdapter`/`LegacyPluginAdapter`/`createMainAPIWrapper` suspend methods in `runCatching`.
- Ensure `saveCustom`/`saveDisabled`/`saveEnabled` state mutations post to main via `withContext(Dispatchers.Main)` when called from IO (or use `runCatching` + main-thread `mutableStateOf` set).
- `doSearch` already uses `supervisorScope` after Fix 1 so a child failure won't cancel siblings.

---

## 3. Files to modify
App:
- `app/src/main/java/com/leovonix/app/data/Network.kt`
- `app/src/main/java/com/leovonix/app/data/PluginLoader.kt`
- `app/src/main/java/com/leovonix/app/data/LeoVonixPluginBridge.kt`
- `app/src/main/java/com/leovonix/app/data/CatalogRepository.kt`
- `app/src/main/java/com/leovonix/app/data/ExtensionStore.kt`
- `app/src/main/java/com/leovonix/app/data/Extensions.kt`
- NEW `app/src/main/java/com/leovonix/app/data/AppScope.kt`
- `app/src/main/java/com/leovonix/app/MainActivity.kt` (trigger one-time remote refresh)

Extensions (secondary, needs rebuild):
- `/root/leovonix-extensions/{Bollyflix,MoviesDrive,Moviesmod,VegaMovies,CineStream}/.../*Provider.kt`, `domains.json`
- `/root/CSX/...` mirror (only `package` + domains URL differ)

---

## 4. Verification
1. `./gradlew :app:compileDebugKotlin --no-daemon` → **0 errors** (only deprecation warnings acceptable).
2. Confirm no UI screens removed: `LibraryScreen, SettingsIcon, ExtensionCard, AddExtensionDialog, extensionIcon, InfoStat, EpisodeItemCard, DownloadQualityDialog` still present in `Screens.kt`.
3. Print audit table (implementer fills real values):
   - Files fixed | Scraper | Base domain | Search path | HTTP timeouts | Active & returning results for "Game of Thrones"/"Pushpa 2" (Y/N + count) | Toggle persistence verified (OFF stays OFF after restart / sync).
4. Commit + push to `origin main` (triggers GitHub Actions APK build).

## 5. Risks / open questions
- Extensions-repo `.cs3` changes require rebuild + republish to `builds/` to affect the app; app-side `withTimeoutOrNull(6000)` is the immediate mitigation.
- `ExtensionStore.kt:171,189` call `add(...)` with no visible `fun add` — confirm it resolves (current build passes); if it is a latent no-op, fold remote-add into `saveCustom` only.
- Some piracy TLDs are ISP-blocked in India; per-source logging will reveal which to disable by default.