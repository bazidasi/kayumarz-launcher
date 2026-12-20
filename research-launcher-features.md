# تحقیق جامع ویژگی‌های لانچر مدرن اندروید — کیومرث (Kayumars)

> تاریخ: ۲۰۲۶-۱۲-۲۰ · مبنای تصمیم‌گیری موج بعدی و `roadmap.md`
> روش: خواندن مستقیم کد فعلی پروژه + مستندات رسمی Android (Agentهای وب‌سِرج در این محیط به علت خطای پرداخت 402 در دسترس نبود؛ منابع با `webfetch` مستقیم از developer.android.com و GitHub دریافت شدند — فهرست منابع در §۱۱).
> اصطلاحات فنی/API عمداً English و verbatim نگه داشته شده‌اند.

---

## ۰) جمع‌بندی اجرایی — هویت محصول را نکنید Nova

کیومرث امروز یک لانچر **کاملِ مینیمال iOS-style با هسته Rust** است، نه یک اسکلت. تمایز رقابتی واقعی آن:

| دارایی تمایز | شاهد در کد/مخزن |
|---|---|
| هسته Rust: جستجوی fuzzy صفر-هاب با Nucleo، رتبه‌بندی frequency×recency، طبقه‌بندی دسته‌ها (`classify.rs`) | `kayumars/core/src/{search,rank,index,classify}.rs`؛ Kotlin فقط glue |
| بودجه سخت‌گیرانه: APK ‎< 4MB‎، حافظه idle ‎< 50MB‎، Zero network permission | `README.md:12-20`؛ مانیفست فقط `QUERY_ALL_PACKAGES` + `EXPAND_STATUS_BAR` (`AndroidManifest.xml:4-5`) |
| فارسی/RTL درجه‌یک، ظاهر iOS (Squircle 22.5%، jiggle، frosted glass) + Material 3 tokens | `values-fa/strings.xml`؛ `Squircle.kt`؛ `BlurGate.kt` |
| پرفورمنس اندازه‌گیری‌شده با Macrobenchmark + `perf-gate.sh` | `benchmark/`، `scripts/compile_apk.py` |

**نتیجه استراتژیک:** هر فیچری که نیازمند `INTERNET`، سرویس دائمی، Analytics یا UI سنگین باشد، مستقیماً هویت «Fast by doing less» را می‌شکند و باید رد شود (§۹ Anti-features) مگر اینکه با استدلال قوی ثابت شود core است. شکاف‌های واقعی کیومرث نسبت به رقبا در §۲ و §۳ آمده؛ اولویت‌بندی نهایی در §۱۰ است.

**محدودیت‌های سخت اجرایی که roadmap باید بداند (از `PROJECT_STATUS.md`):**

- دستگاه تست فقط BlueStacks API 28 x86_64 است؛ مسیرهای API 31+/33+ (Dynamic Color، AGSL lens، RenderEffect در سطح بالا) روی آن **قابل تأیید نیستند**. هر فیچر API31+ باید روی گوشی واقعی arm64 تست شود یا صریحاً «unverified» علامت بخورد.
- Release هنوز با **debug keystore** امضا می‌شود — blocker توزیع/انتشار (نه تحقیق، ولی roadmap باید Wave0 بگذارد).
- `MainActivity.kt` ‏۳۱۶۰ خط است؛ هر موج UI بزرگ روی این مونolith ریسک رگرسیون دارد. طراحی باید قبل از کد با کاربر تأیید شود (قانون ایستاده پروژه).
- درخت موازی `java_src/` (نسخه Java قدیمی) در `sourceSets` بیلد نیست — کد مرده/گمراه‌کننده؛ در roadmap تمیزکاری‌اش یک تسک hygiene جدا شود، نه وسط فیچر.

---

## ۱) وضعیت موجود کیومرث (Truth-in-code) — چه چیزی واقعاً هست

| حوزه | وضعیت فعلی (با ارجاع) |
|---|---|
| **استک** | Kotlin + View/XML ‏(AppCompat+ViewBinding)، **نه Compose**؛ `minSdk=26`، `targetSdk/compileSdk=35`، NDK 27، 16KB page size (`-z,max-page-size=16384`)؛ وابستگی‌ها: RecyclerView، palette، dynamicanimation، profileinstaller، LiquidGlass v2.0.11 (`kayumars/app/build.gradle.kts`) |
| **صفحه خانه** | Pager چندصفحه‌ای `[Today (-1)] \| [Home 0..N] \| [Library (+1)]`، گرید ‎4–6‎ ستون × ‎4–7‎ ردیف، Dock ‎4–6‎ اسلات + toggle پس‌زمینه، page dots ‏٥dp، افزودن/حذف صفحه خالی، parallax والپیپر ‎0.5×‎ (لایه آینه‌ای `wallpaper_layer`)، dim ‎0–40%‎ و blur ‎0–16dp‎ والپیپر |
| **ویرایش/چیدمان** | Edit/Jiggle mode ‏‎-1.5°↔+1.5°‎ با stagger، حذف با badge ‏‎-‎، صفحه افزودن/حذف، دکمه Done؛ جای‌گذاری خودکار اپ تازه‌نصب‌شده؛ drag-to-dock/folder (hover ‎150ms‎، حل شدن خودکار پوشه تک‌اپه) |
| **پوشه‌ها** | پیش‌نمایش ‎3×3‎، بازشدن zoom-morph ‏`FOLDER_SPRING`‏، گرید داخلی ‎3‎ ستونه صفحه‌بندی‌شده، rename درون‌خطی، کشیدن بیرون، انحلال در ‎1‎ اپ |
| **App Library (Drawer)** | ‎۲‎ ستون × ‎۶‎ دسته (طبقه‌بندی Rust شش‌تایی بر اساس `ApplicationInfo.category` + keyword، `core/src/classify.rs`)، modal هر دسته، جستجوی داخل کتابخانه، نوار الفبا؛ مرتب‌سازی A-Z (`librarySort` pref) |
| **مخفی‌کردن اپ** | `hiddenLibraryPkgs` در `IosLayoutState.kt:43` + ردیف Restore در تنظیمات — **بدون PIN/biometric**، فقط مخفی از Library |
| **Spotlight/Search** | جستجوی fuzzy با Nucleo ‏(‎<1.2ms‎ برای ~۲۳۰ اپ)؛ Top Hit، گرید/ردیف نتایج، پیشنهادهای هوشمند با کوئری خالی ‏`4×2`‏، ورود به تنظیمات سیستم (لیست ثابت ۶تایی در `initSystemSettingsList()`)؛ رتبه‌بندی frequency×recency تاریخچه (`history.rs` ring buffer) |
| **میانبرها** | منوی long-press: تا ‎۴‎ میانبر پویا با `LauncherApps.ShortcutQuery` (`AppMetadataHelper.kt:54`) + App Info/Share/Uninstall/Remove/Edit (`menu_context.xml`) |
| **ویجت‌ها** | `AppWidgetHost` واقعی: picker بلور، افزودن به Today یا Home slot، bind با `bindAppWidgetIdIfAllowed`، ‏createView` (`MainActivity.kt:2076,2242`)، resize سه‌سایزه S/M/L از منوی контекستی (نه drag-handle)، کارت‌های داخلی Clock/Suggestions/Status |
| **اعلان‌ها** | `KayumarsNotificationListenerService` → شمارش badge قرمز ‏`99+`‏، mute per-app، نقطه آبی اپ جدید؛ فقط شمارش در حافظه (محتوای نوتیف خوانده نمی‌شود) |
| **ژست‌ها** | Swipe-down → Spotlight، pinch-in → نمای کلی صفحات (`ScaleGestureDetector`)، double-tap روی فضای خالی → قفل صفحه با `AccessibilityService.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)` ‏(API28+، `KayumarsLockService.kt:55`)؛ موتور ژست Rust ‏(`core/src/gesture_engine/`) و enumها در `bridge/Core.kt:41` هست ولی UI فقط ۳ toggle دارد |
| **شخصی‌سازی آیکون** | Icon pack سبک ADW/Nova ‏(`IconPackResolver.kt` — خواندن `appfilter.xml` از asset یا raw)؛ شکل: Squircle/Circle/RoundedSquare/System؛ سایز آیکون ‎48–72dp‎، لیبل ‎10–16sp‎، نمایش/عدم نمایش لیبل |
| **تم/رنگ** | System/Light/Dark/AMOLED؛ accent با override دستی از پالت ثابت (`accentColor()‎` در `MainActivity.kt:2589`, fallback ‏`system_blue`) — **Dynamic Color واقعی نیست**: ‏`sampleWallpaperAccent()`‏ ‏(`AppMetadataHelper.kt:127`) تعریف شده ولی هیچ‌جا صدا زده نمی‌شود (کد مرده) |
| **Work Profile** | ایندکس و لانچ از طریق `LauncherApps` ‏+ badge کیف‌کاری ‎14dp‎ ‏(`AppIndexer.kt`، Wave2/B11) — مسیر روی دستگاه تست fixture نداشت، **تست‌نشده روی دستگاه واقعی** |
| **Backup/Restore** | Export/Import با SAF ‏(`ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT`)، JSON ‏`version:1`‏ شامل رشته layout + زیرمجموعه prefs ‏(`MainActivity.kt:2692-2740`)؛ بدون cloud، بدون پیش‌نمایش قبل از import |
| **نقش Home** | درخواست `RoleManager.ROLE_HOME` ‏(`MainActivity.kt:2886`) + ردیف تنظیمات سیستم |
| **دسترسی‌پذیری/حرکت** | احترام به `ANIMATOR_DURATION_SCALE` و reduced-motion toggle، TalkBack content-description، ‏touch target ≥48dp‎، focus scoping در overlayها، گیت blur برای low-RAM/Battery-Saver (`BlurGate.kt`) |
| **قابلیت اطمینان** | `CrashReporter.kt`‏ محلی، reseed چیدمان خالی، graceful fallback به classifier کاتلین هنگام نبود Rust ‏(`Core.init`‏ ماژول UnsatisfiedLinkError را می‌بلعد) |

## ۲) ماتریس رقبا (۲۰۲۵–۲۰۲۶) — کاربر امروز چه انتظاری دارد

| لانچر | DNA | فیچرهای امضادار که کاربر از «لانچر خوب» انتظار دارد |
|---|---|---|
| **Pixel Launcher** | استاندارد سیستم | At a Glance (ساعت/تاریخ/تقویم/هوا)، جستجوی سراسری (اپ+مخاطب+وب)، notification dots، Smart Lock/routineها، Predictive Back، themed icons |
| **Nova Launcher** | پادشاه customization | ‏backup/restore، import از لانچر دیگر، icon pack کامل، gesture per-action روی آیکون و صفحه، ‏folder drawer-style، انتظار چند ساله کاربر برای هر toggle |
| **Microsoft Launcher** | بهره‌وری | feed شخصی (تقویم/کارها/نوتیف)، ‏dock با میانبر، یکپارچگی تقویم/Outlook، هم‌گام‌سازی موبایل↔PC |
| **Smart Launcher** | خودکار/مینیمال | دسته‌بندی خودکار، ‏Smart Search، صفحات دسته‌ای، مدیریت هوشمند اعلان |
| **Lawnchair 16** ‏(متن‌باز، Launcher3-based — README رسمی روی GitHub) | Pixel + آزادی | M3 Expressive theming هم‌گام با والپیپر، پشتیبانی At a Glance/Smartspacer، جستجوی سراسری اپ/مخاطب/وب، icon pack و فونت سفارشی، ‏QuickSwitch (نیازمند root — خارج از مدل ما)؛ نسخه Play محدودتر از GitHub است (قید پالیسی گوگل) |
| **Niagara Launcher** | تک‌دست/مینیمال افراطی | لیست الفبایی یک‌صفحه‌ای، gesture-driven، ‏Anywhere-popups، یادآور نوتیف (snooze) |
| **One UI Home** | اکوسیستم سامسونگ | ‏Good Lock، routineها، folderهای رنگی، ‏transparency آیکون/ویجت |

**شکاف کلیدی کیومرث نسبت به این جمع:**
جستجو فقط اپ+۶ تنظیمات سیستمی است (مخاطب/وب/فایل نیست)؛ ویجت‌ها resize درگ‌دار و configure کامل ندارند؛ ژست‌ها قابل برنامه‌ریزی per-action نیستند (با وجود موتور Rust آماده)؛ Dynamic/themed icons واقعی نیست؛ folder داخل Library به شکل پوشه دستی کاربر نیست (فقط دسته خودکار Rust)؛ اعلان فقط شمارش است (dot/snooze نیست)؛ هیچ onboarding/first-run، لاک چیدمان، یا قفل اپ با PIN نیست؛ backup هست ولی نه مهاجرت از Nova/Pixel و نه preview/merge.

---

## ۳) قیدها و تغییرات پلتفرم (Android 13→16) که مستقیم روی لانچر اثر می‌گذارند

| تغییر پلتفرم | اثر برای کیومرث | API/Permission |
|---|---|---|
| **Predictive Back اجباری در API36:** برای ‏`targetSdk≥36` روی Android 16+ انیمیشن‌های system ‏(back-to-home/cross-task) پیش‌فرض فعال و `onBackPressed`/`KEYCODE_BACK` دیگر dispatch نمی‌شوند؛ opt-out با `enableOnBackInvokedCallback=false` فقط موقت است (منبع رسمی §۱۱) | کیومرث الان `onBackPressed()`‏ اووررایت می‌کند ‏(`MainActivity.kt:343`) + `BackInvokedMotion.kt` نیمه‌کاره دارد — مهاجرت باید در roadmap باشد قبل از target36 | `OnBackInvokedCallback/Dispatcher` (API33+)، `android:enableOnBackInvokedCallback` — **موجود در مانیفست** |
| **Edge-to-edge اجباری API35، حذف opt-out در API36** | الان target35 است پس همین حالا باید insets کامل باشد (تا حدی با ‏`setupWindowInsets`‏ انجام شده)؛ هدف 36 آسان‌تر می‌شود اگر زودتر درست شود | `WindowInsets`، ‏`WindowCompat.setDecorFitsSystemWindows` |
| **Adaptive layouts در API36:** روی ‏`sw600dp+`‏ محدودیت orientation/resize/aspect نادیده گرفته می‌شود | مستقیماً Wave UI ‏‎#10‎‏ تأییدشده پروژه (size classهای ‎<600/600–840/≥840‎) — با هدف 36 بدون کار اضافه ممکن نیست | `WindowMetrics`، ‏`configChanges` |
| **Themed Icons ‏(Android 13+):** لایه monochrome آیکون‌های adaptive با tint سیستم | کیومرث فقط `AdaptiveIconDrawable` را دو لایه رسم می‌کند (fg/bg)؛ لایه سوم monochrome را نمی‌خواند → در موبایل‌های جدید آیکون‌ها «ناقص» دیده می‌شوند | `AdaptiveIconDrawable.getMonochrome()` ‏(API33+) |
| **Dynamic Color (M3):** رنگ‌های سیستم از والپیپر (‏`dynamicLightColorScheme`‏ معادل View: ‏`@android:color/system_*`‏ در API31+) | جایگزین درست accent دستی؛ تابع مرده `sampleWallpaperAccent` راه میانبر نیست | API31+: ‏`android.R.color.system_*`‏؛ زیر آن Palette روی bitmap والپیپر آینه‌ای موجود |
| **Per-app language ‏(Android 13+):** زبان جدا برای هر اپ | برای کاربر فارسی/انگلیسی دوزبانه ارزشمند؛ با `values-fa` موجود کم‌هزینه است | API33+: `LocaleManager`‏؛ زیر آن AppCompat `AppCompatDelegate.setApplicationLocales` |
| **Notification permission ‏(Android 13+):** ‏`POST_NOTIFICATIONS` runtime | خود لانچر برای badge به NotificationListener نیاز دارد نه این permission؛ ولی اگر روزی نوتیف داخلی خواست باید runtime بخواهد | `POST_NOTIFICATIONS` |
| **Package visibility:** ‏`QUERY_ALL_PACKAGES` برای لانچر توجیه دارد ولی Play برایش Declaration می‌خواهد | **ریسک پالیسی فروشگاه:** باید در Play Console با core-function (home) توجیه شود؛ در Storeهای ایرانی (کافه‌بازار/مایکت) هم دقت شود | `QUERY_ALL_PACKAGES` (موجود) |
| **نقش HOME:** ‏`RoleManager.ROLE_HOME`‏ + `isRoleHeld` | مسیر درست فعلی است (نه صرفاً intent-filter)؛ onboarding باید همین را trigger کند | API29+ (`RoleManager`) |
| **AppWidgetHost:** ‏RemoteViews فقط touch+vertical-swipe؛ configuration activity اختیاری؛ resize با drag-handle | picker کیومرث configure را launch نمی‌کند و resize فقط از منوست — زیر سطح انتظار پلتفرم | `AppWidgetHost`، ‏`AppWidgetManager.ACTION_APPWIDGET_CONFIGURE`، ‏`bindAppWidgetIdIfAllowed` |
| **AccessibilityService:** قفل صفحه فعلی (`GLOBAL_ACTION_LOCK_SCREEN`) یک global action مشروع است، ولی Play برای Accessibility API سخت‌گیر است (باید در Data Safety/توضیحات توجیه شود) | گسترش سرویس به هر کار دیگری (ژست سراسری، اتوماسیون) = ریسک حذف از Play + بی‌اعتمادی کاربر؛ **در خط قرمز بماند** | `BIND_ACCESSIBILITY_SERVICE` (موجود، اختیاری) |
| **Background start restrictions ‏(API29→15 سخت‌تر):** لانچ از پس‌زمینه تقریباً مرده | ژست/میانبرها باید از foreground لانچر اجرا شوند (الان همین‌طور است) — فیچر «لانچ اپ از نوتیف/ویجت پس‌زمینه» نسازید | — |
| **Photo Picker ‏(API33+) به جای `READ_MEDIA_*`:** دسترسی گزینشی | اگر روزی wallpaper داخلی یا اسکرین‌شات در جستجو اضافه شد، با photo picker بدون permission اضافه | Photo Picker API |
| **16KB page size (Android 15+):** ‏`.so` راست باید align ‎0x4000‎ داشته باشد | الان رعایت شده (پروژه چک می‌کند) — هر تغییر Rust باید همین gate را رد کند | linker flag |

**قاعده کلی:** کیومرث از نظر پلتفرم جلوتر از میانگین است (target35، predictive-back flag روشن، 16KB آماده). بدهی اصلی: target36 (Predictive Back migrate + edge-to-edge نهای) و تست روی API واقعی ۳۳+.

---

## ۴) کاتالوگ کامل فیچرها — خانه، دراور، جستجو

### ۴.۱ هسته صفحه خانه

| فیچر | چیست / چرا کاربر انتظار دارد | سختی | API/Permission | وضعیت کیومرث / گپ | اولویت |
|---|---|---|---|---|---|
| صفحات متعدد + page dots + افزودن/حذف صفحه | پایه هر لانچر | S | — | **دارد** (dots، add/remove) | — |
| گرید قابل تنظیم ‎4–6×4–7‎، Dock ‎4–6‎ | انتظار Nova/Pixel | S | — | **دارد** | — |
| پوشه: ساخت با drag-hover، rename، ungroup | Nova کلاسیک | M | — | **دارد** ‎(150ms hover، rename، انحلال تک‌اپ) | — |
| **Layout Lock** (قفل چیدمان، جلوگیری از drag تصادفی) | کاربرهای واقعی مدام آیکون جابه‌جا می‌کنند | S | — | **نیست** — jiggle mode هست ولی lock toggle مجزا نیست | **MUST** |
| **پاسخ‌گوئی landscape / تبلت / foldable** ‏(size class) | Wave UI ‎#10‎ تأییدشده؛ پیش‌نیاز target36 | L | `WindowMetrics` | **بدهی اصلی** | **MUST** |
| Parallax والپیپر + dim/blur اسکرول | حس premium، الان با لایه آینه‌ای هست | S | — | **دارد** تُنظیم scroll هم هست | — |
| نمای کلی صفحات با pinch | استاندارد iOS/Pixel | S | — | **دارد** | — |
| جابه‌جایی صفحه با drag اپ به لبه صفحه | انتظار ضمنی drag & drop | M | — | نامشخص/نیازمند تأیید روی دستگاه | SHOULD |
| **Folder به‌صورت Drawer-Style** (پوشه بزرگ تمام‌صفحه یا لیستی) | Nova: folder می‌تواند grid یا list باشد | M | — | فقط modal گرید ۳ستونه دارد | SHOULD |
| چند پروفایل/هم‌گام چیدمان بین گوشی و تبلت | Niche امروز | L | نیازمند حساب/شبکه — با zero-network ناسازگار | نیست | NICE (رد شبکه‌ای‌اش) |

### ۴.۲ App Drawer / Library

| فیچر | چیست/چرا | سختی | API | وضعیت | اولویت |
|---|---|---|---|---|---|
| لیست الفبایی + نوار حرف (letter strip) | دسترسی سریع در ‎۲۰۰+‎ اپ — **دارد** (الفبا در Library) | S | — | دارد | — |
| دسته‌بندی خودکار | امضای Smart Launcher؛ کیومرث با Rust classify دارد ‏(۶ دسته) | M | `ApplicationInfo.category` | **دارد** | — |
| **دسته‌بندی دستی کاربر** (folder در دراور، drag اپ بین دسته‌ها، rename دسته) | Nova/Google Play folders؛ کاربر دسته‌ها را مال خود می‌داند | M | — | فقط دسته خودکار؛ ویرایش دستی نیست | **MUST** |
| **مرتب‌سازی: A-Z / اخیر (recency) / پرکاربرد (frequency)** | سه حالت استاندارد؛ زیرساخت Rust (`history.rs`) آماده است | S | — | A-Z دارد؛ recency/frequency در Library نیست | **MUST** |
| Recent Apps ردیف بالای دراور | Pixel/Nova | S | UsageStats یا تاریخچه خودمان | پیشنهادهای Spotlight هست، ردیف recents در Library نیست | SHOULD |
| نشان «آپدیت در دسترس» روی آیکون | از PackageManager versionCode؟ بدون شبکه از Play نمی‌شود فهمید | M | — | نیست (و با zero-network فقط از روی version داخلی ممکن نیست) | NICE — فقط اگر از خود PackageManager قابل فهم شود |
| **Hide apps + Restore** | حریم خصوصی/تمیزی | S | — | **دارد** (`hiddenLibraryPkgs`) | — |
| **قفل اپ مخفی با PIN/Biometric** (Vault واقعی) | Nova App Lock؛ Samsung Secure Folder | M | `BiometricPrompt` (AndroidX Biometric)؛ هش PIN با PBKDF2/AndroidKeyStore | فقط hide ساده، **بدون قفل** | SHOULD (MUST اگر محصول child/privacy را هدف بگیرد) |
| Uninstall/Disable/App Info از منوی دراور | دارد (از منوی لانگ‌پرس) | S | `ACTION_DELETE`/`ACTION_APPLICATION_DETAILS_SETTINGS` | دارد | — |
| جستجو داخل دراور (filter زنده) | دارد (همان Spotlight) | S | — | دارد | — |

### ۴.۳ جستجوی سراسری (Universal Search)

| فیچر | چیست/چرا | سختی | API/Permission | وضعیت | اولویت |
|---|---|---|---|---|---|
| جستجوی fuzzy اپ (Nucleo) + رتبه frequency×recency | امضای کیومرث | — | هسته Rust | **دارد، بهترین بخش محصول** | — |
| **جستجوی مخاطبین** + تماس/پیام مستقیم از نتیجه | Pixel/Lawnchair استاندارد — کاربر انتظار دارد | M | `READ_CONTACTS` (اختیاری، runtime، گروه Contacts) | **نیست** | **MUST** (با opt-in مجزا؛ پیش‌فرض خاموش) |
| **جستجوی تنظیمات سیستم عمیق** (همه ‏SettingItemها نه فقط ‎۶‎ تای دستی) | ‏`Settings.ACTION_*`‏ زیاد است و keyword جستجو در نام/توضیح کاربردی است | S-M | — | لیست ثابت ۶تایی (`MainActivity.kt:460`) | **MUST** |
| **جستجوی وب** با واگذاری به مرورگر پیش‌فرض ‏(`ACTION_WEB_SEARCH`/`VIEW` با کوئری) | بدون `INTERNET` ممکن است — مرورگر شبکه را می‌آورد | S | — | نیست | **MUST** (ارزان و بدون نقض zero-network) |
| جستجوی فایل/اسکرین‌شات اخیر | Pixel/One UI؛ نیازمند دسترسی رسانه | M | Photo Picker / `READ_MEDIA_*` (نه Storage قدیم) | نیست | SHOULD |
| **میانبرها داخل نتایج جستجو** (shortcut اپ در ردیف نتیجه) | Nova/Launcher3 | M | `LauncherApps.ShortcutQuery` | منوی لانگ‌پرس دارد؛ داخل Spotlight نیست | SHOULD |
| **پین‌کردن میانبر روی Home از Spotlight** | میانبر به‌صورت آیتم مستقل روی صفحه | M | `ShortcutManager.requestPinShortcut` (API26+) | نیست | SHOULD |
| Recent searches (تاریخچه کوئری متنی) | ‏history اجرا جدا از history تایپ است | S | prefs/Rust | فقط history اجرا (`history.rs`) | NICE |
| AppSearch پلتفرمی (AppSearchSession) | برای ایندکس سیستمِ آماده؛ در عمل برای لانچر یک‌منبعه (اپ‌ها) زیاده‌روی است | L | ‏`androidx.appsearch` | نیاز نیست — Nucleo خودمان سریع‌تر است | **رد** (§۹) |

---

## ۵) شخصی‌سازی: آیکون، تم، والپیپر، ویجت

| فیچر | چیست/چرا | سختی | API | وضعیت | اولویت |
|---|---|---|---|---|---|
| Icon pack ‏(ADW/Nova `appfilter.xml`) | اکوسیستم هزاران پک | M | `org.adw.launcher.THEMES` | **دارد** (`IconPackResolver`) — picker UI و fallback ناقص‌اپ باید polished شود | MUST (پولیش) |
| **Themed icons (monochrome)** | Android 13+: آیکون تک‌رنگ هماهنگ با والپیپر؛ در موبایل ۲۰۲۴ به بعد جزو انتظار پیش‌فرض است | M | `AdaptiveIconDrawable.getMonochrome()` ‏API33+ | **نیست** (فقط fg/bg) | **MUST** |
| **Dynamic Color (Material You)** از والپیپر/سیستم | جایگزین accent دستی؛ ‏`system_*`‏ رنگ‌های سیستم API31+ یا Palette روی والپیپر آینه‌ای | S-M | API31+ | تابع مرده هست، مصرف **نیست**؛ fallback الان ‏`system_blue`‏ ثابت است | **MUST** |
| شکل آیکون (Squircle/Circle/…/System) + سایز آیکون/لیبل | دارد کامل | S | — | دارد | — |
| **ویرایش آیکون per-app** (تعویض دستی یک اپ با drawable پک/سیستم) | Nova power-user | M | — | نیست | SHOULD |
| فونت آیکون/لیبل (فونت سفارشی) | Lawnchair دارد؛ در فارسی فونت وزیر/شبنم ارزش واقعی دارد | M | ‏`Typeface`‏ از asset/font resource | فونت سیستم ثابت | SHOULD (فونت فارسی bundled) |
| **منوی انتخاب والپیپر داخلی** (presetهای آفلاین bundled + انتخاب از گالری با Photo Picker و setWallpaper) | کاربر انتظار «تغییر والپیپر داخل لانچر» دارد (Pixel/Nova) | M | `WallpaperManager.setBitmap` (نیازمند role home؟ در عمل مجاز با ‏`SET_WALLPAPER`) | والپیپر فقط آینه می‌شود، setter نیست | SHOULD |
| والپیپر روزانه/ویدیویی | نیازمند شبکه/کدک — با هویت محصول ناسازگار و سنگین | L | `INTERNET` | نیست | **رد/ NICE فقط preset آفلاین** |
| تم کامل (color scheme آماده: ‎۲–۳‎ تم نام‌دار) | فراتر از accent تکی | M | — | فقط accent+dark/light | NICE |
| **ویجت: picker با جستجو + preview** | picker امروز لیست ساده است؛ انتظار: سرچ و تصویر پیش‌نمایش | M | `AppWidgetManager.getInstalledProviders` | picker هست، **بدون سرچ/preview** | **MUST** |
| **ویجت: configure activity** هنگام افزودن | ویجت‌های ایمیل/گالری بدون configure بی‌فایده‌اند | S | `ACTION_APPWIDGET_CONFIGURE` | چک نشده/احتمالاً launch نمی‌شود | **MUST** |
| **ویجت: drag-resize با handle** | استاندارد پلتفرم از Android 12 | L | `AppWidgetHostView.updateAppWidgetSize` + resize mode | فقط S/M/L از منو | **MUST** (M-L، ریسک مونolith) |
| **ویجت: حذف با تأیید + برگرداندن (undo snackbar)** | کاربر انتظار undo دارد | S | `deleteAppWidgetId` | حذف مستقیم ‏(نیاز به بررسی رفتار فعلی) | SHOULD |
| ویجت‌های داخلی: ساعت/تاریخ، باتری، وضعیت آفلاین | At a Glance حداقلی آفلاین | S | `BatteryManager` sticky intent، ساعت سیستم | Clock/Suggestions/Status دارد | SHOULD (باتری را اضافه کنید) |
| **At a Glance واقعی آفلاین** (تقویم امروز + رویداد بعدی + آلارم بعدی) | امضای Pixel؛ نسخه آفلاین از داده سیستم ممکن است | M | `READ_CALENDAR` (اختیاری)؛ آلارم بعدی از `AlarmManager`؟ در عمل از اپ ساعت قابل خواندن نیست — فقط تقویم/ساعت/باتری مطمئن | Today page هست ولی داده تقویم ندارد | SHOULD |

---

## ۶) ژست‌ها، تعامل، حرکت

| فیچر | چیست/چرا | سختی | API | وضعیت | اولویت |
|---|---|---|---|---|---|
| Swipe-down → Spotlight، pinch → overview، double-tap → lock | دارد هر سه | S | — | دارد | — |
| **انتخاب عمل برای ژست صفحه** (swipe up/down، double-tap، pinch-in/out، دو انگشت) از لیست: Spotlight / Library / Notifications shade / Lock / Torch / App مشخص / Shortcut مشخص | Nova signature؛ موتور Rust ‏(`gesture_engine/`) از قبل enum و recognizer دارد ولی **در UI واقعی فقط ۳ تاگل است** — بزرگ‌ترین «دارایی خوابیده» محصول | M-L | ‏`EXPAND_STATUS_BAR`‏ (موجود!) برای shade؛ قفل اسکرین فقط با Accessibility (موجود)؛ Torch نیازمند دوربین/‏`CameraManager.setTorchMode`‏ (بدون permission دوربین) | engine هست، **assignment UI نیست** | **MUST** |
| **ژست per-icon** (swipe روی آیکون → میانبر همان اپ) | Nova؛ کد Java قدیمی ‏(`HybridGestureRecognizer`) این را طراحی کرده بود ولی در Kotlin فعلی نیست | L | `LauncherApps` shortcut | نیست در مسیر Kotlin | SHOULD |
| Swipe-up از پایین صفحه → Library/Drawer | حرکت استاندارد اندروید (Pixel) | S | — | احتمالاً با سیستم gesture navigation تداخل دارد — نیازمند edge detection دقیق | SHOULD (با احتیاط تداخل با gesture nav سیستم) |
| تلاش لرزشی (haptics) روی open/drop/long-press | حس premium iOS-like؛ کیومرث spring دارد ولی haptic تعریف‌شده ندارد | S | `View.performHapticFeedback` / Vibrator (‎API31+ VibrationEffect texture‎) | نیست | **MUST** (ارزان، اثر بزرگ) |
| **احترام به Reduced Motion + Animation Scale سیستم** | دارد جزئی (`ANIMATOR_DURATION_SCALE`) و toggle دستی، ولی باید ‏`Settings.Global.ANIMATOR_DURATION_SCALE==0`‏ را همه جا یکسان اعمال کند | S | — | نیمه‌دارد | **MUST** |
| صفحه ترنزیشن (Spring موجود؛ Fade/Zoom/Stack اضافه) | ‏`pageTransition`‏ pref هست («spring») | S | — | فقط spring | NICE |
| انیمیشن predictive back به خانه (back-to-home preview) | API36 پیش‌فرض سیستم؛ روی ورژن پایین با ‏`OnBackInvokedCallback`‏ دستی | M | API33+ callback | `BackInvokedMotion.kt` نیمه‌کاره؛ `onBackPressed` قدیمی هنوز هست | **MUST** (همراه target36) |
| Shake → جستجو | gimmick، حس تصادفی، باتری | S | سنسور شتاب | نیست | **رد** |

## ۷) اعلان‌ها، بهره‌وری، یکپارچگی پلتفرم

| فیچر | چیست/چرا | سختی | API/Permission | وضعیت | اولویت |
|---|---|---|---|---|---|
| Badge شمارشی ‎99+‎ + mute per-app + نقطه اپ جدید | دارد کامل‌تر از خیلی رقبا | S | `NotificationListenerService` | دارد | — |
| **Dot style** (نقطه بدون عدد) به‌عنوان گزینه | Pixel notification dots؛ بعضی کاربر عدد نمی‌خواهند | S | همان listener | فقط عدد+نقطه جدید جدا | **MUST** (کوچک) |
| **Snooze اعلان** روی آیکون (به‌تعویق با زمان‌بندی) | Niagara/Microsoft؛ نیازمند نگه‌داری زمان‌بندی و زنگ یادآور | M-L | `AlarmManager` (تضمین‌شده؟ بدون `SCHEDULE_EXACT_ALARM` فقط approximate) + نگهداری state | نیست | SHOULD |
| بازکردن shade با tap روی badge / swipe اعلان | میانبر رایج | S | `EXPAND_STATUS_BAR` (موجود) | نیست | SHOULD |
| **وضعیت باتری/شارژ در Today** و One-tap toggles ‏(Wi-Fi/Bluetooth/DND …) | ‏toggle نیازمند `WRITE_SETTINGS`/`BLUETOOTH_CONNECT` و سیاست Play سخت است — فقط میانبر به تنظیماتش امن است | S (میانبر) / L (toggle واقعی) | میانبر: intent؛ toggle واقعی: permissionهای سنگین | نیست | SHOULD به شکل **میانبر تنظیمات**، نه toggle واقعی |
| Routine/زمان‌بندی (مثلاً ساعت ‎۲۱‎ قفل/خانه) | Microsoft/Samsung Routines | L | `AlarmManager`+اجرای پس‌زمینه (با محدودیت‌های API31+) | نیست | NICE (ریسک باتری/مجوز بالا) |
| تقویم در Today (رویدادهای امروز/فردا) | از بخش ۵ تکرار — At a Glance آفلاین | M | `READ_CALENDAR` اختیاری | نیست | SHOULD |
| کلیپ‌بورد: نمایش/پین آیتم اخیر از Spotlight | بهره‌وری واقعی؛ حساس از نظر حریم خصوصی | M | `ClipboardManager` (خواندن پس‌زمینه از API29 محدود به foreground/input method) | نیست | NICE (محدودیت پلتفرم بزرگ) |
| **Dual/cloned apps** (تشخیص اپ کپی‌شده و نمایش جدا) | بازار ایران/چین (دو واتساپ) پرتقاضا | M | ‏`LauncherApps`‏ پروفایل‌های clone (در بعضی OEM) — روی AOSP استاندارد فقط work profile رسمی هست | work profile دارد؛ clone OEM-محور نیست | SHOULD (فقط اگر از روی `LauncherApps.getProfiles` بیاید، نه هک OEM) |
| اسکرین‌شات‌ها/فایل‌های اخیر در Spotlight | Pixel ردیف ‏Recent‏ | M | MediaStore cursor + photo permission | نیست | NICE |
| Sharing/Slices | Slice عملاً deprecated به سمت Widget/App Actions است | L | ‏`androidx.slice`‏ (deprecated) | نیست | **رد** |
| **Intent shortcuts از اپ‌های دیگر روی Home** (`INSTALL_SHORTCUT` قدیمی/`requestPinShortcut`) | استاندارد | M | `ShortcutManager` | فقط میانبر داخلی لانگ‌پرس هست | SHOULD |

## ۸) دسترس‌پذیری، حریم خصوصی/امنیت، پرفورمنس/باتری

| فیچر | چیست/چرا | سختی | API | وضعیت | اولویت |
|---|---|---|---|---|---|
| TalkBack: label روی همه کنترل‌ها، focus ordering در overlay | دارد جزئی (`contentDescription`ها، focus scoping)؛ نیازمند audit کامل صفحات جدید | M | ‏accessibility delegateها | نیمه | **MUST** (در هر ویو جدید اجباری) |
| **فونت بزرگ / fontScale سیستم** | لیبل‌های ‎10–16sp‎ ثابت با fontScale سیستم تداخل می‌کنند (برش/overflow) | S | `fontScale` از Resources | سایز دستی هست، fontScale سیستم لحاظ نشده | **MUST** |
| کنتراست بالا / تم پرکنتراست برای والپیپر شلوغ | dim/blur والپیپر دارد | S | — | نسبتاً پوشش داده با dim/blur | SHOULD |
| **Switch Access / D-pad navigation** (قابل فوکوس بودن همه اکشن‌ها) | نیازمند قانونی دسترس‌پذیری در بعضی بازارها | M | focusability | نامشخص | NICE |
| **حریم خصوصی: صفر شبکه، صفر Analytics، داده فقط روی دستگاه** | هویت محصول؛ در Play Data Safety باید همین ادعا شود | — | — | **دارد** (manifest بدون INTERNET) | حفظ شود — خط قرمز |
| **Vault PIN/Biometric فقط برای اپ‌های مخفی** | از §۴.۲؛ هش امن و قفل بعد از timeout | M | BiometricPrompt + AndroidKeyStore | نیست | SHOULD |
| **Kid/Guest mode** (سطح محدودشده برای کودک) | niche سنگین، نیازمند قفل اپ واقعی | L | ‏DevicePolicy؟ بدون owner محدود | نیست | **رد** (خارج از مقیاس تیم تک‌نفره) |
| Permissions حداقلی + rationale داخل اپ قبل از intent سیستم | هر permission اختیاری (Contacts/Calendar/Biometric) باید explainer فارسی قبل از intent داشته باشد — الگوی موجود برای Notification (`showNotificationExplainerDialog`) | S | — | برای Listener هست، برای بقیه بعداً | **MUST** (الگو را تعمیم دهید) |
| Cold start ‎<200ms‎، idle RAM ‎<50MB‎، scroll jank ‎<1%‎ | بودجه موجود و gate ‏`perf-gate.sh`‏ | — | Macrobenchmark | **دارد** (اعداد README؛ روی BlueStacks ‎۳–۴.۶s‎ با ‎۲۳۰‎ اپ به علت شبیه‌سازی — با گوشی واقعی بازبینی لازم) | حفظ + Baseline Profile ‏(profileinstaller موجود) |
| **Widget update throttling** (توقف host در پس‌زمینه) | ‏`startListening/stopListening`‏ در ‏onStart/onStop‏ — دارد | S | `AppWidgetHost` | دارد | — |
| **Battery Saver / low-RAM fallback** برای blur و glass | ‏`BlurGate` دارد (API31+ RenderEffect، غیرفعال در low-RAM) | S | `PowerManager.isPowerSaveMode` | دارد | — |
| **Crash recovery**: اگر layout خراب بود برگرد به seed آشنا نه صفحه خالی/کرش | reseed گاردشده دارد (B9) | S | — | دارد | — |
| **بازیابی بعد از حذف Rust .so** (fallback کاتلین) | دارد (`Core.init`) | — | — | دارد | — |

## ۹) بکاپ/مهاجرت، تجربه توسعه‌دهنده، ضدفیچرها

### ۹.۱ Backup / Migration

| فیچر | چیست/چرا | سختی | وضعیت | اولویت |
|---|---|---|---|---|
| Export/Import چیدمان+تنظیمات با SAF | دارد JSON ‏`version:1`‏ | S | **دارد** | — |
| **اعتبارسنجی + Preview قبل از Import** (چه چیزی عوض می‌شود، Merge یا Replace) | import کور با ‏`recreate()`‏ امروز ریسک ازدست‌رفتن چیدمان فعلی کاربر دارد | S-M | نیست (مستقیم جایگزین + ‏`recreate`) | **MUST** |
| **شمول کامل در بکاپ**: ‏`hiddenLibraryPkgs`، ‏muted، ‏iconPack، widget IDs | ‏widget ID بین گوشی‌ها/نصب‌ها معتبر نیست — باید ‏provider component‏ ذخیره و rebind شود | M | کلیدهای prefs فهرست ثابت دارند (`backupSettingKeys`، خط ‎2671)؛ widgetها وابسته به layout string | **MUST** (ممیزی شمول) |
| **Import از Nova backup** (`.nova` zip/xml) و Pixel/Launcher3 db | مهاجرت کم‌هزینه‌ترین کانال رشد لانچرهای جدید است | L | نیست | SHOULD (Nova اول؛ فرمت مستندشده نسبتاً پایدار) |
| Cloud sync | نیازمند شبکه+حساب — نقض هویت | L | نیست | **رد**؛ به‌جایش SAF دستی + ‏share intent‏ |

### ۹.۲ Onboarding / UX Polish / Developer

| فیچر | چیست/چرا | سختی | API | وضعیت | اولویت |
|---|---|---|---|---|---|
| **First-run onboarding**: انتخاب فارسی/انگلیسی، توضیح فلسفه آفلاین، دکمه «تنظیم به‌عنوان خانه پیش‌فرض» با ‏`RoleManager` | نرخ تبدیل نصب→لانچر فعال را تعیین می‌کند؛ الان onboarding **نیست** (فقط ‏`set_home_prompt`‏ string) | M | `RoleManager.ROLE_HOME` | role request هست ولی flow راهنما نیست | **MUST** |
| **Education قبل از هر consent سیستمی** (Notification Listener، Accessibility قفل، Contacts/Calendar احتمالی) | الگوی موجود در دیالوگ Listener خوب است؛ برای Accessibility (قفل دوبار) هم باید قبل از intent توضیح «فقط برای قفل صفحه، هیچ داده‌ای خوانده نمی‌شود» باشد | S | — | جزئی | **MUST** |
| **تنظیمات قابل جستجو** (سرچ داخل Settings + Spotlight settings جستجو شود) | با رشد تنظیمات واجب می‌شود | S-M | — | Settings صفحه‌ای است؛ سرچ داخلی نیست | **MUST** |
| ساختار تنظیمات بخش‌بندی‌شده فارسی | دارد (General/Appearance/Home/Library/Spotlight/Badges/Gestures/Backup/About در `strings.xml`) | S | — | دارد | — |
| بازخورد/گزارش باگ بدون شبکه (`ACTION_SENDTO` ایمیل یا share) | بدون نقض zero-network | S | intent ایمیل | نیست | SHOULD |
| کرش‌لاگ محلی قابل share | `CrashReporter` هست؛ دکمه share از About اضافه شود | S | — | نیمه | SHOULD |
| تست RTL/LTR، ‎۴‎ پیکربندی طلایی QA | در README تعریف شده؛ باید در gate هر ویو رعایت شود | — | — | سنت پروژه | حفظ |

### ۹.۳ ضدفیچرها — صریحاً نسازید

| ضدفیچر | چرا نه |
|---|---|
| جایگزینی Recents/Quickstep یا یکپارچگی با ژست سیستم | نیازمند امضای privileged/root (QuickSwitch)؛ روی گوشی کاربر عادی کار نمی‌کند و در Play مجاز نیست |
| Analytics/تبلیغات/Crashlytics ابری/‏INTERNET‏ برای هر چیز | نقض مستقیم وعده «۱۰۰٪ آفلاین · صفر مجوز شبکه» و Data Safety |
| گسترش ‏AccessibilityService‏ فراتر از ‏`GLOBAL_ACTION_LOCK_SCREEN`‏ | ریسک حذف از Play، بی‌اعتمادی، و اصل «کمترین دسترسی»؛ همان یک کاربرد موجود هم باید با explainer توجیه شود |
| خواندن محتوای اعلان‌ها (متن/فرستنده) در Listener | امروز فقط شمارش است؛ خواندن محتوا وعده حریم خصوصی را می‌شکند. شمارش = کافی |
| ‏Slices‏ به‌عنوان سطح اشتراک‌گذاری | deprecated به سمت App Widgets/App Actions |
| مهاجرت نمایشی به Compose «برای مدرن‌بودن» | هزینه cold-start/APK/بازنویسی ۳۱۶۰ خط؛ بدون دلیل کاربری ممنوع. فقط اگر فیچر بزرگی بدون Compose ممکن نبود، موردی |
| والپیپر روزانه آنلاین / فید خبری / ویجت هوا با API شبکه | شبکه می‌آورد و هویت را می‌شکند؛ هوا فقط از طریق ویجتِ خودِ اپ هوا روی Today |
| Kid mode / قفل برنامه کامل / Device Owner | مقیاس و ریسک پالیسی نامتناسب با تیم فعلی |

---

## ۱۰) اولویت‌بندی نهایی — نقشه موج‌ها برای `roadmap.md`

### Wave 0 — زیرساخت انتشار (قبل از هر فیچر کاربری)
1. امضای Release واقعی (جای debug keystore) + چک‌لیست انتشار.
2. ممیزی شمول Backup + Preview/Replace در Import.
3. تمیزکاری `java_src/` و قفل قرارداد Kotlin↔Rust در یک تسک hygiene جدا.

### Wave 1 (MUST — موج بعدی) — «لانچر کاملِ قابل اعتماد»
| # | فیچر | چرا الان | سختی |
|---|---|---|---|
| 1 | Responsive/landscape/tablet (**Wave UI ‎#10‎ تأییدشده**: size class ‎<600/600–840/≥840‎، ستون تطبیقی، پنل تنظیمات ‎~600dp‎) | پیش‌نیاز target36؛ بدهی فعلی | L |
| 2 | **Dynamic Color واقعی** (API31+ ‏`system_*`‏؛ زیر آن Palette روی والپیپر آینه‌ای موجود) + جایگزینی fallback ثابت | ادعای «wallpaper-respecting» الان دروغ است (تابع مرده) | S-M |
| 3 | **Themed/monochrome icons** ‏(`getMonochrome` API33+) | انتظار پیش‌فرض موبایل جدید | M |
| 4 | **Onboarding اولین اجرا** + education قبل از Listener/Accessibility + trigger ‏`ROLE_HOME` | تبدیل نصب به کاربر فعال | M |
| 5 | **ژست قابل‌برنامه‌ریزی صفحه** روی موتور Rust موجود (swipe up/down، double-tap، pinch) + haptics | بزرگ‌ترین دارایی خوابیده؛ امضای Nova | M-L |
| 6 | **جستجو**: مخاطبین (opt-in)، وب از طریق مرورگر، تنظیمات سیستم کامل در Spotlight | شکاف اصلی نسبت به Pixel/Lawnchair | M |
| 7 | **ویجت**: configure launch + picker با سرچ/preview + drag-resize | ویجت ناقص = حس «لانچر ناتمام» | M-L |
| 8 | **Library**: دسته دستی کاربر + مرتب‌سازی recency/frequency + **Layout Lock** | کامل‌شدن دراور | M |
| 9 | **FontScale سیستم** روی لیبل‌ها + audit TalkBack صفحات جدید + اعمال یکسان reduced-motion | دسترس‌پذیری پایه و رفع برش متن فارسی | S-M |
| 10 | **Dot style اعلان** + سرچ در Settings + مهاجرت **Predictive Back** (حذف `onBackPressed` تسلطی، `OnBackInvokedCallback` کامل) | آمادگی target36 | S-M |

### Wave 2 (SHOULD — موج ‎+1‎)
- قفل اپ مخفی با PIN/Biometric (Vault سبک) روی `hiddenLibraryPkgs` موجود.
- Import از Nova backup؛ میانبرها داخل Spotlight + پین میانبر روی Home ‏(`requestPinShortcut`).
- ژست per-icon؛ folder در Drawer به شکل دستی؛ ویرایش آیکون per-app؛ فونت فارسی bundled برای لیبل.
- At a Glance آفلاین: باتری + رویداد تقویم امروز (permission اختیاری) در Today.
- انتخاب ژست اختصاصی «کشیدن روی badge → shade»، snooze اعلان، toggles به شکل میانبر تنظیمات.
- والپیپر داخلی: preset آفلاین bundled + set از Photo Picker.
- تشخیص dual/clone فقط از مسیر رسمی `LauncherApps` profiles.

### Wave 3 (NICE — بعداً، فقط با کشش کاربر)
- ترنزیشن‌های صفحه اضافی (Fade/Zoom)، تم‌های نام‌دار کامل، تاریخچه جستجوی متنی ‏(&recent searches&)، اسکرین‌شات‌های اخیر در Spotlight، کلیپ‌بورد foreground-only، آیکون اپ «آپدیت دارد» فقط اگر بدون شبکه قابل فهم شد، routines سبک با AlarmManager تقریبی.

### صریحاً در roadmap نیاید
Cloud sync، شبکه/هوا/فید، Recents replacement، گسترش Accessibility، خواندن محتوای نوتیف، Slices، Kid mode، مهاجرت Compose کلی.

---

## ۱۱) منابع

> یادداشت روش: ‏`websearch` در این محیط با خطای پرداخت (HTTP 402) در دسترس نبود؛ منابع زیر با `webfetch` مستقیم در تاریخ تحقیق دریافت شدند. ادعاهای رقبا (Pixel/Nova/Microsoft/Smart/Niagara/One UI) از دانش عمومی بازار + صفحه رسمی Lawnchair corroborated شد و باید قبل از انتشار خارجی دوباره با صفحات فروشگاه‌ها راستی‌آزمایی شود.

1. Android 15 Behavior Changes — edge-to-edge اجباری، FGS، safer intents:
   https://developer.android.com/about/versions/15/behavior-changes-15
2. Android 16 Behavior Changes — حذف opt-out از edge-to-edge، predictive back پیش‌فرض در API36، adaptive layouts روی ‎sw600dp+‎:
   https://developer.android.com/about/versions/16/behavior-changes-16
3. Android 14 Behavior Changes — FGS types، محدودیت‌های intent/background-start، photo access:
   https://developer.android.com/about/versions/14/behavior-changes-14
4. Android 13 Behavior Changes — ‏granular media permissions، ‏notification permission، ‏nearby Wi-Fi:
   https://developer.android.com/about/versions/13/behavior-changes-13
5. Predictive Back (Compose/system animations) — مرجع API برای بک پیش‌بینی‌پذیر:
   https://developer.android.com/develop/ui/compose/system/predictive-back
6. App Widgets Overview — انواع ویجت، محدودیت ژست (فقط touch/vertical)، resize و size buckets از Android 12:
   https://developer.android.com/develop/ui/views/appwidgets/overview
7. `RoleManager` Reference — ‏`ROLE_HOME`‏، ‏`createRequestRoleIntent`، ‏`isRoleHeld`‏:
   https://developer.android.com/reference/android/app/role/RoleManager
8. Lawnchair 16 (README رسمی GitHub) — M3 Expressive theming، At a Glance/Smartspacer، جستجوی سراسری، icon packs/fonts، محدودیت نسخه Play:
   https://github.com/LawnchairLauncher/lawnchair
9. منابع داخلی پروژه (شاهد وضعیت فعلی): `README.md`، `kayumars/README.md`، `PROJECT_STATUS.md`، `PHASE2.md`، `kayumars/app/build.gradle.kts`، `AndroidManifest.xml`، `MainActivity.kt`، `core/src/classify.rs`، `ui/IconPackResolver.kt`، `ui/IconCache.kt`، `service/KayumarsLockService.kt`.

---

### پیوست: ارجاع‌های کدی کلیدی برای ایجنت roadmap

- مونolith و نقطه ورود همه‌چیز: `kayumars/app/src/main/java/com/kayumars/launcher/MainActivity.kt` (‏۳۱۶۰ خط؛ ‏`initSystemSettingsList:460`، ‏`loadPreferences:423`، ‏`writeBackup/readBackup:2692/2713`، ‏`accentColor:2589`، درخواست نقش در ‎2886).
- داده چیدمان و مخفی‌ها: `model/IosLayoutState.kt:43` ‏(`hiddenLibraryPkgs`).
- آیکون/پک: `ui/IconCache.kt:88-175` ‏(`setIconPack`، دو لایه AdaptiveIcon در ‎193-209‎)، `ui/IconPackResolver.kt`.
- accent مرده: `pkg/AppMetadataHelper.kt:127` ‏(`sampleWallpaperAccent` — تعریف بدون مصرف‌کننده).
- لیسنر اعلان و شمارش: `notify/KayumarsNotificationListener.kt`، `notify/BadgeCounter.kt`.
- قفل صفحه: `service/KayumarsLockService.kt:50-59` ‏(`GLOBAL_ACTION_LOCK_SCREEN`، API28+).
- هسته Rust: `kayumars/core/src/{search,rank,index,classify,history,store,ffi}.rs` + ‏`gesture_engine/`‏ (استفاده‌نشده در UI فعلی به جز ۳ toggle).
- تست/دستگاه: فقط BlueStacks API28 — مسیرهای API31+/33+ نیازمند گوشی واقعی arm64 یا برچسب unverified صریح.
