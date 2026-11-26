# Kayumars Launcher — Phase 2 (Wave 2) Brief (for agents)

> Snapshot date: **2026-11-24**, based on tree @ `80b2f03` (clean). Companion doc: [PROJECT_STATUS.md](./PROJECT_STATUS.md) — read it first for build env, test device, and delivery rules.

## 0. Hard constraints (from user, standing rules)

- **Commits per fix: AUTHORIZED.** **Push to remote: NOT authorized.** **Site republish: NOT authorized.**
- Release signing still uses the debug keystore (known distribution blocker — do not "fix" silently).
- Only distribute Gradle-built APKs; verify APK sha256 CHANGED vs prior candidate + `llvm-readelf` LOAD align `0x4000` after any Rust change.
- Test on **BlueStacks Pie64 (API 28, x86_64)** only. API 31+/33+ paths cannot be verified there — say so honestly instead of claiming success.
- Design direction must be confirmed with the user BEFORE UI code.

## 1. Scope (user-approved 2026-11-20)

Phase 2 = **Wave 2 bugs → Perf (P1-P9, non-regression) → UI wave (#10) → final acceptance**. This file is the operative brief; roadmap order below is fixed unless the user reorders.

### 1.1 Wave-2 bug backlog

| ID | Item | Status of detail |
|---|---|---|
| B7 | Backlog bug — full description lives on the **Team task board** (backlog B1-B12) | Fetch from board before implementing |
| B9 | Backlog bug — same | Fetch from board |
| B10 | Backlog bug — same | Fetch from board |
| B11 | **Work profiles support** | In scope per user decision |
| — | **Dead-code cleanup**: `app/src/main/java/com/kayumars/launcher/bridge/GestureEngineBridge.kt` is dead code; audit related bridges/receivers before deleting | Confirmed by review; verify no reflection/manifest references first |

> Note: earlier suspects **PackageChangeReceiver double-registration** and **Today ScrollView swallowing pager swipes** were REFUTED by audit — do not re-open them.

Wave 1 items already DONE (do not redo): B1 classifier fallback, B2 coalescer, B3 badges, B4/B5 IconCache, B6 dedup, B8 dock overflow, B12 BlurGate, drag-to-dock crash fix, icon masking fix, scan logging.

### 1.2 Perf backlog (P1-P9) and UI backlog (U1-U10)

Full descriptions are on the Team task board (not on disk). Constraints that survive from the audit:

- Perf is **non-regression only** — user reported no specific slowness; baseline cold start ≈1.6s on BlueStacks API28 with ~230 apps.
- IconCache policy (committed version): 8MB byte-budget LruCache, capture shape once, density in cache key — keep, don't regress.
- Kotlin fallback keyword table must stay in sync with `kayumars/core/src/classify.rs`.
- UI wave = iPadOS-inspired responsive design, already APPROVED: size classes **<600 / 600-840 / ≥840 dp**, adaptive grid columns, settings pane max width ~600dp centered, height-based row capacity, `WindowMetrics` + `android:configChanges`, **verify RTL pager first** (RTL baseline already PASSED on API 28). Keep iOS style. Liquid Glass = **visual reference only** (extract rim/bevel/tint/corner rules into own RenderEffect/static drawables; NO liquidglass dependency — AGSL lens is API 33+ only, its native libs lack x86_64, and the wallpaper is drawn outside the View tree).

## 2. Suggested execution order

1. Pull B7/B9/B10 details from the Team task board; confirm scope with user if descriptions are stale.
2. Implement wave-2 fixes one commit each; JVM unit tests (`kayumars/app/src/test/...`) must stay green (currently 24/24).
3. B11 work profiles: index only launchable activities visible via `LauncherApps` per-profile; test scope limited — API 28 BlueStacks has no work-profile fixture; unit-test the profile-aware indexing logic and flag device-test gap.
4. Dead-code cleanup as its own commit (delete `GestureEngineBridge.kt` + any confirmed-dead companions; check `AndroidManifest.xml`, reflection, and JNI exports first).
5. Perf P1-P9 with before/after measurements on BlueStacks (cold start, scroll, icon load); keep benchmarks in `kayumars/benchmark/` and `kayumars/core/benches/`.
6. UI wave #10 per §1.2, mock/confirm with user, then implement.
7. Final acceptance on BlueStacks: regression pass (RTL + LTR, 4/6-column grids, landscape), evidence screenshots + crash buffer to `C:\Android\acceptance-wave2\`.

## 3. Verification gates (per fix and at phase end)

- `assembleDebug` green; JVM tests green; Rust tests green (`RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-gnu cargo test` in `kayumars/`).
- Emulator smoke: launch, paging, search, launch-app, HOME, drag-to-dock (both grid sizes + landscape), icon shapes distinct, `adb logcat -d -b crash` clean.
- After Rust changes: APK sha256 changed + LOAD align 0x4000.
- Update [PROJECT_STATUS.md](./PROJECT_STATUS.md) status section when phase milestones land.

## 4. Quick env reference (details in PROJECT_STATUS.md §2)

```
JAVA_HOME=C:\Android\jdk-17
RUSTUP_TOOLCHAIN=stable-x86_64-pc-windows-gnu
PYTHONPATH=C:\Android\pyshim
PATH += C:\Android\jdk-17\bin; C:\Android\Sdk\ndk\27.0.12077973\toolchains\llvm\prebuilt\windows-x86_64\bin; C:\Android\mingw64\bin; ~/.cargo/bin
Build: kayumars/scripts/compile_apk.py   Test device: BlueStacks Pie64 via adb (never `adb disconnect`)
```
