# نقشه راه پروژه Kayumars Launcher

> تاریخ snapshot: 2026-12-20 (تاریخ سیستم) — HEAD بررسی‌شده: `9eebbb1` (2026-11-28).
> روش: بررسی درخت فایل‌ها، `git log --oneline --all`، `git branch -a`، `git status` و خواندن فایل‌های کلیدی. هیچ build کامل اجرا نشد (build health از اسناد و metadata موجود استنتاج شده، نه از اجرای تازه). هیچ source code تغییر نکرد و هیچ commit جدیدی ساخته نشد؛ تنها همین فایل ایجاد شده است.
> زبان متن فارسی است؛ اصطلاحات فنی انگلیسی عیناً حفظ شده‌اند.

## ۱. نمای کلی پروژه و Snapshot تکنولوژی

پروژه در ریشه repo دو پروژه نامرتبط را کنار هم دارد (`PROJECT_STATUS.md:7-15`):

| بخش | مسیر | شرح |
|---|---|---|
| لانچر اصلی Android | `kayumars/` | اپلیکیشن واقعی محصول؛ package برابر `com.kayumars.launcher` |
| پروژه وب Vite/React | `index.html`، `src/`، `package.json` | شبیه‌ساز/پروتوتایپ وب؛ از لانچر Android جداست و نباید با آن اشتباه شود |
| صفحه دانلود استاتیک | `kayumars-download/` | صفحه فارسی RTL دانلود APK (`index.html` + `styles.css` + APK) |
| خروجی‌های release | `release/`، `public/release/` | APKهای track‌شده در git؛ آخرین metadata مربوط به wave-2 است (پایین ببینید) |

### Stack لانچر Android (`kayumars/`)

- **UI:** Kotlin + View/XML (AppCompat + ViewBinding) — **نه Compose** (`PROJECT_STATUS.md:10`، `kayumars/app/build.gradle.kts:55-57`).
- **Core:** Rust در `kayumars/core/` که به `libkayumars_core.so` کامپایل می‌شود و از طریق JNI بارگذاری می‌شود؛ bridge در `kayumars/app/src/main/java/com/kayumars/launcher/bridge/Core.kt`. هنگام `UnsatisfiedLinkError`، fallback به classifier کاتلین در `pkg/AppClassifier.kt` انجام می‌شود (`PROJECT_STATUS.md:11-13`).
- **Gradle version catalog** (`kayumars/gradle/libs.versions.toml`): AGP `8.8.0`، Kotlin `2.1.0`، rust-android-gradle `0.9.4`، androidx-core-ktx `1.15.0`، appcompat `1.7.0`، recyclerview `1.4.0`، kotlinx-coroutines `1.10.1`، profileinstaller `1.4.1`، dynamicanimation/interpolator/palette `1.0.0`، junit `4.13.2`، androidx-junit `1.2.1`، espresso `3.6.1`، benchmark-macro `1.3.3`، uiautomator `2.3.0`.
- **SDK / نسخه اپ** (`kayumars/app/build.gradle.kts:9-23`): `compileSdk = 35`، `targetSdk = 35`، `minSdk = 26`، `versionCode = 1`، `versionName = "1.0.0"`، NDK `27.0.12077973`، ABIها: `arm64-v8a`، `armeabi-v7a`، `x86_64`. Java/Kotlin target برابر 17 (`:42-53`). نکته مهم: release با **debug keystore** امضا می‌شود (`:34`) — این یک blocker توزیع است (بخش ۵).
- **وابستگی خاص wave-3:** `com.github.QWEA0:liquidglass:v2.0.11` از JitPack (`kayumars/app/build.gradle.kts:104-105`، `kayumars/settings.gradle.kts:24-27`).
- **Rust core** (`kayumars/core/Cargo.toml`): package `kayumars_core 0.1.0`، edition 2021؛ وابستگی‌ها: `uniffi 0.28.3`، `jni 0.21`، `nucleo 0.2`، `bincode 1.3`، `serde 1.0`، `serde_json 1.0`، `thiserror 2.0`، `unicode-normalization 0.1`، `parking_lot 0.12`، `arc-swap 1.7`؛ dev: `criterion 0.5`، `tempfile 3.14`.
- **لایه Rust** (`kayumars/core/src/lib.rs:6-24`): ماژول‌های `classify`، `ffi`، `gesture_engine`، `history`، `index`، `jni_bridge`، `model`، `rank`، `search`، `store`. در `kayumars/.cargo/config.toml` صفحه‌های 16KB (`-z,max-page-size=16384`) برای هر ۴ تارگت Android تنظیم شده است (`PROJECT_STATUS.md:26`).
- **CI:** فایل `kayumars/.github/workflows/ci.yml` — دو job: `rust-check` (fmt + clippy + `cargo test --workspace` + bench با `|| true`) و `android-build` (JDK 17 + NDK r27c + `scripts/build-rust.sh` + `scripts/perf-gate.sh`). **توجه:** این workflow داخل `kayumars/` است، نه ریشه repo؛ برای اجرای GitHub Actions باید repository root/مسیر درست باشد — این نکته به‌عنوان ریسک در بخش ۵ ثبت شده، نه به‌عنوان قطعیت.
- **محیط build محلی** (`PROJECT_STATUS.md:19-27`): ويندوز بدون Android Studio و بدون MSVC؛ `JAVA_HOME=C:\Android\jdk-17`، `RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-gnu`، mirrorهای Aliyun برای Maven Central و Tencent mirror برای Gradle (به‌دلیل SSL-block). helper بیلد: `scripts/compile_apk.py`. تله شناخته‌شده jniLibs: rust-android-gradle دایرکتوری `build/rustJniLibs` را خالی می‌گذارد و کپی دستی در `app/build.gradle.kts:79-93` انجام می‌شود؛ بعد از تغییر Rust باید sha256 چک شود.
- **پروژه وب ریشه:** React `19.0.1`، Vite `8.3.0`، TypeScript `7.0.2`، Tailwind `4.3.3`، motion `12.23.24`، lucide-react (`package.json:13-37`). اسکریپت‌ها: dev/build/preview/lint=`tsc --noEmit`.
- **مجوزها:** فقط `QUERY_ALL_PACKAGES` و `EXPAND_STATUS_BAR`؛ صراحتاً «Zero network permissions. No INTERNET allowed» (`kayumars/app/src/main/AndroidManifest.xml:3-6`).

## ۲. معماری و ساختار فعلی (نمودار متنی)

```
Repo root
├── kayumars/                              ← محصول اصلی (Android launcher)
│   ├── app/                               ← ماژول :app (Kotlin/View)
│   │   └── src/main/java/com/kayumars/launcher/
│   │       ├── MainActivity.kt            ← entry point HOME/LAUNCHER؛ عملاً کل UI در همین یک فایل (~2939 خط در working tree)
│   │       ├── LauncherApp.kt             ← Application
│   │       ├── CrashReporter.kt
│   │       ├── bridge/Core.kt             ← JNI bridge به Rust (UniFFI/JNI)
│   │       ├── model/IosLayoutState.kt    ← مدل layout خانه: pages، dock، folderها، widget slotها، persistence با SharedPreferences/JSON
│   │       ├── pkg/                       ← AppIndexer، AppClassifier (+fallback کاتلین)، AppMetadataHelper، PackageChangeReceiver، PackageEventCoalescer
│   │       ├── notify/                    ← KayumarsNotificationListener + BadgeCounter
│   │       ├── service/KayumarsLockService.kt  ← AccessibilityService برای double-tap lock
│   │       ├── history/LaunchLogger.kt
│   │       └── ui/                        ← IconCache، BackdropBlur، Squircle، ResultsAdapter، SearchBar، و motion/ (BlurGate، MotionSpec، SpringPreset، …)
│   ├── core/                              ← Rust core (kayumars_core)
│   │   └── src/: classify.rs (دسته‌بندی اپ)، search.rs، rank.rs، index.rs، history.rs، store.rs، ffi.rs، jni_bridge.rs، gesture_engine/ (recognizer، detectors، dispatcher، profiles)
│   ├── benchmark/                         ← ماژول :benchmark (StartupBenchmark، ScrollBenchmark)
│   ├── scripts/                           ← build-rust.sh، bench.sh، perf-gate.sh
│   ├── gradle/libs.versions.toml، settings.gradle.kts (Aliyun + JitPack)
│   └── .github/workflows/ci.yml           ← CI (داخل kayumars، نه ریشه)
├── src/ ، index.html ، package.json       ← پروژه وب Vite/React جدا (Simulator/Research Lab) — آخرین تغییر commit‌شده‌اش همان scaffold اولیه است
├── kayumars-download/                     ← صفحه استاتیک دانلود APK
├── release/ ، public/release/             ← APKهای track‌شده + SHA256SUMS.txt + release-metadata.json
└── scripts/compile_apk.py                 ← helper بیلد (delegate به Gradle)
```

### Entry pointها (`AndroidManifest.xml`)

- `MainActivity` با `launchMode="singleTask"` و intent-filterهای `MAIN` + `HOME` + `DEFAULT` + `LAUNCHER` (`:24-37`).
- `KayumarsNotificationListener : NotificationListenerService` برای badge اعلان (`:43-51`).
- `KayumarsLockService : AccessibilityService` اختیاری برای double-tap lock (`:53-65`).
- `PackageChangeReceiver` به‌صورت dynamic داخل MainActivity ثبت می‌شود، نه در manifest (`:39-40`).

### نکته ساختاری مهم: کد Java قدیمی موازی

درخت `kayumars/app/src/main/java_src/` شامل نسخه‌های Java موازی همان کلاس‌هاست (`MainActivity.java` با 3502 خط، `Core.java`، `HybridGestureRecognizer.java` و…). این مسیر در sourceSet پیش‌فرض Gradle نیست و ظاهراً کامپایل نمی‌شود؛ باقی‌مانده scaffold اولیه است و ریسک گمراهی برای نگهدارنده دارد (بخش ۵).

### وضعیت درخت فعلی: committed در برابر working tree

این تمایز برای کل roadmap حیاتی است:

- **HEAD committed (`9eebbb1`):** آخرین کد لانچر همان wave-3 است: dock وسط‌چین، liquid glass (گیت‌شده به API 31+)، wallpaper درون‌درختی، hide/show اپ، folder rename، dock-background toggle.
- **Working tree ناتمام (pending):** تغییرات بزرگی روی همان فایل‌ها اعمال شده اما **commit نشده‌اند**: حدود ۲۴ فایل tracked تغییرکرده (931+ درج / 354− حذف در diffstat) به‌همراه فایل‌های untracked (به‌ویژه `ui/IconPackResolver.kt` جدید، تست‌های classify sync، و کل درخت `rust/*-wasm/` و `tests/kayumarsCore.test.ts`). جزئیات در بخش ۳.۳. هر ادعای «موجود بودن» فیچر در بخش ۴ صریحاً مشخص می‌کند committed است یا فقط pending در working tree.

## ۳. تاریخچه کامل commitها

مبنای استخراج: `git log --oneline --all` (فرمت hash/date/author/subject) + `git log --stat`. تعداد کل: **۲۱ commit** روی تنها branch یعنی `main` (`origin/main` همگام: جلو/عقب = 0/0 نسبت به HEAD؛ وضعیت «NOT authorized برای push» در اسناد پروژه ثبت شده است — `PROJECT_STATUS.md:57`، `PHASE2.md:7`).

### ۳.۱ جدول کامل (همه commitها، از جدید به قدیم)

| # | Hash | تاریخ | نویسنده | موضوع | خلاصه فایل‌های تغییرکرده و نیت استنتاج‌شده |
|---|---|---|---|---|---|
| 1 | `9eebbb1` | 2026-11-28 | bazidasi | docs: record wave-3 status (dock fix, liquid glass, customization) | فقط `PROJECT_STATUS.md` (۴ خط). ثبت وضعیت wave-3 در سند وضعیت. |
| 2 | `dbdaa24` | 2026-11-28 | bazidasi | feat(dock): liquid glass dock, in-tree wallpaper backdrop, customization options | ۱۲ فایل، 252+/9−. dock شیشه‌ای liquid glass (API 31+ via `BlurGate.isDeviceCapable`)، آینه‌کردن wallpaper داخل درخت (`wallpaper_layer`)، وسط‌چین شدن آیکون‌های dock، گزینه‌های hide/show اپ در Library، folder rename، dock-background toggle. |
| 3 | `76d462e` | 2026-11-26 | bazidasi | chore(release): ship wave-2 build | انتشار build wave-2: `PHASE2.md` + `PROJECT_STATUS.md` جدید، APKهای `release/` و `public/release/` به‌روز (3,664,750 بایت)، `release-metadata.json` و SHA256SUMS. |
| 4 | `a41733b` | 2026-11-24 | bazidasi | perf: drop startup/resume hot spots (P1,P2,P3,P4,P7,P9) | `MainActivity.kt` + `AppIndexer.kt` (117+/25−). حذف نقاط داغ startup/resume: بدون rebuild پیجر در resume، debounce اسپات‌لایت ۹۰ms، ذخیره off-main، single-flight scan. P5/P6/P8 عمداً انجام نشد. |
| 5 | `e2b64b5` | 2026-11-24 | bazidasi | feat(packages): index work-profile apps through LauncherApps | `AppIndexer.kt` (129 خط)، `LaunchLogger.kt`، `IconCache.kt` + تست dedupe. ایندکس اپ‌های work profile از طریق `LauncherApps` و لانچ با `startMainActivity`. |
| 6 | `800a59f` | 2026-11-24 | bazidasi | fix(core): schedule a trailing write when a debounced save is skipped | فقط `kayumars/core/src/ffi.rs` (38+/5−). زمان‌بندی trailing write وقتی ذخیره debounced رد می‌شود (B10). |
| 7 | `324fae3` | 2026-11-24 | bazidasi | fix(layout): reseed a home that persisted as initialized but empty | `IosLayoutState.kt` + تست reseed (62 خط). خانه‌ای که initialized ذخیره شده ولی خالی است دوباره seed می‌شود (B9)؛ گارد در برابر scan خالی. |
| 8 | `0d4ec8a` | 2026-11-24 | bazidasi | fix(home): persist the known-package set so cold-start installs are detected | فقط `MainActivity.kt` (17 خط). ذخیره مجموعه پکیج‌های شناخته‌شده در prefs تا نصب هنگام خاموشی در cold start تشخیص داده شود (B7). |
| 9 | `80b2f03` | 2026-11-20 | bazidasi | feat(diagnostics): log scan and package-event coalescing | `MainActivity.kt`، `AppIndexer.kt`، `PackageEventCoalescer.kt` + تست. لاگ گرفتن از scan و coalescing رویدادهای پکیج (600ms). |
| 10 | `43ccd3b` | 2026-11-20 | bazidasi | fix(icons): mask app icons through a bitmap composite | فقط `IconCache.kt`. ماسک آیکون با bitmap composite (drawPath+DST_IN روی API 28 no-op بود). |
| 11 | `bfe2de3` | 2026-11-20 | bazidasi | fix(home): stop drag-to-dock crash on cancelled drags | فقط `MainActivity.kt` (62 خط). ACTION_CANCEL دیگر به‌عنوان drop پردازش نمی‌شود (NPE در onMeasure)؛ لغو drag حالا drag را abort می‌کند — تغییر معنایی عمدی. |
| 12 | `3625ff7` | 2026-11-20 | bazidasi | fix(blur): gate backdrop blur behind BlurGate and expose the pref toggle | `MainActivity.kt`، `BackdropBlur.kt`، `motion/BlurGate.kt`. گیت‌کردن backdrop blur و نمایش toggle تنظیمات. |
| 13 | `8016328` | 2026-11-20 | bazidasi | fix(icons): single-flight loads, real byte budget, size-keyed entries | فقط `IconCache.kt` (77 خط). بارگذاری single-flight، بودجه بایت واقعی 8MB، رکوردهای size-keyed. |
| 14 | `5509463` | 2026-11-20 | bazidasi | fix(packages): coalesce install/update broadcasts into one scan | `MainActivity.kt` + فایل جدید `PackageEventCoalescer.kt` + تست (600ms). جمع‌کردن broadcastهای نصب/آپدیت در یک scan. |
| 15 | `7ebad74` | 2026-11-20 | bazidasi | fix(badges): count Notification.number and skip group summaries | فایل جدید `BadgeCounter.kt` (28 خط)، `KayumarsNotificationListener.kt` + تست (53 خط). شمارش `Notification.number` و ردکردن group summaryها. |
| 16 | `59ce49d` | 2026-11-20 | bazidasi | fix(home): evict dock overflow onto the real page capacity | `MainActivity.kt`، `IosLayoutState.kt` + تست dock (38 خط). سرریز dock روی ظرفیت واقعی صفحه evict می‌شود. |
| 17 | `e411aa1` | 2026-11-20 | bazidasi | fix(indexer): de-duplicate launcher activities by package | فقط `AppIndexer.kt` (+4 خط). حذف تکراری‌های launcher activity بر اساس package. |
| 18 | `0260301` | 2026-11-20 | bazidasi | fix(library): fall back to Kotlin classification when native core is unavailable | `AppClassifier.kt` (79 خط)، `AppMetadataHelper.kt` + تست (46 خط). fallback کاتلین برای دسته‌بندی وقتی native core در دسترس نیست (B1). |
| 19 | `d1899f8` | 2026-11-18 | bazidasi | feat(launcher): iOS UI overhaul, Rust app classify | بزرگ‌ترین commit میانی: ۸۰ فایل، 3828+/1155−. بازطراحی کامل iOS-style، افزودن `classify.rs` (225 خط) و `jni_bridge.rs` (384 خط) در Rust، حذف `GestureEngineBridge.kt` (350 خط)، یکپارچه‌سازی liquid-glass دارایی‌ها و APK دانلود، راه‌اندازی Gradle wrapper. |
| 20 | `1d4ee3d` | 2026-11-16 | amir hussein faramarzi | feat: initialize Kayumars launcher project scaffold | commit غول‌پیکر scaffold: ۲۲۸ فایل، 27284+ خط. کل monorepo اولیه: لانچر Kotlin موازی با نسخه Java در `java_src/`، Rust core کامل (شامل gesture_engine با recognizer 699 خطی)، پروژه وب Vite/TS، اسکرین‌شات‌های مرجع Niagara/Smart Launcher، APK اولیه (`2.91MB`→بعدها بزرگ‌تر). |
| 21 | `ab70154` | 2026-11-16 | amir hussein faramarzi | Initial commit | فقط `README.md` (۱۱ خط). |

### ۳.۲ گروه‌بندی فازی (بر اساس شواهد commitها و اسناد)

| فاز | بازه | commitها | ماهیت |
|---|---|---|---|
| **Phase 0 — Scaffold** | 2026-11-16 | `ab70154`، `1d4ee3d` | ساخت monorepo از صفر: لانچر (Kotlin + موازی Java در `java_src`)، Rust core با gesture engine، وب‌پروتوتایپ، APK اولیه. |
| **Phase 1 — iOS overhaul** | 2026-11-18 | `d1899f8` | تغییر جهت طراحی به iOS-style View/XML؛ حذف GestureEngineBridge کاتلین؛ تولد classify در Rust و jni_bridge. |
| **Wave 1 — Bugfix** | 2026-11-20 | `0260301`→`80b2f03` (۱۰ commit) | رفع B1 (fallback classifier)، B2 (coalescer)، B3 (badge)، B4/B5 (IconCache)، B6 (dedupe)، B8 (dock overflow)، B12 (BlurGate) + رفع کرش drag-to-dock و ماسک آیکون. طبق `PROJECT_STATUS.md:42-44`: 24/24 تست JVM سبز. |
| **Wave 2 — Bugfix + Perf** | 2026-11-24 | `0d4ec8a`، `324fae3`، `800a59f`، `e2b64b5`، `a41733b` (۵ commit) | رفع B7 (known-set)، B9 (reseed)، B10 (trailing write در Rust)، B11 (work profile via LauncherApps) + perfهای P1,P2,P3,P4,P7,P9. طبق سند وضعیت: 29/29 تست JVM و 20 تست Rust سبز، `assembleDebug` سبز. |
| **Wave 2 — Release** | 2026-11-26 | `76d462e` | انتشار APK wave-2 در `release/` (sha256 `97bc60f5…e6e3641`، 3.49MB، LOAD align 0x4000). هنوز با debug keystore. smoke روی دستگاه انجام نشد (BlueStacks هنگام نصب کرش کرد و تست waive شد). |
| **Wave 3 — Dock/Liquid Glass/Customization** | 2026-11-28 | `dbdaa24`، `9eebbb1` | وسط‌چین dock، liquid glass گیت‌شده API 31+، wallpaper درون‌درختی، hide/show اپ، folder rename، dock-bg toggle. APK ریلیز wave-3 ساخته شد (3.99MB، sha `8d6ac710…79429`) اما در `release/` track‌شده هنوز APK wave-2 است (`PROJECT_STATUS.md:50`). |
| **Pending (working tree)** | — | commit نشده | تغییرات بزرگ ناتمام روی HEAD: سفارشی‌سازی پیشرفته (accent color، icon pack، اندازه آیکون/لیبل، page transition، Library sort، backup/restore) + درخت `rust/*-wasm/` + تست‌های sync. جزئیات در ۳.۳. |

### ۳.۳ تغییرات Pending (commit نشده / untracked) — جدا از تاریخچه

وضعیت در زمان snapshot (`git status`): branch برابر `main`، همگام با `origin/main`، بدون commit جلوافتاده؛ اما working tree به‌شدت کثیف است.

**الف) فایل‌های tracked تغییرکرده (۲۴ فایل، 931+ / 354−):**
- منطق/مدل: `MainActivity.kt` (+490 خط تغییر خالص در diff)، `model/IosLayoutState.kt`، `pkg/AppClassifier.kt`، `ui/IconCache.kt`، `ui/ResultsAdapter.kt`، `ui/motion/MotionSpec.kt`، `ui/motion/SpringPreset.kt`، `kayumars/core/src/classify.rs`، `src/engine/kayumarsCore.ts`.
- منابع/رنگ/ابعاد: `drawable/bg_dock.xml`، چند layout (`activity_main`، `card_folder`، `item_library_tile`، `menu_context`، `overlay_page_overview`، `overlay_spotlight`، `page_library`، `sheet_widget_picker`)، `values/colors.xml`، `values-night/colors.xml`، `values/dimens.xml`، `values/strings.xml`، `values-fa/strings.xml`.
- تست: `IosLayoutStateReseedTest.kt`.

از روی خطوط افزوده‌شده در working tree (مثلاً `MainActivity.kt:151-447` و `:2348-2625`) مشخص است کار در جریان این‌هاست: **accent color override** (`PREF_ACCENT`)، **icon pack** (`PREF_ICON_PACK` + `IconPackResolver`)، **icon/label size** (`PREF_ICON_SIZE`/`PREF_LABEL_SIZE`)، **wallpaper scroll toggle**، **page transition** (`PREF_PAGE_TRANSITION`)، **Library sort** (`PREF_LIBRARY_SORT`)، **backup export/import** (`exportBackup()`/`importBackup()` در `:2473-2475`). در HEAD committed هیچ‌کدام از این‌ها نیستند (بررسی `git show HEAD:…MainActivity.kt` برای accent/iconPack خالی برگشت).

**ب) فایل‌های untracked جدید:**
- `kayumars/app/src/main/java/com/kayumars/launcher/ui/IconPackResolver.kt` — resolver سبک ADW/Nova برای icon packها بر اساس `appfilter.xml` (هدر فایل).
- `kayumars/app/src/test/java/com/kayumars/launcher/pkg/AppClassifierSyncTest.kt`
- `kayumars/core/tests/classify_sync_test.rs` + `kayumars/core/tests/fixtures/classify_cases.json`
- `src/engine/searchCore.ts` (وب TS)
- `tests/kayumarsCore.test.ts`
- کل درخت `rust/gestureengine-rs-wasm/` و `rust/searchcore-rs-wasm/` (پورت‌های WASM در قالب rust-anything: `Cargo.toml`، `src/port.rs`، `cases.jsonl`، `report/REPORT.md` و…) + `rust/audit.jsonl`. این‌ها **خارج از kayumars/** هستند و به‌نظر می‌رسد حاصل اجرای ابزار پورت روی gesture/search engineها باشند، نه جزئی از بیلد لانچر.

**ج) تذکر:** طبق `PROJECT_STATUS.md:49-51` سفارشی‌سازی‌های باقی‌مانده (accent color واقعی، icon size/label size، icon pack، Library sort/A-Z، backup-restore، page transitions، wallpaper-scroll toggle) در wave-3 «not implemented, needs user pick» بودند. درخت pending دقیقاً همین‌ها را در حال پیاده‌سازی نشان می‌دهد؛ بنابراین وضعیت آن‌ها در بخش ۴ «partial/pending» است، نه «done»، تا وقتی merge/commit و تست شوند.

## ۴. موجودی فیچرها (شواهد-محور، با مسیر فایل)

وضعیت‌ها: **پیاده‌شده (committed)** = در HEAD وجود دارد و (طبق اسناد) تست/اسموک شده؛ **pending** = فقط در working tree؛ **partial** = ناقص یا مشروط؛ **stubbed/missing** = غایب یا عمداً ناتمام.

### ۴.۱ پیاده‌شده و committed

| فیچر | شاهد |
|---|---|
| صفحه خانه iOS-style چندصفحه‌ای (pager) + Today/widgets + Library + Settings | `MainActivity.kt` (pager و `getPageCapacity()`)، layoutهای `page_home`/`page_library`/`page_today`/`page_settings`، مدل `IosLayoutState.kt` (seed/normalize/prune/reorder/merge، `:99-367`) |
| Dock با ظرفیت قابل تنظیم (۴ تا ۶) و eviction سرریز | `IosLayoutState.addToDock` (`:305`) + commit `59ce49d` + تست `IosLayoutStateDockTest` |
| Folderها: ساخت خودکار با merge، بازکردن، rename (editable title) | `IosLayoutState.mergeSlotsIntoFolder` (`:269`)، `card_folder.xml`، commit wave-3 (`dbdaa24`) |
| جست‌وجوی Spotlight (فازی، با rank فرکانس×تازگی در Rust) + debounce | `kayumars/core/src/search.rs`، `rank.rs`، `index.rs`؛ debounce ۹۰ms در commit perf (`a41733b`) |
| ایندکس اپ‌های نصب‌شده + dedupe بر اساس package + coalescing رویدادها (600ms) | `pkg/AppIndexer.kt`، `pkg/PackageEventCoalescer.kt`، commitهای `e411aa1`، `5509463`، `80b2f03` |
| دسته‌بندی اپ‌ها برای Library (Rust `classify.rs` + fallback کاتلین) | `kayumars/core/src/classify.rs`، `pkg/AppClassifier.kt`، `AppMetadataHelper.kt`، commit `0260301` |
| Work profile از طریق `LauncherApps` (ایندکس + لانچ + آیکون متمایز) | commit `e2b64b5`، `AppIndexer.kt`، `LaunchLogger.kt` — **اما روی دستگاه تست نشده** (fixture روی API 28 نیست، `PROJECT_STATUS.md:47`) |
| کش آیکون: single-flight، بودجه 8MB LruCache، کلید وابسته به اندازه/density، ماسک squircle با composite | `ui/IconCache.kt`، commitهای `8016328`، `43ccd3b`؛ `ui/Squircle.kt` |
| Badge اعلان روی آیکون (شمارش `Notification.number`، رد group summary) | `notify/KayumarsNotificationListener.kt`، `notify/BadgeCounter.kt`، commit `7ebad74` + تست |
| اعلان «اپ جدید نصب شد» (new dot) + تشخیص نصب هنگام خاموشی | `MainActivity.kt` (known-set persisted، commit `0d4ec8a`)؛ reseed خانه خالی commit `324fae3` |
| Gestureها: double-tap قفل، pinch overview، swipe به Spotlight | `service/KayumarsLockService.kt`، pinch detector در `MainActivity.kt` (`:507-523`)، Rust `gesture_engine/` (recognizer/detectors) — توجه: `GestureEngineBridge.kt` کاتلین در `d1899f8` حذف شد |
| Widgets صفحه Today (AppWidgetHost، انتخاب و bind) | `MainActivity.kt` (import `AppWidgetHost/Manager`، `:240-314`)، `sheet_widget_picker.xml`، `WidgetSlot` در `IosLayoutState.kt:29` |
| Liquid glass روی dock (گیت API 31+، لنز AGSL فقط 33+) + wallpaper درون‌درختی + parallax با translationX | commit `dbdaa24`؛ `ui/motion/BlurGate.kt` (`isDeviceCapable`)، `ui/BackdropBlur.kt`؛ **مسیر لنز 33+/arm64 روی دستگاه راستی‌آزمایی نشده** |
| سفارشی‌سازی پایه: hide/show اپ در Library (+ ردیف Restore-hidden)، folder rename، dock-background toggle، نمایش/عدم نمایش صفحات و لیبل‌ها، grid ستون/ردیف، theme (system/light/dark) | commit `dbdaa24` + تنظیمات در `MainActivity.kt` |
| ذخیره‌سازی Rust با debounced save + trailing write | `kayumars/core/src/ffi.rs`، commit `800a59f`؛ `store.rs`/`history.rs` |
| ریکاوری layout: merge/migration تست‌ها | تست‌های `IosLayoutStateMergeTest`، `IosLayoutStateMigrationTest`، `IosLayoutStateDockTest`، `IosLayoutStateReseedTest` |

### ۴.۲ ناقص / مشروط / pending (فقط working tree)

| مورد | وضعیت و شاهد |
|---|---|
| Accent color قابل انتخاب | در HEAD غایب؛ در working tree: `PREF_ACCENT`، `accentChoices` در `MainActivity.kt:2571-2625` (pending، تست‌نشده) |
| Icon pack (ADW/Nova `appfilter.xml`) | فایل `ui/IconPackResolver.kt` untracked؛ استفاده در `MainActivity.kt:451-452, 2625+` (pending) |
| اندازه آیکون و لیبل (اسلایدر) | `PREF_ICON_SIZE`/`PREF_LABEL_SIZE` در working tree (`MainActivity.kt:442-443, 2358-2373`) (pending) |
| Page transition انتخابی | `PREF_PAGE_TRANSITION` (`:446`) (pending) |
| Library sort الفبایی/دسته‌ای قابل انتخاب | `PREF_LIBRARY_SORT` (`:157, 447`) (pending) |
| Backup / Restore از layout (`exportBackup`/`importBackup`) | (`MainActivity.kt:2473-2475`) (pending) |
| Wallpaper-scroll toggle | (`MainActivity.kt:445, 2377`) — در committed فقط parallax پیاده شده بود؛ toggle در pending است |
| همگام‌سازی جدول کلیدواژه Kotlin↔Rust classify | تست‌های sync جدید untracked: `AppClassifierSyncTest.kt`، `classify_sync_test.rs`+`fixtures/classify_cases.json` — دقیقاً برای بستن ریسک «دست‌به‌دست ماندن دو جدول» (`PROJECT_STATUS.md:13`) |
| پورت WASM وب برای gesture/search engine | درخت `rust/*-wasm/` و `tests/kayumarsCore.test.ts` و `src/engine/searchCore.ts` (untracked؛ خارج از بیلد Android) |

### ۴.۳ غایب یا عمداً انجام‌نشده (طبق اسناد موجود، نه حدس)

- **Responsive design / Wave UI (#10):** طراحی iPadOS-inspired (size classهای ‎<600 / 600–840 / ≥840dp، ستون تطبیقی، settings pane حدود ‎600dp متمرکز، `WindowMetrics` + `configChanges`) تأیید شده ولی پیاده نشده (`PROJECT_STATUS.md:51-52`، `PHASE2.md:38`).
- **Perfهای P5/P6/P8:** صریحاً «deliberately not done» / «not tested» (`PROJECT_STATUS.md:46-47`)؛ شرح کاملشان فقط روی Team task board بوده و روی دیسک نیست (`PHASE2.md:31-37`).
- **امضای release واقعی:** هنوز debug keystore (`app/build.gradle.kts:34`) — blocker توزیع.
- **به‌روزرسانی `release/` به APK wave-3:** عمداً نگه داشته شده تا تأیید کاربر (`PROJECT_STATUS.md:50`).
- **تست مسیرهای API 31+/33+** (liquid glass lens، RenderEffect/AGSL): دستگاه آن‌ها در دسترس نیست؛ تنها دستگاه BlueStacks API 28 است (`PROJECT_STATUS.md:31-35`).
- **TODO/FIXME در کد tracked:** جست‌وجوی `TODO|FIXME|XXX|HACK` در درخت tracked هیچ TODO واقعی برنگرداند (نتایج فقط کلمات داخل جدول کلیدواژه‌ها مثل `"todo"` در classifierها و `Math.pow` در Squircle بودند). یعنی بدهی فنی عمدتاً در معماری/اسناد است، نه کامنت‌های TODO.

## ۵. Issues شناخته‌شده و بدهی فنی (Tech Debt / Risks)

1. **تورم `MainActivity.kt`:** یک کلاس حدود ۲۹۳۹ خطی در working tree که pager، dock، folder، spotlight، settings، widget، glass، drag و gesture را هم‌زمان حمل می‌کند. هر تغییر در آن ریسک regression بالایی دارد و review را سخت می‌کند. (کاهش آن در Wave 0/1 هدف است، بدون refactor نمایشی.)
2. **Working tree عظیم و commitنشده:** ~۲۴ فایل تغییرکرده + ده‌ها untracked (به‌ویژه دو درخت کامل `rust/*-wasm/`). ریسک از دست رفتن کار و نامشخص بودن «کد واقعی محصول» در برابر آزمایش‌ها. اولین کار roadmap باید تثبیت (stabilize) و تفکیک این‌ها باشد.
3. **کد موازی Java در `java_src/`:** نسخه‌های کامل Java همان کلاس‌ها track شده‌اند ولی در sourceSet نیستند؛ گمراه‌کننده و مستعد drift. یا باید archive شوند یا حذف (تصمیم نگهدارنده — بخش ۷).
4. **دو جدول classify موازی (Kotlin و Rust):** ریسک drift صریحاً در `PROJECT_STATUS.md:13` آمده؛ تست‌های sync در pending همین را هدف گرفته‌اند ولی هنوز merge نشده‌اند.
5. **امضای debug برای release:** توزیع رسمی ممکن نیست (`build.gradle.kts:34`)؛ همین حالا APKهای `release/` هم با همان کلیدند.
6. **ناهماهنگی artifactها:** `release/release-metadata.json` مربوط به wave-2 (sha `97bc60f5…`) است درحالی‌که APK wave-3 ساخته شده (sha `8d6ac710…`، 3.99MB). دو APK متفاوت در repo و در `app/build/outputs` وجود دارد و معلوم نیست کدام «رسمی» است.
7. **مسیر CI نامطمئن:** `ci.yml` داخل `kayumars/` قرار دارد؛ اگر GitHub repo root همان ریشه بیرونی باشد، Actions آن را نخواهد دید. همچنین bench با `|| true` عملاً gate نیست.
8. **شکاف تست دستگاهی:** work profile، مسیر liquid glass ‏33+، و روی arm64 واقعی تست نشده‌اند؛ تنها BlueStacks API 28 ‏x86_64 در دسترس است و خود سند هم روی همین محدودیت صادق است.
9. **وابستگی JitPack تک‌منبعى:** `liquidglass v2.0.11` فقط از JitPack می‌آید و `.so` آن arm-only است؛ روی x86_64 مسیر SMART با خطای `loadLibrary` غیرقابل catch روبه‌رو می‌شود (با pin به `BOX_BLUR` دور زده شده — `PROJECT_STATUS.md:49`).
10. **APKهای باینری داخل git:** `release/*.apk` (دو کپی هم‌اندازه) و `public/release/` و `kayumars-download/*.apk` تاریخچه را سنگین می‌کنند؛ نگهداری‌شان باید با سیاست انتشار هماهنگ شود.
11. **اسناد پراکنده و در حال کهنگی:** `README.md` ریشه هنوز ادعاهای perf قدیمی (مثلاً 2.55MB و 112ms) و معماری مبتنی بر UniFFI را نشان می‌دهد درحالی‌که وضعیت واقعی در `PROJECT_STATUS.md`/`PHASE2.md` است؛ خواننده جدید ممکن است از README گمراه شود.
12. **Build health (بر اساس اسناد، نه اجرای تازه):** آخرین وضعیت ثبت‌شده: JVM ‏29/29 سبز، Rust ‏20 تست سبز، `assembleDebug` سبز، LOAD alignment ‏0x4000 روی هر سه ABI، APKهای wave-2/wave-3 با sha256 به‌روزشده (`PROJECT_STATUS.md:44-50`). این اعداد برای snapshot قدیمی‌اند و با working tree فعلی باید دوباره راستی‌آزمایی شوند (Wave 0).

## یافته‌های تحقیق ویژگی‌ها (ادغام‌شده از `research-launcher-features.md`)

> گزارش کامل (۳۲۳ خط، با سختی S/M/L، API/Permission و ریسک هر فیچر): `research-launcher-features.md` در ریشه پروژه. خلاصه ادغام‌شده زیر فقط نگاشت به موج‌هاست؛ جزئیات و ماتریس رقبا در همان فایل است.

**هویت محصول:** لانچر سریع، آفلاین و فارسی/RTL-دوست با هسته Rust؛ Nova-clone نسازید. شخصی‌سازی عمیق + جستجوی قوی، روی پایه موجود (pager ‏`[Today|Home|Library]`، پوشه، Dock، Spotlight، اعلان شمارشی، آیکون‌پک ADW، ویجت‌هوست، بکاپ SAF، قفل دوضربه‌ای Accessibility، work profile ایندکس‌شده).

**Wave 1 ‏(MUST — موج بعدی، از گزارش تحقیق §۱۰):** ‏۱) Responsive/landscape/tablet (Wave UI ‏#10 تأییدشده، L) ۲) Dynamic Color واقعی ‎API31+‎ (S-M؛ تابع `sampleWallpaperAccent` فعلی مرده است) ۳) Themed/monochrome icons ‏‎API33+‎ (M) ۴) Onboarding + درخواست `ROLE_HOME` (M) ۵) ژست قابل‌برنامه‌ریزی صفحه روی موتور Rust موجود + haptics (M-L) ۶) جستجوی مخاطبین opt-in/وب/تنظیمات کامل (M) ۷) ویجت: configure launch + picker سرچ‌دار/preview + drag-resize (M-L) ۸) دسته دستی Library + مرتب‌سازی recency + Layout Lock (M) ۹) احترام به `fontScale` سیستم + audit ‏TalkBack/reduced-motion (S-M) ۱۰) Dot اعلان + سرچ Settings + مهاجرت Predictive Back برای target36 (S-M).

**Wave 2 ‏(SHOULD):** Vault سبک (PIN/Biometric روی `hiddenLibraryPkgs`)، Import از Nova backup، میانبر در Spotlight/پین روی Home، ژست per-icon، دسته پوشه در Drawer، ویرایش آیکون per-app، At a Glance آفلاین (باتری/تقویم)، والپیپر preset آفلاین از Photo Picker.

**Wave 3 ‏(NICE، فقط با کشش کاربر):** ترنزیشن صفحه، تم نام‌دار، recent searches متنی، اسکرین‌شات اخیر در Spotlight، routines سبک.

**صریحاً خارج از roadmap:** Cloud sync، شبکه/هوا/فید خبری، جایگزینی Recents، گسترش Accessibility، خواندن محتوای نوتیف، Slices، Kid mode، مهاجرت کامل به Compose.

**کیفیت منابع تحقیق:** ‏`websearch` با خطای HTTP 402 در دسترس نبود؛ منابع رسمی (Android 13–16، Predictive Back، AppWidgets، `RoleManager`، Lawnchair 16) با `webfetch` گرفته شده‌اند (URLها در §۱۱ گزارش). ادعاهای رقبا از دانش بازار است و قبل از انتشار خارجی باید با صفحات فروشگاه‌ها دوباره راستی‌آزمایی شود. هیچ شکافی روی دستگاه واقعی تست نشده (فقط BlueStacks ‏API28 در دسترس بوده).

## ۶. برنامه موج بعدی (Next Wave Plan)

ترتیب زیر بر اساس شواهد فعلی (pendingها، بدهی‌ها و اسناد) است و با یافته‌های تحقیق ویژگی‌ها (بخش بالا، ادغام‌شده از `research-launcher-features.md`) هم‌راستا شده است. برآورد تلاش: S ‏(کوچک، ‏<نیم روز)، M ‏(متوسط، ‏۱–۳ روز)، L ‏(بزرگ، بیش از ۳ روز).

### Wave 0 — Stabilization (تثبیت) · هدف: working tree قابل انتشار و قابل اعتماد

| کار | وابستگی | تلاش | معیار پذیرش |
|---|---|---|---|
| تفکیک pendingها: (الف) سفارشی‌سازی لانچر، (ب) تست‌های sync طبقه‌بندی، (ج) درخت `rust/*-wasm/` و تست وب — هر گروه روی branch/commit جدا | — | M | هر گروه مستقل قابل revert باشد؛ هیچ فایل untracked گمشده نماند |
| اجرای کامل گیت‌های build روی HEAD+pending: تست‌های JVM، `cargo test` در `kayumars/`، `assembleDebug` و بررسی sha256 + LOAD alignment | کار قبل | S–M | خروجی هر گیت ثبت شود؛ اگر قرمز است، قبل از فیچر جدید رفع شود |
| تصمیم و اعمال درباره `java_src/` (حذف از git یا انتقال به archive خارج source) | تأیید نگهدارنده | S | درخت فعال فقط یک پیاده‌سازی Kotlin داشته باشد |
| همگام‌کردن `release/` با یک APK منتخب و مستندکردن sha256 در `release-metadata.json` | تأیید نگهدارنده | S | یک APK رسمی، یک sha، یک metadata |

### Wave 1 — Core hardening (سخت‌کردن هسته) · هدف: بستن ریسک‌های correctness

| کار | وابستگی | تلاش | معیار پذیرش |
|---|---|---|---|
| merge تست‌های sync ‏Kotlin↔Rust classify و رساندن هر دو جدول به یک fixture واحد (`classify_cases.json`) | Wave 0 | M | تست sync در CI/local سبز؛ افزودن کلیدواژه فقط در یک جا لازم باشد |
| شکستن تدریجی `MainActivity` به واحدهای مسئولیت‌دار (pager/dock/settings/widget) بدون تغییر رفتار | Wave 0 | L | رفتار UI بدون تغییر؛ تست‌های موجود سبز؛ diff هر واحد جدا و قابل review |
| تعیین تکلیف perfهای P5/P6/P8 (شرحشان الآن فقط روی task board است) | دریافت شرح از board | S (تصمیم) + M (اجرا) | یا پیاده و اندازه‌گیری شوند یا رسماً از backlog حذف شوند |
| اصلاح CI: انتقال/فعال‌سازی workflow در جای درست repo و حذف `|| true` از bench اگر gate واقعی است | Wave 0 | S | CI روی push اجرا شود و نتیجه‌اش روی همان commit قابل مشاهده باشد |

### Wave 2 — Customization (تکمیل فیچرهای pending) · هدف: بستن لیست سفارشی‌سازی معوق

| کار | وابستگی | تلاش | معیار پذیرش |
|---|---|---|---|
| Accent color واقعی (انتخاب از پالت + حالت پیش‌فرض سیستمی) | Wave 0 | S | در HEAD commit شود؛ با تغییر تم/حالت شب درست بماند (pending در working tree هست) |
| Icon pack با `IconPackResolver` (لیست پک‌ها، نگاشت `appfilter.xml`، fallback به آیکون اصلی) | Wave 0 | M | روی حداقل یک icon pack واقعی تست شود؛ نبود پک کرش ندهد |
| اندازه آیکون/لیبل و page transition و Library sort و wallpaper-scroll toggle | Wave 0 | M | هر چهار مورد در تنظیمات حاضر و ماندگار (persisted) باشند |
| Backup/Restore کامل layout (خروجی/ورودی JSON با `IosLayoutState` و نسخه‌بندی فرمت) | Wave 1 | M | export و import رفت‌وبرگشتی روی دستگاه تست شود؛ فرمت ناسازگار رد شود، کرش ندهد |
| تست دستگاهی work profile و مسیرهای API 31+ (یا ثبت صریح «بدون دستگاه، ریسک پذیرفته‌شده») | دسترسی به دستگاه arm64 | M | نتیجه تست یا اسموک روی arm64 ثبت شود؛ در غیر این صورت ریسک در سند وضعیت بماند |

### Wave 3 — Responsive UI (#10) · هدف: اجرای طراحی تأییدشده

| کار | وابستگی | تلاش | معیار پذیرش |
|---|---|---|---|
| پیاده‌سازی size classها (‎<600 / 600–840 / ≥840dp)، ستون تطبیقی، سقف عرض settings حدود ‎600dp، ظرفیت مبتنی بر ارتفاع، `WindowMetrics` + `configChanges` | تأیید نهایی طراحی با کاربر (قاعده ایستاده پروژه) + Wave 1 | L | روی سه کلاس اندازه + RTL/LTR + landscape اسموک شود؛ RTL baseline از قبل پاس شده و نباید بشکند |
| راستی‌آزمایی مسیر لنز liquid glass روی دستگاه API 33+/arm64 | دستگاه مناسب | M | یا تأیید بصری/عملکردی ثبت شود یا فیچر روی همان APIها موقتاً gate بماند |

### Wave 4 — Release readiness · هدف: توزیع رسمی

| کار | وابستگی | تلاش | معیار پذیرش |
|---|---|---|---|
| امضای release واقعی (keystore امن خارج از repo، فرایند چرخش کلید) | تصمیم نگهدارنده + Wave 0 | M | APK نهایی با کلید release امضا شود و `apksigner verify` پاس کند |
| سیاست انتشار: نگهداری یا حذف APKهای باینری تکراری از git، به‌روزرسانی `release-metadata.json` و صفحه دانلود | Wave 0 | S | یک کانال انتشار مشخص و یک artifact رسمی |
| به‌روزرسانی `README.md` ریشه با اعداد perf واقعیِ اندازه‌گیری‌شده و معماری فعلی (JNI به‌جای ادعای قدیمی UniFFI) | Wave 1 | S | خواننده جدید از README به همان وضعیت اسناد وضعیت برسد |

## ۷. پرسش‌های باز و تصمیم‌های لازم از نگهدارنده

1. سرنوشت `rust/*-wasm/` و `tests/kayumarsCore.test.ts` چیست؟ جزئی از محصول (وب/پروتوتایپ) می‌مانند، به repo جدا می‌روند، یا آرشیو می‌شوند؟ تا تعیین تکلیف، در Wave 0 جدا نگه داشته شده‌اند.
2. `java_src/` حذف شود یا به‌عنوان مرجع تاریخی نگه داشته شود؟ (پیشنهاد roadmap: حذف از درخت فعال.)
3. آیا فشار push و republish سایت دانلود (`kayumars-download/`) همچنان ممنوع است؟ اسناد (`PROJECT_STATUS.md:56-58`) می‌گویند فقط commit مجاز است؛ این roadmap همان قاعده را فرض کرده است.
4. شرح دقیق P5/P6/P8 و backlog ‏B1–B12 کجاست؟ در `PHASE2.md:31-37` گفته شده روی Team task board است نه روی دیسک؛ بدون آن، Wave 1 فقط می‌تواند «بازیابی شرح» باشد.
5. کلید امضای release از کجا تأمین می‌شود و چه کسی مالک آن است؟ بدون این، Wave 4 شروع نمی‌شود.
6. آیا دستگاه arm64 ‏(API 31+) برای تست liquid glass/work profile در دسترس قرار می‌گیرد، یا ریسک «تست‌نشده» رسماً پذیرفته می‌شود؟
7. اولویت سفارشی‌سازی‌ها بعد از ادغام pendingها: accent و icon pack کافی است یا backup/restore و transition هم در همان wave می‌مانند؟ (در سند wave-3 صریحاً «needs user pick» آمده بود.)
8. پروژه وب ریشه (`src/`) و شبیه‌سازش هنوز زنده است یا باید منجمد/آرشیو شود؟ آخرین commit آن scaffold اولیه است و جدایی‌اش از محصول باید روشن بماند.

## ضمیمه — منابع شواهد

- تاریخچه: `git log --oneline --all`، `git log --stat`، `git branch -a`، `git status`، `git diff --stat` (خروجی‌های همین نشست).
- اسناد داخلی: `PROJECT_STATUS.md`، `PHASE2.md`، `README.md`، `kayumars/README.md`.
- پیکربندی build: `kayumars/app/build.gradle.kts`، `kayumars/gradle/libs.versions.toml`، `kayumars/settings.gradle.kts`، `kayumars/core/Cargo.toml`، `kayumars/.cargo/config.toml`، `kayumars/.github/workflows/ci.yml`، `package.json`.
- کد و manifest: `kayumars/app/src/main/AndroidManifest.xml`، `bridge/Core.kt`، `model/IosLayoutState.kt`، `MainActivity.kt`، بسته‌های `pkg/`، `notify/`، `service/`، `ui/` و `kayumars/core/src/` (به‌ویژه `lib.rs`، `classify.rs`، `ffi.rs`).
- artifact انتشار: `release/release-metadata.json`، `release/SHA256SUMS.txt`.

## وقایع (Event Log)

ثبت رویدادهای اجرایی نشست ۲۰۲۶-۱۲-۲۰ (به‌ترتیب وقوع):

1. **تحقیق ویژگی‌ها:** ساب‌ایجنت تحقیق، `research-launcher-features.md` را ساخت (کاتالوگ کامل فیچرهای لانچر مدرن + ماتریس رقبا + ضدفیچرها) و یافته‌ها در بخش «یافته‌های تحقیق ویژگی‌ها»ی همین roadmap ادغام شد.
2. **بازطراحی شکل آیکون:** سیلوئت سوپرالیپس تمام‌صفحه در `ui/Squircle.kt` با گوشه پیوسته iOS جایگزین شد (لبه صاف + گوشه سوپرالیپس `n=5` در باکس ۲۲.۵٪)؛ کش دیسک آیکون از `m2` به `m3` bump شد.
3. **برگرداندن Liquid Glass:** tint روشن خاکستری مشترک `argb(38,255,255,255)` + `enableEdgeHighlight` برگشت؛ مسیر سنگین SMART/chromatic حذف ماند (`BOX_BLUR`، امن برای x86_64). خطوط glass داخل توابع sheet ‏(pending قبلی) با همان tint نهایی در working tree باقی ماندند تا در commit گروه pending ثبت شوند.
4. **اصلاح تنظیم ردیف‌ها:** ارتفاع سلول از ارتفاع واقعی grid تقسیم بر `gridRows` محاسبه می‌شود، بالانس روی layout/resize اجرا می‌شود و سقف ۱۱۰dp حذف شد (علت قبلی: اجرای `post{}` قبل از layout + سقف).
5. **یکسان‌سازی چینش صفحات:** پدینگ وابسته به ردیف اشغال‌شده حذف شد؛ همه صفحات home از یک Y شروع می‌شوند (صفحه نیمه‌خالی دیگر جابه‌جا نیست). راستی‌آزمایی بصری روی BlueStacks: صفحات ۲ و ۳ هم‌تراز شدند.
6. **نصب روی BlueStacks:** مشخص شد دو پکیج روی امولاتور هست — `com.kayumars.launcher` (قدیمی، ۲۰۲۶-۱۱-۱۸) و `com.kayumars.launcher.debug` (نسخه جاری، با پسوند `.debug`). APK جاری روی پکیج debug نصب و اجرا شد؛ اجرای قبلی اشتباهاً نسخه قدیمی را باز کرده بود.
7. **Commitهای تک‌به‌تک (همین نشست، روی `main`):** `feat(icons)` سیلوئت، `fix(icons)` کش ‏m3، `feat(glass)` tint مشترک داک، `fix(grid)` سایز سلول بر اساس ردیف کاربر، `fix(grid)` هم‌ترازی صفحات. هر commit فقط hunkهای همان تغییر را دارد؛ pendingهای قبلی (accent/icon-pack/backup/layoutها/تست‌ها/وب) دست‌نخورده در working tree ماندند و ‏`rust/`+`tests/` ‏untracked ‏(۱۰۸MB) عمداً commit نشدند.
8. **محیط build:** JDK پیش‌فرض سیستم ۲۷ است و Gradle ‏8.10 آن را پارس نمی‌کند؛ build با JBR ‏۲۱ ‏PyCharm انجام شد و تسک‌های cargo به‌علت نبود `link.exe` (MSVC) exclude شدند. compile نهایی درخت سبز است.
