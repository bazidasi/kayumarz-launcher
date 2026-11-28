# Kayumars Launcher — Project Info & Status (for agents)

> Snapshot date: **2026-11-24**. Point-in-time facts below must be re-verified against the working tree before acting (memories/notes age). Last commit: `80b2f03` (2026-11-20), tree clean.

## 1. What this repo is

Two projects share the repo root:

1. **`kayumars/`** — the main project: an Android home-screen launcher.
   - **UI:** Kotlin, View/XML stack (AppCompat + ViewBinding) — **NOT Compose**. iOS-style design, Persian/RTL first-class.
   - **Core:** Rust (`kayumars/core`) compiled to `libkayumars_core.so` via JNI (app classify, search, gesture engine). Loaded through `app/src/main/java/com/kayumars/launcher/bridge/Core.kt`; `Core.init` catches `UnsatisfiedLinkError` and degrades to a Kotlin fallback classifier (`pkg/AppClassifier.kt`).
   - Package: `com.kayumars.launcher`. Also contains `benchmark/` (Android microbenchmarks) and Rust benches (`core/benches`).
   - Maintenance risk: Kotlin fallback keyword table in `AppClassifier.kt` must stay in sync with `kayumars/core/src/classify.rs`.
2. **Unrelated Vite/TS web project** at root (`index.html`, `src/`, `package.json`, `bun.lock`). Don't confuse it with the launcher.
3. `kayumars-download/` — static Persian RTL download page for the APK (dist/ holds index.html + styles.css + APK), published to Qoder Sites (see §5).

## 2. Build environment (Windows, no Android Studio / no MSVC)

Full recipe lives in project memory; key facts (verify dirs exist before use):

- Toolchain root: `C:\Android\` — `jdk-17` (Corretto, set `JAVA_HOME`), `Sdk` (platforms/android-35, build-tools/35.0.0, ndk/27.0.12077973), `mingw64\bin` (dlltool), `pyshim` (Python 3.14 `pipes` shim).
- **Required env for Gradle builds:** `JAVA_HOME=C:\Android\jdk-17`, `RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-gnu` (no MSVC on machine; also skips rust-toolchain.toml auto-install — all 4 Android std targets are already installed on the gnu toolchain), `PYTHONPATH=C:\Android\pyshim`, PATH += `jdk-17\bin`, NDK llvm bin (`C:\Android\Sdk\ndk\27.0.12077973\toolchains\llvm\prebuilt\windows-x86_64\bin`), `C:\Android\mingw64\bin`, `~/.cargo/bin`.
- Gradle wrapper distributionUrl points at a **Tencent mirror** (gradle.org SSL-blocked). **Maven Central is SSL-blocked** → Aliyun mirrors in `kayumars/settings.gradle.kts`. Network is flaky; expect SSL/mirror issues.
- build-tools 35: `d8`/`apksigner` are `.bat` only (need JDK on PATH); `d8 --output` needs a pre-existing dir.
- Build helper: `compile_apk.py` (delegates to Gradle, refuses APKs missing dex/arsc/libs).
- **jniLibs packaging trap:** rust-android-gradle's `build/rustJniLibs` dirs stay empty; `app/build.gradle.kts` wires a lazy `cargoBuild` doLast copy per ABI. `tasks.named("cargoBuild")` fails at config time (plugin creates it in afterEvaluate) — use `tasks.matching { it.name == "cargoBuild" }.configureEach`. After any Rust change, verify the APK **sha256 actually changed** and `llvm-readelf` shows LOAD alignment 0x4000 (16KB pages, `-z,max-page-size=16384` set on all 4 android targets in `kayumars/.cargo/config.toml`).
- Rust host builds/tests: `RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-gnu cargo test` (from `kayumars/`).

## 3. Test device

- Only device: **BlueStacks X, instance Pie64** — Android 9 / **API 28**, x86_64 + arm translation, adb port 5555 (device name `emulator-5554`).
- adb "error: closed" = `bst.enable_adb_access="0"` in `C:\ProgramData\BlueStacks_nxt\bluestacks.conf`; requires instance restart while HD-Player is stopped. **Never `adb disconnect`** on it (wedges adbd until restart).
- Install APKs via HD-Adb (`C:\Program Files\BlueStacks_nxt\HD-Adb.exe`) or platform-tools.
- 200 dummy apps installed (`C:\Android\dummyapps\build.sh`) → ~228-230 launchables. Many-apps crash (JNI local-ref overflow) is NOT reproducible here.
- **API 28 cannot verify API 31+/33+ effects** (RenderEffect/AGSL paths) — flag this honestly; a real arm64 phone (SM-A546E, API 37?) was attached but user directed testing on BlueStacks only.
- Crash capture: `adb logcat -c` → `am start -n com.kayumars.launcher/.MainActivity` → `adb logcat -d -b crash`.

## 4. Current status (as of 2026-11-20, verify in git/tasks)

- **Crash #1 (JNI contract mismatch, Gradle-only builds) — FIXED.**
- **Crash #2 (real phone) — CLOSED** (disappeared on new phone; no root cause found).
- **Wave 1 bugfixes — DONE** (commits `0260301`→`80b2f03`): B1 Kotlin classifier fallback, B2 package-event coalescing (600ms), B3 badge counting (`Notification.number`, skip group summaries), B4/B5 IconCache single-flight + 8MB byte budget, B6 index de-dup, B8 dock overflow eviction, B12 BlurGate + settings toggle.
- **Rework — DONE:** `bfe2de3` drag-to-dock crash fix (ACTION_CANCEL treated as drop → NPE in FrameLayout.onMeasure; cancel now aborts the drag — intentional semantic change), `43ccd3b` icon masking via bitmap silhouette composite (drawPath+DST_IN was a no-op on API 28; Squircle path itself was correct), `80b2f03` scan/coalescer logging.
- **Tests:** 24/24 JVM unit tests green; Rust tests green. APK sha256 `98bcb2a0…f10a28b` (2026-11-20 16:18).
- **Wave 2 bugfixes — DONE (2026-11-24)** commits `0d4ec8a`→`e2b64b5`: B7 known-set persisted in prefs + scan-on-cold-start diff, B9 empty-home reseed (guarded against empty scans), B10 trailing debounced save in Rust `ffi.rs`, B11 work-profile indexing via `LauncherApps` (+ launch via `startMainActivity`, icons from `LauncherActivityInfo`, memory-only cache). Dead code: `GestureEngineBridge.kt` was already deleted in `d1899f8` — nothing left to remove. `PackageChangeReceiver` double-registration stays refuted/unmodified.
- **Perf (partial) — DONE** `a41733b`: P1 (no pager rebuild on resume; `LauncherApps.Callback` pushes profile changes), P2 spotlight debounce 90 ms with IME-Go flush, P3 `saveNow` off main at pause, P4 wallpaper-offset quantization, P7 single-flight scan (cold start now logs ONE scan, was two), P9 classification map built off-main per scan. **P5/P6/P8 deliberately not done.** Cold start on BlueStacks 3.0–4.6 s before and after (within noise) — only the scan-count/rebuild wins are measurable there.
- **Verification (2026-11-24):** JVM 29/29 green (added `IosLayoutStateReseedTest`, `AppIndexerDedupeTest`), Rust 20 tests green, `assembleDebug` green. APK sha256 `e7c5ec2b...3ad1`, LOAD align 0x4000. BlueStacks smoke: cold start, install-while-dead → new dot + home placement, paging, Library, debounced spotlight, launch from dock, resume, restart — zero launcher crashes (crash buffer contains only `com.dummy10`, a pre-existing broken dummy APK). Evidence: `C:\Android\acceptance-wave2\`. **Not tested:** work-profile path (no fixture on API 28), P5/P6/P8.
- **Release build (2026-11-26)** via `scripts/compile_apk.py`: `release/kayumars-release.apk` (3.49 MB, sha256 `97bc60f58cbd50c3fd822e09e6942caa747894fa4166cb2aeb2ec1fc2e6e3641`), LOAD align 0x4000 on all 3 ABIs. **Still signed with the debug keystore** — distribution blocker unchanged. Not smoke-tested on device (BlueStacks crashed during install and the user waived testing).
- **Wave 3 (2026-11-28) — `dbdaa24` pushed.** (1) Dock icons centered vertically (they kept home-grid top gravity while labels are hidden). (2) Liquid glass: QWEA0/Liquid-Glass-Android v2.0.11 via JitPack integrated as the dock glass layer — **gated to API 31+ devices** (`BlurGate.isDeviceCapable`), AGSL lens only on 33+; library defaults pin to pure-Kotlin `BOX_BLUR` (its `SMART`/aberration path loads the arm-only `libnativegauss.so`, and a failed `loadLibrary` on x86_64 is an uncatchable `Error`); capture is optimized + half-res with dynamic recapture off (full-res per-frame blur stalled BlueStacks). Static wallpaper is mirrored into the tree (`wallpaper_layer`) and `FLAG_SHOW_WALLPAPER` cleared once loaded — this is what lets glass/blur actually sample pixels; parallax is now a `translationX` on that layer (P4 solved without binder IPC); `ACTION_WALLPAPER_CHANGED` reloads it. Improved static rim/bevel material renders when gated off. R8 `-dontwarn` for API 36-only `RuntimeColorFilter`/`RuntimeXfermode`. **Lens path (33+/arm64) unverified — no such device attached.** (3) Customization added: hide/show apps in Library (+ Restore-hidden row), folder rename (editable title), dock-background toggle. Customization audit (Nova/Lawnchair-level gaps) ranked: accent color (actually missing, was assumed), icon size/label size, icon pack, Library sort/A-Z, backup-restore of layout, page transitions, wallpaper-scroll toggle — **not implemented, needs user pick**.
- **Release APK (wave 3 code):** `app/build/outputs/apk/release/app-release.apk` sha256 `8d6ac710...79429`, **3.99 MB** (budget < 4.0, was 3.49; +0.50 = glass library incl. arm .so). `release/` tracked artifacts still hold the wave-2 build (97bc60f5...) — refresh only when the user approves a new distribution. Release smoke: install ok, cold start ok, paging ok, crash buffer clean; 3 minor Choreographer skips during first cold start.
- **Next:** UI wave (#10) responsive design still pending; remaining customization items need prioritization; release/ artifacts refresh pending user approval.
- **UI wave (task #10):** iPadOS-inspired responsive design APPROVED (size classes <600 / 600-840 / ≥840dp, adaptive columns, ~600dp centered settings pane, height-based capacity, WindowMetrics + configChanges; verify RTL pager first). RTL baseline PASSED on API 28. **Liquid Glass:** user shared QWEA0/Liquid-Glass-Android; decision = **visual reference only** (option c) — extract rim-highlight/bevel/tint/corner rules into own RenderEffect/static drawables; NO liquidglass dependency (AGSL lens is API 33+ only; native libs have no x86_64; wallpaper is drawn outside the View tree so glass has nothing to refract). Design must be confirmed with the user BEFORE UI code (standing rule).

## 5. Delivery / distribution constraints (IMPORTANT)

- **Site republish is NOT authorized.** Site is live at https://kayumars-launcher-xgi5nn76rkl.qoder.website (siteId `01a1e9b8-b2da-719e-abeb-2f3f172218c6`, projectId `01a1e9b8-b2d8-7b34-98dc-b0298866418a`) and serves an OLD APK until republish is explicitly approved by the user.
- **Push to remote: NOT authorized.** Commits per fix ARE authorized.
- Release signing currently uses the **debug keystore** (distribution blocker for release).
- APK distribution rule: only hand out Gradle-built APKs after verifying sha256 changed (vs prior candidate) and LOAD alignment 0x4000. Do NOT hand out diagnostic builds as fixes.

## 6. Agent collaboration conventions (user preferences)

- Communicate with the user in **Persian**, terse.
- Minimal diffs / smallest change that solves the task; no speculative refactors.
- Ask to clarify requirements before large work; confirm design direction before UI code.
- Self-run privileged commands via UAC elevation prompt (user clicks Yes); use per-call timeouts + hang watchdog.
- Large downloads: give the user direct URLs; they download manually and attach the path.

## 7. Key paths

| What | Path |
|---|---|
| Launcher app | `kayumars/app/` (Kotlin, `com.kayumars.launcher`) |
| Rust core | `kayumars/core/` (`classify.rs`, `ffi.rs`, `gesture_engine/`) |
| MainActivity | `kayumars/app/src/main/java/com/kayumars/launcher/MainActivity.kt` |
| Icon/UI bits | `kayumars/app/src/main/java/com/kayumars/launcher/ui/` (`IconCache.kt`, `Squircle.kt`, `BackdropBlur.kt`, `motion/BlurGate.kt`) |
| Gradle build config | `kayumars/app/build.gradle.kts`, `kayumars/settings.gradle.kts` |
| Cargo config (16KB pages) | `kayumars/.cargo/config.toml` |
| APK build helper | `kayumars/scripts/compile_apk.py` |
| Download page | `kayumars-download/` |
| Acceptance evidence | `C:\Android\acceptance-wave1\`, `C:\Android\acceptance-rework\`, logs `C:\Android\gradle-build*.log` |
