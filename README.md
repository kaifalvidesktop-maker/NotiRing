# NotiRing — Master Plan (for humans & AI agents)

Android app (Kotlin + Jetpack Compose, black & violet UI) that reads **WhatsApp, Messenger, Telegram, imo** notifications and rings a **loud alarm** when the message comes from a **chosen person/group** during a **chosen time of day**.

Part of the Codone project family. Status: **v1.1.0 (~2,500 Kotlin lines incl. tests)**. Pure logic (Models, Matcher, Stats, Templates) compiled with kotlinc and **34 unit tests pass**. Android/Compose code is NOT yet built — first job for any agent with Android Studio: Sync, build, run on phone, fix errors.

---
## 1. How it works (flow)
```
Messenger notification
  → NotiListener (NotificationListenerService)       [reads title/text, drops group summaries, de-dupes]
  → Matcher.match(rules, pkg, title, text, nowMin)   [app + name in title + keyword + time window]
  → Store.addLog(...)                                [always logged]
  → AlarmService.start(...) if matched               [foreground service, ALARM audio stream, vibration]
  → AlarmActivity (full-screen over lock screen)     [Stop / Snooze]
```
- Time window: `startMin == endMin` = all day; `start > end` = crosses midnight (22:00–06:00).
- Name matching = case-insensitive `contains` on notification title (groups show as `Group: Sender`).

## 2. Project layout (flat: all Kotlin in ONE package folder)
`app/src/main/java/com/codone/notiring/`

| File | Responsibility | Owner role |
|---|---|---|
| `Models.kt` | `Messenger` enum, `Rule`, `LogEntry`, JSON (de)serialization | Data agent |
| `Store.kt` | SharedPreferences+JSON persistence (rules, log, settings) | Data agent |
| `Matcher.kt` | Pure matching + time-window logic | Core agent |
| `NotiListener.kt` | NotificationListenerService entry point | Core agent |
| `AlarmService.kt` | Foreground service: sound, vibrate, snooze, wakelock | Alarm agent |
| `AlarmActivity.kt` | Full-screen alarm UI | UI agent |
| `RulesScreen.kt` | (now) Rule list with search/duplicate/templates + full rule editor dialog | UI agent |
| `SlideToStop.kt` | Slide-to-confirm control used on the alarm screen | UI agent |
| `StatsScreen.kt` | `Stats` (pure, tested) + 7-day bar chart, top rules, by-app bars | UI agent |
| `OnboardingScreen.kt` | First-run wizard: permissions + first rule | UI agent |
| `SimScreen.kt` | Rule simulator: fake notification → which rule rings and why | UI agent |
| `DiagScreen.kt` | Diagnostics: status + raw notification dumps ("Copy all" for agents) | Compat agent |
| `Templates.kt` | One-tap rule templates for the empty state | UI agent |
| `Perms.kt` | Permission checks + settings deep-links | Compat agent |
| `OemGuide.kt` | Per-manufacturer "keep alive" steps (Xiaomi, Oppo, Vivo, Samsung, Huawei, Tecno) | Compat agent |
| `BootReceiver.kt` | Re-bind listener after reboot/app update | Compat agent |
| `MuteTile.kt` | Quick Settings tile: mute 1h / unmute | Alarm agent |
| `app/src/test/.../MatcherTest.kt` | Unit tests (windows, matching, weekdays, explain, JSON) | QA agent |
| `Theme.kt`, `Ui.kt` | Colors (black/violet), shared composables | UI agent |
| `MainActivity.kt` | Bottom-nav shell (Home/Rules/Log/Setup) | UI agent |
| `HomeScreen.kt` `RulesScreen.kt` `LogScreen.kt` `SetupScreen.kt` | Screens | UI agent |

Theme tokens live in `object C` (`Violet #8B5CF6`, `Bg #000000`, `Card #120B1F`).

## 3. Contracts between modules (do not break)
- `Matcher.match(rules, pkg, who, text, nowMin, day = -1): Rule?` — pure, no Android imports. `who` = title + conversation title + sender names joined by ` | `. `day`: Mon=0..Sun=6 (`dayIndex()`), -1 = ignore weekday.
- `Matcher.explain(...)`: String — reason shown in the log for silent entries.
- `Matcher.check(rule, pkg, who, text, nowMin, day): String?` — null = rings, else reason. `match()` is built on it.
- `Matcher.inQuiet(on, start, end, now)` — global quiet hours (start==end = never quiet; rules treat start==end as all-day).
- `AlarmService.start(ctx, app, title, text, rule: Rule? = null)` — rule carries per-rule tone/vibrate/volume.
- `AlarmService.start(ctx, app, title, text)` and `AlarmService.ringing: StateFlow<Boolean>`; actions `ACTION_STOP`, `ACTION_SNOOZE`.
- `Store` is the only class touching SharedPreferences. UI never reads prefs directly.
- `Rule`/`LogEntry` JSON keys are persisted (`Rule`: `d` weekdays, `x` extra slots, `ex` exclude words, `tn` tone, `vb` vibrate, `vol` volume; `LogEntry.w` why; all optional → old saves still load): renaming a key = write a migration.

## 4. Roadmap (task board)
Each task: one agent, one file-set, one PR/commit. Mark `[x]` when done.

### Phase 0 — Make it build  (Compat/QA agent)
- [ ] Open in Android Studio, sync, fix any compile errors
- [ ] Run on a real phone; verify Test alarm button rings with screen locked
- [ ] Add `gradlew` wrapper files (`gradle wrapper`)

### Phase 1 — Reliability  (Core + Alarm + Compat agents)
- [x] Unit tests for `Matcher` (midnight crossing, keyword, disabled rule, weekdays, explain, JSON) — run `./gradlew test`
- [ ] Capture real notification samples per app/version; tune title parsing (WhatsApp group `Group: Sender`, Telegram `Name`, imo, Messenger `Name`)
- [x] Use `MessagingStyle` (conversation title + sender names) for matching — needs real-device verification per app
- [x] OEM survival guide (Setup tab) — verify menu names on real devices
- [x] Re-bind listener on reboot / `requestRebind` on disconnect
- [x] Alarm volume restored after stop
- [ ] Verify "ring on silent/DND" on real devices

### Phase 2 — Features  (UI + Data agents)
- [ ] Migrate Store → Room (rules, log) with migration from JSON
- [x] Per-rule ringtone, volume, vibrate on/off
- [x] Per-rule snooze length
- [x] Per-rule vibration pattern (Pulse/Long/Rapid)
- [x] Weekday selection per rule
- [x] Multiple time slots per rule (up to 3 extra)
- [x] "Ring for this" button on silent log entries (+ "Why silent" reason)
- [x] Quick mute 1h/4h/8h on Home + Quick Settings tile
- [x] Gradual volume ramp option (Setup tab)

### Added in v0.3 (beyond original plan)
- [x] Rule simulator, Diagnostics (raw notification dumps), Stats tab, templates, quiet hours, exclude words, comma-separated keywords, slide-to-stop, share log, recent alarms on Home

### Phase 3 — Polish & release  (UI + Docs agents)
- [x] Onboarding wizard (permissions step-by-step)
- [x] Adaptive launcher icon (+ themed icon), Android 12 splash
- [x] Compose UI tests (`app/src/androidTest`, run `./gradlew connectedDebugAndroidTest`)
- [ ] Bangla + English strings (`strings.xml`)
- [x] Release signing (`keystore.properties`), ProGuard/shrink
- [ ] Play-policy review (notification access + full-screen intent need declarations)
- [x] Export/import rules as JSON (Setup → Backup)

## 5. Multi-agent working rules
1. **One owner per file** (table in §2). To change another role's file, leave a note in §7 and let the owner do it.
2. **Contracts first**: change §3 interfaces only after logging the change in §7.
3. Keep **all Kotlin files in the single package folder** (no sub-packages) unless the team agrees.
4. Small commits: `[role] short message`. Never reformat files you don't own.
5. Every behavior change in `Matcher` needs a unit test.
6. No network, no analytics, no data leaves the device. Message text is only stored in the local log (max 200).
7. Respect Play policy: notification data is used only for the alarm feature.

## 6. Known limits / risks
- Notification access can't be granted programmatically; user must enable it once.
- Some phones kill background apps aggressively → Phase 1 compat work is critical.
- Android 14+: full-screen intent permission is user-controlled (`Perms.fullScreenOn`).
- If a messenger hides the sender name in the notification, name matching can't work for that message.
- Alarm uses `USAGE_ALARM`, which normally bypasses Do Not Disturb; verify per device.

## 7. Coordination log (append only)
| Date | Agent/Role | Change | Files |
|---|---|---|---|
| 2026-12-08 | Initial author | v0.1 MVP created | all |
| 2026-12-09 | Initial author | v1.1.0: voice alarm (`Rule.voice`, TTS loop in AlarmService, `Matcher.minutesLeft`, auto-stop at window end), TTS `<queries>` | Models, Matcher, AlarmService, RulesScreen, manifest |
| 2026-12-08 | Initial author | v1.0.0: vibration patterns, `Stats.kt` extracted (pure), adaptive icon, splash, signing/ProGuard, androidTest, allowBackup=false | Models, AlarmService, RulesScreen, Stats, res, gradle |
| 2026-12-08 | Initial author | v0.3.1: per-rule snooze (`Rule.snooze`, `AlarmService.X_SNOOZE`), Pause/Resume all rules, Reset all data (`Store.resetAll`) | Models, AlarmService, RulesScreen, SetupScreen, Store |
| 2026-12-08 | Initial author | v0.3: multi time slots, per-rule tone/vibrate/volume, exclude words, onboarding, simulator, diagnostics, stats, templates, quiet hours, slide-to-stop, share log, log cap 500. `Matcher.check/inQuiet` added; `AlarmService.start` got optional `rule`; `Rule` gained `extra, exclude, tone, vibrate, volume`; `SetupScreen` signature changed | Models, Matcher, Store, NotiListener, AlarmService, AlarmActivity, RulesScreen, SetupScreen, MainActivity, new screens |
| 2026-12-08 | Initial author | v0.2: weekdays, MessagingStyle parsing, mute (Home + tile), volume ramp, volume restore, export/import, OEM guide, boot rebind, "why silent" log, unit tests. `Matcher.match` gained optional `day` param; `Rule.days`, `LogEntry.why` added | Models, Matcher, Store, NotiListener, AlarmService, Rules/Log/Home/Setup screens, new files |

## 8. Build
1. Android Studio (Koala+), JDK 17. Open this folder → *Sync*.
2. Run on Android 8.0+ (API 26+). Android Studio creates the Gradle wrapper if missing.
3. First launch shows the onboarding wizard (Setup tab → Tools → *Show setup guide again* to replay). Otherwise: **Setup** tab → grant all 4 permissions → **Rules** tab → add a person/group → **Home → Test alarm**. Use **Setup → Tools → Rule simulator / Diagnostics** to debug matching; paste Diagnostics output into an agent chat to tune parsing.

## Voice alarm
Per rule: *Ringtone only / Ringtone + voice / Voice only*. `AlarmService` uses `TextToSpeech` to say "<title> says <text>" on repeat (1.5 s gap, ALARM stream) until Stop, snooze, or the rule's time window ends (`Matcher.minutesLeft`). Needs a TTS voice installed for the language (falls back to English). Manifest has `<queries>` for the TTS service.

## 9. Not done (open for agents)
- Bangla UI strings (all UI text is hardcoded English; extract to `strings.xml` + `values-bn/`)
- Room migration (JSON store is enough for 500 log rows; only worth it if data grows)
- Verify DND/silent-mode behavior and per-app notification parsing on real devices (use Setup → Tools → Diagnostics)

## 10. Release build
Copy `keystore.properties.example` → `keystore.properties`, create a keystore (`keytool -genkey -v -keystore notiring-release.jks -alias notiring -keyalg RSA -keysize 2048 -validity 10000`), then `./gradlew assembleRelease`.

## 11. GitHub Actions
`.github/workflows/main.yml` runs unit tests + builds a debug APK on every push/PR (download it from the run's *Artifacts*). Push a tag like `v1.0.0` to build a signed release APK and attach it to a GitHub Release (needs secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
