# Changelog

All notable changes to Spendly will be documented in this file.

From 2027, versions are dated: year, month and which release of that month it is. Earlier releases keep their numbers.

---

## [2027.1.3] - 2027-01-02

### Added
- Home screen widgets for this month, the financial year and the calendar year ([#265](https://github.com/lanthoor/spendly/pull/265), [#267](https://github.com/lanthoor/spendly/pull/267), [#268](https://github.com/lanthoor/spendly/pull/268))
- A setting to lock widgets, which hides their amounts. It is on while App lock is on, until you choose ([#266](https://github.com/lanthoor/spendly/pull/266))

---

## [2027.1.2] - 2027-01-02

### Added
- Add, edit and delete your own categories. Deleting one moves its transactions to Others and asks what to do with its budget ([#256](https://github.com/lanthoor/spendly/pull/256), [#257](https://github.com/lanthoor/spendly/pull/257), [#260](https://github.com/lanthoor/spendly/pull/260))
- Link a refund to its expense while adding it, and see on the expense what was refunded ([#261](https://github.com/lanthoor/spendly/pull/261))

### Changed
- A linked refund now lowers what you spent, in the expense's category and month, instead of counting as income ([#263](https://github.com/lanthoor/spendly/pull/263))

### Fixed
- Category icons are easier to see in dark themes ([#258](https://github.com/lanthoor/spendly/pull/258))

---

## [2027.1.1] - 2027-01-01

### Added
- Choose whether the financial year runs April to March or January to December ([#250](https://github.com/lanthoor/spendly/pull/250))
- A setting to turn AI details off, on phones that have the AI ([#242](https://github.com/lanthoor/spendly/pull/242))

### Changed
- Pick a month with one tap, with a "This month" shortcut ([#246](https://github.com/lanthoor/spendly/pull/246))
- Budgets has its own piggy bank icon ([#243](https://github.com/lanthoor/spendly/pull/243))
- Versions are now dated: year, month and release of the month ([#253](https://github.com/lanthoor/spendly/pull/253))

### Fixed
- HDFC card payments are dated by when you paid, not when the message arrived ([#252](https://github.com/lanthoor/spendly/pull/252))
- Small labels, outlines, lines, buttons and overspending in the dark theme are easier to see ([#233](https://github.com/lanthoor/spendly/pull/233), [#234](https://github.com/lanthoor/spendly/pull/234), [#236](https://github.com/lanthoor/spendly/pull/236), [#237](https://github.com/lanthoor/spendly/pull/237))
- The page dots are easier to tap ([#235](https://github.com/lanthoor/spendly/pull/235))
- Other months are named instead of being called this month ([#238](https://github.com/lanthoor/spendly/pull/238))
- The default account shows its count and is marked once ([#239](https://github.com/lanthoor/spendly/pull/239))
- A transaction titled by its category doesn't repeat it underneath ([#240](https://github.com/lanthoor/spendly/pull/240))
- The AI button only shows on phones that can use it ([#241](https://github.com/lanthoor/spendly/pull/241))
- Messages no longer sit too high on pages without the bottom bar ([#245](https://github.com/lanthoor/spendly/pull/245))
- The month picker's title is in sentence case ([#247](https://github.com/lanthoor/spendly/pull/247))
- The start screen's piggy bank is sharp ([#249](https://github.com/lanthoor/spendly/pull/249), [#251](https://github.com/lanthoor/spendly/pull/251))

---

## [1.5.0] - 2026-12-31

### Changed
- Smaller download: unused resources and libraries are left out ([#222](https://github.com/lanthoor/spendly/pull/222), [#225](https://github.com/lanthoor/spendly/pull/225))
- The app uses the stable release of the biometric library ([#221](https://github.com/lanthoor/spendly/pull/221))
- Internal cleanup of code, modules, documents and navigation ([#223](https://github.com/lanthoor/spendly/pull/223), [#224](https://github.com/lanthoor/spendly/pull/224), [#226](https://github.com/lanthoor/spendly/pull/226), [#227](https://github.com/lanthoor/spendly/pull/227), [#228](https://github.com/lanthoor/spendly/pull/228), [#229](https://github.com/lanthoor/spendly/pull/229), [#230](https://github.com/lanthoor/spendly/pull/230))
- Ships a baseline profile; debug builds check for slow work and leaks ([#231](https://github.com/lanthoor/spendly/pull/231))

---

## [1.4.0] - 2026-12-31

### Added
- An exported backup can be protected with a password ([#219](https://github.com/lanthoor/spendly/pull/219))

### Fixed
- Camera photos of receipts are removed from the app's cache once they are no longer needed ([#214](https://github.com/lanthoor/spendly/pull/214))
- A restore checks the receipt files in a backup before writing them ([#215](https://github.com/lanthoor/spendly/pull/215))
- "Lock after" keeps the right time when the phone's clock is changed ([#216](https://github.com/lanthoor/spendly/pull/216))
- Backup and restore write less to the system log ([#217](https://github.com/lanthoor/spendly/pull/217))

### Changed
- Gradle and library downloads are checked against checksums ([#218](https://github.com/lanthoor/spendly/pull/218))

---

## [1.3.0] - 2026-12-30

### Added
- Tablets and foldables have their own layout ([#196](https://github.com/lanthoor/spendly/pull/196))
- Bank SMS transactions can be reviewed as a list ([#195](https://github.com/lanthoor/spendly/pull/195))
- Analytics opens past months ([#162](https://github.com/lanthoor/spendly/pull/162))
- Search finds transactions by category and account ([#174](https://github.com/lanthoor/spendly/pull/174)), and says how many it found ([#175](https://github.com/lanthoor/spendly/pull/175))
- Budgets warn earlier, in words as well as colour ([#170](https://github.com/lanthoor/spendly/pull/170), [#171](https://github.com/lanthoor/spendly/pull/171))
- A new transaction shows which category it will go under ([#173](https://github.com/lanthoor/spendly/pull/173))
- A receipt file can be chosen from the camera screen ([#167](https://github.com/lanthoor/spendly/pull/167))
- Empty pages say what they are for and what to do, with a small drawing ([#177](https://github.com/lanthoor/spendly/pull/177), [#179](https://github.com/lanthoor/spendly/pull/179), [#180](https://github.com/lanthoor/spendly/pull/180))

### Changed
- Analytics shows each category's share as a list instead of a donut chart ([#164](https://github.com/lanthoor/spendly/pull/164))

### Fixed
- Large text, narrow phones and landscape: titles, tabs, calendars, pickers, search results and budget names fit and stay reachable ([#176](https://github.com/lanthoor/spendly/pull/176), [#194](https://github.com/lanthoor/spendly/pull/194), [#201](https://github.com/lanthoor/spendly/pull/201), [#202](https://github.com/lanthoor/spendly/pull/202), [#203](https://github.com/lanthoor/spendly/pull/203))
- Turning or unfolding the phone keeps open pickers and filter choices ([#198](https://github.com/lanthoor/spendly/pull/198))
- A row reached with the keyboard or a screen reader is no longer hidden behind the floating bar ([#204](https://github.com/lanthoor/spendly/pull/204))
- Screen readers hear loading, errors, the type filters, date ranges and the chosen category filter ([#166](https://github.com/lanthoor/spendly/pull/166), [#168](https://github.com/lanthoor/spendly/pull/168), [#169](https://github.com/lanthoor/spendly/pull/169))
- Analytics always shows the total spent, and the month by month chart lines up ([#160](https://github.com/lanthoor/spendly/pull/160), [#163](https://github.com/lanthoor/spendly/pull/163))
- The next bank SMS transaction appears at once ([#165](https://github.com/lanthoor/spendly/pull/165))
- Adding from an empty past month uses a date in that month ([#172](https://github.com/lanthoor/spendly/pull/172))
- The clock and battery icons show on the lock screen ([#181](https://github.com/lanthoor/spendly/pull/181))

---

## [1.2.0] - 2026-12-27

### Changed
- fix: delete an account in one step ([#146](https://github.com/lanthoor/spendly/pull/146))
- fix: make a backup of one moment ([#147](https://github.com/lanthoor/spendly/pull/147))
- perf: load and sort transactions off the main thread ([#148](https://github.com/lanthoor/spendly/pull/148))
- fix: start normally when the settings file is damaged ([#149](https://github.com/lanthoor/spendly/pull/149))
- fix: give up background jobs that keep failing ([#150](https://github.com/lanthoor/spendly/pull/150))
- feat: give budgets, bank SMS and scans their own notification channels ([#151](https://github.com/lanthoor/spendly/pull/151))
- fix: open Budgets when a budget alert is tapped ([#152](https://github.com/lanthoor/spendly/pull/152))
- test: run the database and migration tests before each release ([#153](https://github.com/lanthoor/spendly/pull/153))
- fix: upgrade a version 1 database without crashing ([#158](https://github.com/lanthoor/spendly/pull/158))

---

## [1.1.0] - 2026-12-26

### Changed
- fix(ui): say that the backup file has the text of bank SMS ([#142](https://github.com/lanthoor/spendly/pull/142))
- ci: tighten release workflow permissions ([#143](https://github.com/lanthoor/spendly/pull/143))
- ci: run the release build in the release environment ([#144](https://github.com/lanthoor/spendly/pull/144))

---

## [1.0.0] - 2026-12-26

### Changed
- fix: keep only bank transaction messages, and only while reading bank SMS is on ([#104](https://github.com/lanthoor/spendly/pull/104))
- fix: delete a receipt's picture along with the receipt ([#105](https://github.com/lanthoor/spendly/pull/105))
- fix: back up to Google only when the backup is encrypted with the screen lock ([#106](https://github.com/lanthoor/spendly/pull/106))
- feat: recognise messages from 40 banks and card issuers ([#107](https://github.com/lanthoor/spendly/pull/107))
- feat: read the current SMS layouts of seven banks ([#108](https://github.com/lanthoor/spendly/pull/108))
- feat: read the SMS layouts of seven more banks ([#109](https://github.com/lanthoor/spendly/pull/109))
- feat: name the payee in Paytm and PhonePe messages ([#110](https://github.com/lanthoor/spendly/pull/110))
- docs: credit the open-source projects that some bank SMS patterns came from ([#111](https://github.com/lanthoor/spendly/pull/111))
- fix: record only payments where money moved ([#112](https://github.com/lanthoor/spendly/pull/112))
- fix: record alerts that only mention OTP ([#113](https://github.com/lanthoor/spendly/pull/113))
- fix: match three-digit account endings to your accounts ([#114](https://github.com/lanthoor/spendly/pull/114))
- fix: read messages only from senders on the bank list ([#115](https://github.com/lanthoor/spendly/pull/115))
- fix: add each recurring transaction only once ([#116](https://github.com/lanthoor/spendly/pull/116))
- test: cover adding recurring transactions in one step ([#117](https://github.com/lanthoor/spendly/pull/117))
- fix: keep recurring transactions on their scheduled dates ([#118](https://github.com/lanthoor/spendly/pull/118))
- fix: keep receipt pictures when a restore fails ([#119](https://github.com/lanthoor/spendly/pull/119))
- fix: say when a restore leaves some receipts out ([#120](https://github.com/lanthoor/spendly/pull/120))
- fix: back up and restore large amounts of data without running out of memory ([#121](https://github.com/lanthoor/spendly/pull/121))
- fix: let a backup or restore finish after leaving the app ([#122](https://github.com/lanthoor/spendly/pull/122))
- fix: stop a scan of older messages adding transactions twice ([#123](https://github.com/lanthoor/spendly/pull/123))
- fix: turn off the scan of older messages while bank SMS is not read ([#124](https://github.com/lanthoor/spendly/pull/124))
- fix: run one scan of older messages at a time ([#125](https://github.com/lanthoor/spendly/pull/125))
- fix: ask before a restore replaces your data ([#126](https://github.com/lanthoor/spendly/pull/126))
- fix: ask before discarding a half-filled form ([#127](https://github.com/lanthoor/spendly/pull/127))
- fix: keep a half-filled form if Android closes the app ([#128](https://github.com/lanthoor/spendly/pull/128))
- feat: open receipts full screen ([#129](https://github.com/lanthoor/spendly/pull/129))
- fix: keep the form before reporting a failed save ([#130](https://github.com/lanthoor/spendly/pull/130))
- fix: ask before removing a receipt ([#131](https://github.com/lanthoor/spendly/pull/131))
- fix: speak each text field's name along with what was typed ([#132](https://github.com/lanthoor/spendly/pull/132))
- fix(analytics): let every chart be read as a list ([#133](https://github.com/lanthoor/spendly/pull/133))
- fix(editor): speak the typed amount after a pause ([#134](https://github.com/lanthoor/spendly/pull/134))
- fix(ui): say what is missing when Save is off ([#135](https://github.com/lanthoor/spendly/pull/135))
- fix(ui): make Add usable in landscape and with very large text ([#136](https://github.com/lanthoor/spendly/pull/136))
- fix(ui): keep content clear of system buttons and the camera in landscape ([#137](https://github.com/lanthoor/spendly/pull/137))
- fix(ui): show Dashboard amounts in full with large text ([#138](https://github.com/lanthoor/spendly/pull/138))
- fix(ui): stop words and amounts on Budgets breaking with large text ([#139](https://github.com/lanthoor/spendly/pull/139))
- fix(ui): keep category names whole in spending rows ([#140](https://github.com/lanthoor/spendly/pull/140))

---

## [0.11.0] - 2026-12-24

### Changed
- docs: replace the pull request template ([#97](https://github.com/lanthoor/spendly/pull/97))
- feat(ui): redesign the app and add colour schemes ([#98](https://github.com/lanthoor/spendly/pull/98))
- fix: show WebP receipts and let the start screen retry ([#99](https://github.com/lanthoor/spendly/pull/99))
- feat(ui): use a piggy bank as the app icon and fix the launch theme ([#100](https://github.com/lanthoor/spendly/pull/100))
- fix(security): only lock the app when the phone has a screen lock ([#101](https://github.com/lanthoor/spendly/pull/101))
- fix(security): hide the app's content in recent apps while it can lock ([#102](https://github.com/lanthoor/spendly/pull/102))

---

## [0.10.0] - 2026-12-23

### Changed
- ci(Mergify): configuration update ([#76](https://github.com/lanthoor/spendly/pull/76))
- chore: update merge queue configuration ([#90](https://github.com/lanthoor/spendly/pull/90))
- ci: run CI, Sonar and CodeQL as independent checks ([#91](https://github.com/lanthoor/spendly/pull/91))
- chore(deps): bump com.google.devtools.ksp from 2.3.8 to 2.3.16 ([#79](https://github.com/lanthoor/spendly/pull/79))
- chore(deps): bump actions/setup-java from 5.1.0 to 6.3.0 ([#89](https://github.com/lanthoor/spendly/pull/89))
- chore(deps): bump androidx.compose:compose-bom from 2026.05.01 to 2026.12.00 ([#87](https://github.com/lanthoor/spendly/pull/87))
- chore(deps): bump okhttp from 5.3.2 to 5.5.1 ([#85](https://github.com/lanthoor/spendly/pull/85))
- chore(deps): bump actions/checkout to 7.0.0 and codeql-action to 4.36.2 ([#92](https://github.com/lanthoor/spendly/pull/92))
- fix(budgets): use the phone's time zone for budget alert months ([#95](https://github.com/lanthoor/spendly/pull/95))
- fix(integrity): open the app when Google can't be reached ([#93](https://github.com/lanthoor/spendly/pull/93))
- fix(backup): import backups up to the 500 MB export limit ([#94](https://github.com/lanthoor/spendly/pull/94))

---

## [0.9.9] - 2026-05-24

### Changed
- chore(deps): bump SonarSource/sonarqube-scan-action from 7.1.0 to 8.0.0 ([#63](https://github.com/lanthoor/spendly/pull/63))
- chore(deps): bump github/codeql-action from 4.35.2 to 4.35.3 ([#64](https://github.com/lanthoor/spendly/pull/64))
- chore(deps): bump gradle-wrapper from 9.3.1 to 9.5.0 ([#65](https://github.com/lanthoor/spendly/pull/65))
- chore(deps): bump github/codeql-action from 4.35.3 to 4.35.4 ([#68](https://github.com/lanthoor/spendly/pull/68))
- feat: support Android 8.0+ (API 26) ([#69](https://github.com/lanthoor/spendly/pull/69))
- feat(integrity): add Play Integrity API integration ([#75](https://github.com/lanthoor/spendly/pull/75))
- chore(deps): bump github/codeql-action from 4.35.4 to 4.35.5 ([#72](https://github.com/lanthoor/spendly/pull/72))
- chore(deps): bump actions/create-github-app-token from 3.1.1 to 3.2.0 ([#70](https://github.com/lanthoor/spendly/pull/70))
- chore(deps): bump gradle-wrapper from 9.5.0 to 9.5.1 ([#71](https://github.com/lanthoor/spendly/pull/71))
- chore(deps): bump com.google.devtools.ksp from 2.3.7 to 2.3.8 ([#73](https://github.com/lanthoor/spendly/pull/73))

---

## [0.9.8] - 2026-05-09

### Changed
- chore: remove localization feature ([#58](https://github.com/lanthoor/spendly/pull/58))
- chore: remove foojay toolchain resolver ([#59](https://github.com/lanthoor/spendly/pull/59))
- fix(ui): replace AlertDialog with DatePickerDialog in filter sheet ([#60](https://github.com/lanthoor/spendly/pull/60))
- fix(sms): fall back to SMS receipt time when body date is in future ([#61](https://github.com/lanthoor/spendly/pull/61))
- fix(ui): center month picker chips and fix top bar layout reactivity ([#62](https://github.com/lanthoor/spendly/pull/62))

---

## [0.9.7] - 2026-05-05

### Changed
- chore(ai): remove verbose debug logs from enrichment flow ([#53](https://github.com/lanthoor/spendly/pull/53))
- chore(deps): bump actions/cache from 5.0.1 to 5.0.5 ([#52](https://github.com/lanthoor/spendly/pull/52))
- chore(deps): bump github/codeql-action from 4.35.1 to 4.35.2 ([#50](https://github.com/lanthoor/spendly/pull/50))
- chore(deps): bump com.google.guava:guava from 33.5.0-android to 33.6.0-android ([#49](https://github.com/lanthoor/spendly/pull/49))
- chore(deps): bump androidx.biometric:biometric from 1.4.0-alpha06 to 1.4.0-alpha07 ([#51](https://github.com/lanthoor/spendly/pull/51))
- chore(deps): bump kotlin from 2.3.0 to 2.3.21 ([#56](https://github.com/lanthoor/spendly/pull/56))
- chore(deps): bump com.google.devtools.ksp from 2.3.6 to 2.3.7 ([#55](https://github.com/lanthoor/spendly/pull/55))
- refactor: extract AI enrichment logic into AiEnrichmentEngine ([#57](https://github.com/lanthoor/spendly/pull/57))
- chore(deps): bump androidx.compose:compose-bom from 2026.03.01 to 2026.04.01 ([#54](https://github.com/lanthoor/spendly/pull/54))

---

## [0.9.6] - 2026-04-25

### Changed
- chore(architecture): decouple domain usecases from UI layer ([#44](https://github.com/lanthoor/spendly/pull/44))
- feat(transactions): add AI SMS enrichment flow ([#45](https://github.com/lanthoor/spendly/pull/45))
- chore(deps): bump org.jetbrains.kotlinx:kotlinx-serialization-json from 1.10.0 to 1.11.0 ([#47](https://github.com/lanthoor/spendly/pull/47))
- chore(deps): bump actions/create-github-app-token from 2.2.1 to 3.1.1 ([#46](https://github.com/lanthoor/spendly/pull/46))
- chore(deps): bump softprops/action-gh-release from 2.5.0 to 3.0.0 ([#48](https://github.com/lanthoor/spendly/pull/48))

---

## [0.9.5] - 2026-04-14

### Changed
- fix: cleanup and supply chain resilience ([#31](https://github.com/lanthoor/spendly/pull/31))
- docs: refactoring plan ([#32](https://github.com/lanthoor/spendly/pull/32))
- chore(architecture): phase 0 baseline and guardrails ([#34](https://github.com/lanthoor/spendly/pull/34))
- chore(architecture): phase 1 decompose utils ownership ([#35](https://github.com/lanthoor/spendly/pull/35))
- chore(architecture): phase 2 shared contracts decoupling ([#36](https://github.com/lanthoor/spendly/pull/36))
- chore(architecture): phase 3 file decomposition ([#37](https://github.com/lanthoor/spendly/pull/37))
- chore(architecture): phase 4 use case introduction ([#38](https://github.com/lanthoor/spendly/pull/38))
- chore(architecture): phase 5 package first isolation ([#39](https://github.com/lanthoor/spendly/pull/39))
- chore(architecture): phase 6 optional modularization ([#40](https://github.com/lanthoor/spendly/pull/40))
- chore(architecture): phase 7 hardening and cleanup ([#41](https://github.com/lanthoor/spendly/pull/41))
- docs: reconcile architecture migration plan status ([#42](https://github.com/lanthoor/spendly/pull/42))
- chore: add local agent skills manifests ([#43](https://github.com/lanthoor/spendly/pull/43))

---

## [0.9.4] - 2026-04-05

### Changed
- feat: improve mutual fund investment category detection ([#20](https://github.com/lanthoor/spendly/pull/20))
- chore(deps): bump actions/checkout from 6.0.1 to 6.0.2 ([#21](https://github.com/lanthoor/spendly/pull/21))
- chore(deps): bump github/codeql-action from 4.31.9 to 4.35.1 ([#24](https://github.com/lanthoor/spendly/pull/24))
- chore(deps): bump androidx.biometric:biometric from 1.4.0-alpha05 to 1.4.0-alpha06 ([#26](https://github.com/lanthoor/spendly/pull/26))
- chore(deps): bump androidx.core:core-ktx from 1.17.0 to 1.18.0 ([#23](https://github.com/lanthoor/spendly/pull/23))
- chore(ci): release preparation pipeline ([#28](https://github.com/lanthoor/spendly/pull/28))
- chore: bump version to 0.9.3
- chore(deps): bump org.jetbrains.kotlinx:kotlinx-serialization-json from 1.7.3 to 1.10.0 ([#22](https://github.com/lanthoor/spendly/pull/22))
- docs: minimize README and add AGPL + contributing guide ([#29](https://github.com/lanthoor/spendly/pull/29))
- chore(deps): bump android-actions/setup-android from 4.0.0 to 4.0.1 ([#30](https://github.com/lanthoor/spendly/pull/30))

---

## [0.9.3] - 2026-04-03

### Changed
- feat: improve mutual fund investment category detection ([#20](https://github.com/lanthoor/spendly/pull/20))
- chore(deps): bump actions/checkout from 6.0.1 to 6.0.2 ([#21](https://github.com/lanthoor/spendly/pull/21))
- chore(deps): bump github/codeql-action from 4.31.9 to 4.35.1 ([#24](https://github.com/lanthoor/spendly/pull/24))
- chore(deps): bump androidx.biometric:biometric from 1.4.0-alpha05 to 1.4.0-alpha06 ([#26](https://github.com/lanthoor/spendly/pull/26))
- chore(deps): bump androidx.core:core-ktx from 1.17.0 to 1.18.0 ([#23](https://github.com/lanthoor/spendly/pull/23))
- chore(ci): release preparation pipeline ([#28](https://github.com/lanthoor/spendly/pull/28))

---

## [0.9.2-beta] - 2026-03-24

### Added
- Added heuristic SMS account matching to improve account auto-selection from sender/body hints
- Added SMS deduplication across realtime processing and historical scans using strict and semantic fingerprint checks

### Changed
- Improved Scapia/Federal SMS parsing for transaction type detection, account hint extraction, and merchant parsing
- Improved SMS category inference with rule-based keyword scoring and deterministic fallback behavior
- Bumped app version to `0.9.2-beta` with `versionCode` 92
- Updated release metadata across build config and documentation

---

## [0.9.1-beta] - 2026-03-23

### Changed
- Bumped app version to `0.9.1-beta` with `versionCode` 91
- Updated release metadata across build config, docs, and Play release notes

---

## [0.9.0-beta] - 2026-03-22

### Changed
- Bumped app version to `0.9.0-beta` with `versionCode` 90
- Updated release metadata across build config, docs, and Play release notes

---

## [0.8.0-beta] - 2025-12-22

### Added
- Track expenses and income with categories, accounts, notes, and timestamps
- Attach receipts (photos or PDFs) to transactions
- SMS auto-detection for Indian banks and UPI with toggle control in settings
- Interactive pie chart showing spending breakdown by category with tap interactions
- Line chart for income/expense trends over time with interactive tap popups
- View analytics for financial year, or calendar year
- Create custom accounts (Bank, Card, Wallet, Cash, Loan, Investment)
- Track balance and transaction history per account
- 19 predefined categories with for expenses and income
- Set monthly budgets by category with 75%/100% notification thresholds
- Set up daily, weekly, or monthly recurring transactions with auto-creation
- Export all data to JSON format (includes receipts as Base64)
- Import data from JSON backup with validation
- Biometric app lock with configurable timeout (immediate, 1min, 5min, 15min)
- Light/Dark/System theme support
- Dashboard with month/year selector and financial summary
- Filter transactions by date range, category, and account
- Material 3 design with adaptive layouts
- Fast app startup (500-800ms) with parallel data loading
- Optimized chart rendering at 60 FPS

---

## Links

- **Repository**: https://github.com/lanthoor/spendly
- **Issues**: https://github.com/lanthoor/spendly/issues

---

[2027.1.3]: https://github.com/lanthoor/spendly/releases/tag/v2027.1.3
[2027.1.2]: https://github.com/lanthoor/spendly/releases/tag/v2027.1.2
[2027.1.1]: https://github.com/lanthoor/spendly/releases/tag/v2027.1.1
[1.5.0]: https://github.com/lanthoor/spendly/releases/tag/v1.5.0
[1.4.0]: https://github.com/lanthoor/spendly/releases/tag/v1.4.0
[1.3.0]: https://github.com/lanthoor/spendly/releases/tag/v1.3.0
[1.2.0]: https://github.com/lanthoor/spendly/releases/tag/v1.2.0
[1.1.0]: https://github.com/lanthoor/spendly/releases/tag/v1.1.0
[1.0.0]: https://github.com/lanthoor/spendly/releases/tag/v1.0.0
[0.11.0]: https://github.com/lanthoor/spendly/releases/tag/v0.11.0
[0.10.0]: https://github.com/lanthoor/spendly/releases/tag/v0.10.0
[0.9.9]: https://github.com/lanthoor/spendly/releases/tag/v0.9.9
[0.9.8]: https://github.com/lanthoor/spendly/releases/tag/v0.9.8
[0.9.7]: https://github.com/lanthoor/spendly/releases/tag/v0.9.7
[0.9.6]: https://github.com/lanthoor/spendly/releases/tag/v0.9.6
[0.9.5]: https://github.com/lanthoor/spendly/releases/tag/v0.9.5
[0.9.4]: https://github.com/lanthoor/spendly/releases/tag/v0.9.4
[0.9.3]: https://github.com/lanthoor/spendly/releases/tag/v0.9.3
[0.9.2-beta]: https://github.com/lanthoor/spendly/releases/tag/v0.9.2-beta
[0.9.1-beta]: https://github.com/lanthoor/spendly/releases/tag/v0.9.1-beta
[0.9.0-beta]: https://github.com/lanthoor/spendly/releases/tag/v0.9.0-beta
[0.8.0-beta]: https://github.com/lanthoor/spendly/releases/tag/v0.8.0-beta
