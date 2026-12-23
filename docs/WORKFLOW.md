# Workflow

How changes get made in this repo, end to end: issue → change and its docs → build, unit tests and lint → open the PR → phone check and targeted instrumented tests while CI runs the whole suite → fresh review loop → merge. It applies to everyone, human or coding agent.

- **Outside contributors** work on a fork. Follow sections 1–4 and the [conventions](#conventions), skipping the parts marked **Maintainer**; [CONTRIBUTING.md](../CONTRIBUTING.md) is the short version. The **Maintainer** parts describe the maintainer's own setup: several agent sessions sharing one checkout and a test phone, and merging.
- **The maintainer's agent sessions** follow all of it. The maintainer has said yes, once and for all, to their creating issues, committing, pushing and merging reviewed PRs without asking. Everything else that touches the outside world or the phone's settings still needs a yes first (see [Phone](#3-phone)).

## 1. Track it

- Every change has a GitHub issue. An outside contributor's typo or small obvious fix may skip it. Use `enhancement` for features, `bug` for fixes and `documentation` for docs-only changes. Milestone work also references the milestone issue (M2 is #3, and so on).
- Put a short checklist in the issue body. Comment on milestone issues when a part lands.
- Work on a branch, never directly on `main`. Never push to `main` either: changes reach it only by merging a reviewed PR.
- **Maintainer: work in your own git worktree.** Several sessions often run at once, and `~/dev/ThreefoldLauncher` is shared, so don't edit or build there:
  ```bash
  R=~/dev/ThreefoldLauncher
  git -C $R fetch -q origin
  git -C $R worktree add <scratch-dir>/wt-<short-name> -b <short-name> origin/main
  cp $R/local.properties <scratch-dir>/wt-<short-name>/
  ```
  Then edit, build, commit and push inside that worktree. In Claude Code the working directory doesn't carry over between Bash calls when it's outside the session's folders, so start every command with `cd <scratch-dir>/wt-<short-name> &&`. Otherwise `./gradlew`, `adb install` and `gh` silently act on the shared checkout. Use the session's scratchpad for `<scratch-dir>`, since files placed there aren't in the repo.
- **Maintainer: never touch another session's work.** Files you didn't change, other branches and uncommitted changes in the shared checkout all belong to someone else. Don't stage, commit, revert, stash or check them out. If `git status` shows changes you didn't make, leave them alone, and tell the maintainer, and the session if your tools can reach it (in Claude Code, `ListAgents` then `SendMessage` to its name).

## 2. Build and test

Every step here is required. The only exception: a docs-only change, one that touches only files CI ignores (Markdown, `docs/`, `LICENSE`, issue templates; see the CI bullet in § 4), skips the build, unit tests, lint, instrumented tests and the phone check. It still follows the order below: open the PR once the docs are done, and merge only after a clean § 5 review.

**Order.** The emulator suite is the slow step, and CI runs all of it on every PR that touches the app or the build, so start CI as early as possible and let it run the suite:

1. Make the change and update the docs it affects (§ 4). If it touches the UI, check it against [DESIGN.md § Do and don't](DESIGN.md#do-and-dont) as you go, before review does. Build, unit tests and lint locally.
2. Once they pass, commit, push and open the PR (§ 4), with the checks still running left unticked. CI's emulator job starts now if the change touches the app or the build.
3. While CI runs, check on the phone (§ 3). Locally, run only the instrumented tests you're writing or that cover what you changed, not the whole suite (except in the cases the instrumented-tests rule below lists).
4. Tick each check in the PR body as it passes. The PR is ready to merge when every CI job that runs is green, the emulator job included (and the local full run, where the instrumented-tests rule below asks for one), the phone check is done (where a phone is available), and the § 5 review says "No findings."

The build uses Android Studio's bundled JDK 21, which isn't on the PATH by default:

```bash
export JAVA_HOME="$HOME/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew testDebugUnitTest assembleDebug lintDebug
```

- All three must pass: unit tests, a debug build and lint. Lint must report **0 errors**.
- One lint warning is known and intended: `kotlinx-coroutines-test` is pinned to 1.10.2 to match the resolved `kotlinx-coroutines-core`.
- Fix any other warning. Lint flags Compose pitfalls such as `NonObservableLocale`, `LocalContextResourcesRead` and `ModifierParameter`.
- The APK is at `app/build/outputs/apk/debug/app-debug.apk`.
- **Instrumented tests, required:** CI's emulator job runs the whole suite on every PR that touches the app or the build, pure logic included, and it must pass before merging. Every test must pass, and none may be skipped or ignored to get there. Locally, run only the tests you're writing or that cover your change, one class at a time (outside the sandbox in Claude Code):
  ```bash
  scripts/emulator.sh test -Pandroid.testInstrumentationRunnerArguments.class=app.threefoldlauncher.home.HomeScreenTest
  ```
  Run `scripts/emulator.sh test` with no class (the whole suite) locally in these cases, and say in the PR that you did:
  - to reproduce a failure in CI's emulator job;
  - when the PR changes `scripts/emulator.sh`, which CI's job doesn't use (it runs Gradle directly);
  - when the change isn't docs-only but CI skips its emulator job, which runs only when `app/`, `gradle/`, the Gradle files or `ci.yml` change; here the local run stands in for the job;
  - optionally, while a first-time contributor's CI run waits for the maintainer's approval (§ 4), for a sooner result.

  If you have no local AVD, `./gradlew pixel9Api36DebugAndroidTest --rerun` runs the tests on a Gradle managed device instead, with the same `-Pandroid.testInstrumentationRunnerArguments.class=…` for one class; check its report, since a dropped emulator can still end in a successful build. Never run them on the phone: they wipe the app's data, and the build refuses to. See [TESTING.md](TESTING.md) for what they cover and how to add one. They don't replace the phone check.
- **New behaviour comes with its test** (see [Conventions](#conventions)). A PR that adds or changes something a user would notice adds or updates an instrumented test in the same PR.
- **A bug fix comes with a regression test** whenever a test can reproduce the bug: one that fails without the fix and passes with it, in the same PR. Use the fastest layer that shows the bug (see [TESTING.md](TESTING.md#regression-tests)). Make it fail first, by reverting the fix or pinning the old dependency, and say in the PR body that you did. If no test can reproduce the bug (a race with system UI, a hardware quirk), say why in the PR body instead. For a bug fix, this regression test is the test the change needs: it doesn't also need an instrumented test unless the bug only shows in the app or its UI.
- **After every fix** during review, run the unit tests and lint before pushing, plus any instrumented test that covers the fix; CI reruns the whole suite (where § 2's instrumented-tests rule asks for a local full run, rerun it too).

## 3. Phone

The app targets any Android 15+ phone. Don't make code depend on one: use the standard Android APIs, treat vendor-specific ones as optional extras, and read sizes from the screen rather than hard-coding them.

Check how the change looks and feels on a real Android 15+ phone if you have one, and say in the PR whether you did. Never run the instrumented tests on it (see § 2).

The rest of this section is **Maintainer** only. The maintainer's test device is a Galaxy S26 Ultra on Android 17 (API 37), connected with wireless adb.

```bash
ADB=~/Library/Android/sdk/platform-tools/adb
```

Shell variables don't survive between separate Claude Code Bash calls. Set `ADB` and `C` in the same command as the adb calls that use them, or chain everything with `&&`.

- **adb version:** platform-tools must be 37 or newer. Pairing with Android 17 fails with `protocol fault` on version 35.
- **Sandbox:** in Claude Code, adb needs network access, so run adb commands outside the sandbox (`dangerouslyDisableSandbox`). Inside the sandbox you get `No route to host` or a failed pairing.
- **Finding the phone:** the IP and port change whenever Wi-Fi changes or wireless debugging restarts. Find the current address with mDNS rather than asking:
  ```bash
  C=$($ADB mdns services | awk '/_adb-tls-connect/ {print $3; exit}')
  $ADB connect $C
  ```
  If nothing shows up, wireless debugging is off. Ask the maintainer to turn it on in **Developer options → Wireless debugging**. A new pairing is only needed if the Mac was never paired or the pairing was revoked. In that case, ask for the six-digit code and pair with `$ADB pair <ip>:<pairing-port> <code>`. `mdns services` also lists the pairing port.
- **The phone is shared too.** Other sessions may be testing their build on it. Before any `adb install` (including the post-merge one), message the other sessions on this repo the same way as above (`ListAgents`, then `SendMessage`), say what you're installing, and wait for them to be free. If no other session is running on this repo, go ahead. If one doesn't answer, ask the maintainer. Tell them when you're done.
- **Install and launch:**
  ```bash
  $ADB -s $C install -r app/build/outputs/apk/debug/app-debug.apk
  $ADB -s $C shell input keyevent KEYCODE_HOME
  ```
- **Look before judging:** first check that the phone is unlocked:
  ```bash
  $ADB -s $C shell dumpsys window | grep isKeyguardShowing
  ```
  If it says `true`, ask the maintainer to unlock it. Never try to get past the lock screen. Then take and read a screenshot:
  ```bash
  $ADB -s $C exec-out screencap -p > "$TMPDIR/shot.png"
  sips -Z 1560 "$TMPDIR/shot.png" --out "$TMPDIR/shot-small.png"
  ```
  Keep screenshots outside the repo (as above, or the session scratchpad) so a commit can't pick them up. The S26 Ultra's screen is 1440×3120, and the scaled image is roughly ÷2. Convert coordinates back before tapping.
- **Driving the UI:** `input tap x y`, `input swipe x1 y1 x2 y2 ms` (page swipes) and `input swipe x y x y 900` (long-press) are fine inside Threefold.
- **Crashes:** after installing, check `$ADB -s $C logcat -d -b crash | tail`.
- **Don't change the phone without asking.** That covers system and developer settings (for example `svc power stayon`), widget settings, and data in other apps. If a check opens another app's settings screen, back out with Cancel or Back.
- Some things only the maintainer can judge: swipe feel, haptics, how a widget looks in daylight. Ask them to try those, with a short list of what to check.

## 4. PR

- **Docs:** update the docs the change affects, in the same PR. A PR that changes behaviour without its docs isn't done.

  | When the change touches | Update |
  | --- | --- |
  | Anything a user would notice: a feature, a permission, network use | [README.md](../README.md) (features, permissions and privacy) |
  | A permission, network use, or data the app keeps or sends | [PRIVACY.md](../PRIVACY.md), the privacy policy (linked from About), and the form answers in [store/README.md](store/README.md#app-content-answers) |
  | Look, layout, type, colour, motion or copy | [DESIGN.md](DESIGN.md) |
  | Scenes: model, rules, signals, override, UI | [SCENES.md](SCENES.md) |
  | Tests, the emulator script or test setup | [TESTING.md](TESTING.md) |
  | The process, conventions, or where code lives (new package, moved files) | this file |
  | Agent rules | [AGENTS.md](../AGENTS.md) |
  | Contributor setup or requirements | [CONTRIBUTING.md](../CONTRIBUTING.md) |

  Docs describe how things work now, not plans; keep plans in issues. There are two exceptions: [SCENES.md § Later](SCENES.md#later), a short list of rule ideas, and [DESIGN.md § Known gaps](DESIGN.md#known-gaps), the rules of Do and don't the app doesn't meet yet, each with its open issue.
- **Commits:** small and descriptive (what changed and why), ending with `Part of #N` or `Closes #N` when there's an issue.
- **Maintainer: no AI attribution, ever.** No `Co-Authored-By: Claude` and no "Generated with Claude", in commits, PR bodies or anywhere else.
- **Push and open the PR** as soon as the change and its docs are done and, unless only docs changed, the build, unit tests and lint pass (§ 2), without waiting for the emulator run or the phone check:
  ```bash
  git push -u origin <branch>
  gh pr create -B main -H <branch> -t "…" -b "…"
  ```
  From a fork, `origin` is your fork, and the PR goes to this repo:
  ```bash
  gh pr create -R alejandrosanchezcabana/ThreefoldLauncher -B main -H <your-user>:<branch> -t "…" -b "…"
  ```
  The body says what changed, how it was checked (unit tests, lint and the instrumented suite, each with its result, and whether it was checked on the phone), whether the docs were updated, and what's left. Checks still running are left unticked and ticked when they pass. For a change to the UI, it also names the Do and don't rules the change touches and says it keeps them, and lists any [known gap](DESIGN.md#known-gaps) it closes. It links the issue when there is one, and follows the [PR template](../.github/pull_request_template.md).
- **CI:** GitHub Actions ([`.github/workflows/ci.yml`](../.github/workflows/ci.yml)) runs unit tests, the debug build and lint, an unsigned release bundle (`bundleRelease`, with R8) and `lintRelease`, plus the instrumented suite on an API 36 emulator, on every PR and every push to `main`, and weekly on `main`. It skips a change only when every changed file is Markdown, under `docs/`, `LICENSE` or an issue template (the workflow's `paths-ignore`). On a PR that changes no app code or build files (`app/`, `gradle/`, the Gradle scripts and properties, the wrapper, `ci.yml`), the emulator job shows as skipped. Otherwise every job that runs must be green before merging: the run takes a few seconds to appear after a push, so wait until `gh pr checks <N> -R alejandrosanchezcabana/ThreefoldLauncher` lists the jobs, then add `--watch`. "No checks reported" right after a push means not queued yet, not "no CI", except on a docs-only PR, which gets no checks, and on a PR from a fork contributor who has no merged PR yet: until their first PR is merged, every run on their PRs, each push included, waits until the maintainer approves it (§ 2 says when the contributor can run the suite locally meanwhile). When the emulator job fails, its "List the failed tests" step and the run's summary page name each failed test with its message. Failed runs keep their full reports as artifacts. CI doesn't replace the phone check.

## 5. Review loop

The maintainer reviews outside contributors' PRs. **Maintainer:** every PR from an agent session is also reviewed by a **fresh subagent**, not from memory of why the code was written.

- **Prompt:** give it the branch and `git -C ~/dev/ThreefoldLauncher fetch -q origin && git -C ~/dev/ThreefoldLauncher diff origin/main...origin/<branch>` (the local `main` in the shared checkout may be stale), describe what the PR does, and list the risky areas to check. Ask it to check that the docs match the change (§ 4), and that a bug fix has a regression test that fails without the fix (§ 2). For a change to the UI, ask it to check every changed line against [DESIGN.md § Do and don't](DESIGN.md#do-and-dont) and report each break as a finding, including one that copies a known gap. Also ask it to check that a gap the change fixes has its line removed, and that no gap line was added to excuse the change itself. Ask it to scope strictly to the changed files and lines and to modify nothing. Ask for only real problems as `file:line` + scenario + fix, or exactly "No findings."
- **Fix and repeat:** fix what it finds, run the tests again (§ 2), push, and run **another** fresh review on the updated diff. Repeat until a pass says "No findings."
- **Re-test:** if the fixes change behaviour on the phone, install and look again.
- **Outside the diff:** if something outside the diff looks wrong, ask the maintainer whether to fold it in, split it out or leave it. Don't fix it silently.

## 6. Merge

**Maintainer** only. PRs are squash-merged. Merge from outside any checkout, so `gh` doesn't try to switch the shared folder (or your worktree) to `main`. Then remove your worktree and its branch:

```bash
cd <scratch-dir>
gh pr merge <N> -R alejandrosanchezcabana/ThreefoldLauncher --squash --delete-branch --subject "<title> (#N)" --body "<one line>"
git -C ~/dev/ThreefoldLauncher worktree remove <scratch-dir>/wt-<short-name>
git -C ~/dev/ThreefoldLauncher branch -D <short-name>
```

Then install the merged build on the phone, and update or close the issue. Build it from a fresh detached worktree of `main`, and remove that worktree afterwards:

```bash
git -C ~/dev/ThreefoldLauncher fetch -q origin
git -C ~/dev/ThreefoldLauncher worktree add --detach <scratch-dir>/wt-main origin/main
# copy local.properties, build, install
git -C ~/dev/ThreefoldLauncher worktree remove --force <scratch-dir>/wt-main
```

## Release

**Maintainer** only. Play takes an Android App Bundle signed with the upload key; Play App Signing keeps the key that signs what users install. Without the upload key, `bundleRelease` still builds, but unsigned, which Play refuses.

The upload key lives outside the repo (`*.jks` and `*.keystore` are git-ignored anyway). Make it once, and back up the file and its passwords somewhere safe; if it's lost, Play support has to reset it:

```bash
mkdir -p ~/keys
keytool -genkeypair -v -keystore ~/keys/threefold-upload.jks -alias upload \
  -keyalg RSA -keysize 4096 -validity 10000
```

keytool makes a PKCS12 keystore, which has one password for both the store and the key, so it only asks for one. Use that password for both `threefoldUploadStorePassword` and `threefoldUploadKeyPassword` below.

Then point the build at it in `~/.gradle/gradle.properties`, never in the repo's `gradle.properties`. Give `storeFile` as an absolute path: a relative one is read from `app/`, and `~` isn't expanded.

```properties
threefoldUploadStoreFile=/Users/<you>/keys/threefold-upload.jks
threefoldUploadStorePassword=…
threefoldUploadKeyAlias=upload
threefoldUploadKeyPassword=…
```

In CI, the [Release workflow](../.github/workflows/release.yml) signs with four repository secrets instead (Settings → Secrets and variables → Actions):

| Secret | Value |
| --- | --- |
| `UPLOAD_KEYSTORE_BASE64` | the keystore file, base64-encoded: `base64 -i ~/keys/threefold-upload.jks \| pbcopy` |
| `UPLOAD_KEYSTORE_PASSWORD` | the keystore password |
| `UPLOAD_KEY_ALIAS` | `upload` |
| `UPLOAD_KEY_PASSWORD` | the same password (PKCS12, see above) |

The workflow writes the keystore outside the checkout, passes the rest to Gradle as `ORG_GRADLE_PROJECT_*` environment variables, and deletes the keystore when it's done. Anywhere else, set all four Gradle properties or none: the build stops if only some are there.

**Uploading to Play.** After signing, the workflow's second job uploads the bundle, R8's mapping and the [release notes](store/whatsnew/whatsnew-en-US) to Play's internal testing track, and testers get it without a click in Play Console. Moving a release on to closed testing or production is always done by hand in Play Console. The job signs in as a Google service account through Workload Identity Federation, so there's no key to store or leak. Until the two variables below exist, it's skipped. Set it up once:

1. In a Google Cloud project, with `gcloud` signed in, make the service account and let this repo's release tags, and nothing else, sign in as it (`1457670973` is the repo's ID, which survives a rename):
   ```bash
   P=<project-id>
   N=$(gcloud projects describe $P --format='value(projectNumber)')
   gcloud services enable androidpublisher.googleapis.com iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com --project $P
   gcloud iam service-accounts create play-upload --project $P
   gcloud iam workload-identity-pools create github --location global --project $P
   gcloud iam workload-identity-pools providers create-oidc threefold --project $P \
     --location global --workload-identity-pool github \
     --issuer-uri https://token.actions.githubusercontent.com \
     --attribute-mapping 'google.subject=assertion.sub,attribute.repository_id=assertion.repository_id' \
     --attribute-condition "assertion.repository_id == '1457670973' && assertion.ref.startsWith('refs/tags/v')"
   gcloud iam service-accounts add-iam-policy-binding play-upload@$P.iam.gserviceaccount.com --project $P \
     --role roles/iam.workloadIdentityUser \
     --member "principalSet://iam.googleapis.com/projects/$N/locations/global/workloadIdentityPools/github/attribute.repository_id/1457670973"
   ```
2. In Play Console → **Users and permissions**, invite `play-upload@<project-id>.iam.gserviceaccount.com`, for this app only, with the permissions to view app information and release to testing tracks. Leave production out.
3. In GitHub, under Settings → Secrets and variables → Actions → **Variables**, add:

   | Variable | Value |
   | --- | --- |
   | `PLAY_WORKLOAD_IDENTITY_PROVIDER` | `projects/<project-number>/locations/global/workloadIdentityPools/github/providers/threefold` |
   | `PLAY_SERVICE_ACCOUNT` | `play-upload@<project-id>.iam.gserviceaccount.com` |
   | `PLAY_RELEASE_STATUS` | Optional. `draft` while Play Console still shows the app itself as a draft, since Play then refuses anything else and you roll each release out by hand; delete it afterwards. |

**Versions come from tags.** A release is a `vMAJOR.MINOR.PATCH` tag on a commit of `main`, with MAJOR up to 209999 (so the code stays under Play's limit of 2100000000) and MINOR and PATCH below 100; `v0.0.0` doesn't count, since its code would be 0. A release build of a tagged commit takes its version name from the tag (`v1.2.3` is 1.2.3) and its version code from MAJOR·10000 + MINOR·100 + PATCH (`v0.1.0` is 100, `v1.2.3` is 10203). Play refuses a version code it has seen, so every release tag must be higher than the last. Debug builds, and release builds of an untagged commit, are version `dev` with code 1. The About screen shows the version and the commit a build comes from.

A release bundle signed with the upload key must come from a clean commit (no changes and no untracked files) with exactly one release tag: otherwise `bundleRelease` stops at `checkSignedRelease`, so two uploads can't share a version code or carry changes no commit has. Debug builds and release APKs, signed or not, build on any commit.

Release builds go through R8, which shrinks and renames the code and drops unused resources. Keep rules beyond the libraries' own go in `app/proguard-rules.pro`, and only for what R8 can't see is used, such as reflection. The bundle carries R8's mapping (`app/build/outputs/mapping/release/mapping.txt`), so Play turns crash stack traces back into names on its own.

Before cutting a release, update the [release notes](store/whatsnew/whatsnew-en-US) in a PR of their own or with the last change: the tagged commit's notes are the ones Play gets.

To cut a release, do everything in one fresh detached worktree of `main`, so the commit you check is the commit you tag. Copy `local.properties` into it, and remove the worktree once the bundle is on Play.

```bash
git -C ~/dev/ThreefoldLauncher fetch -q origin
git -C ~/dev/ThreefoldLauncher worktree add --detach <scratch-dir>/wt-release origin/main
cd <scratch-dir>/wt-release
```

1. **Check the release build on an emulator.** The instrumented tests and the phone check run on the debug build, which R8 doesn't touch, so check the commit before you tag it: a fix found after tagging needs a new tag. Build a signed APK with `./gradlew assembleRelease` and the upload key set (an emulator only installs a signed APK), uninstall the debug build first (the two are signed with different keys), then go through the app once and check `adb logcat -b crash`. Cover the home screen, search and the A-Z list, the News page with a refresh (feeds and pictures), the Widgets page, weather, the style sheet, a drawn and the follow-theme wallpaper, scenes, and notification dots.
2. **Tag the commit you checked and push the tag,** from the worktree, so a PR merged in the meantime doesn't slip in:
   ```bash
   git tag -a v0.1.0 -m "Threefold 0.1.0" HEAD
   git push origin v0.1.0
   ```
3. **Check that it reached Play.** Pushing the tag runs the Release workflow, which builds the bundle, checks its signature and uploads it to internal testing. Watch it with `gh run watch <run-id>`, taking the run ID from `gh run list -w Release`. If only the upload fails, fix the cause and re-run that job with `gh run rerun <run-id> --failed`; no new tag is needed.

   The run also keeps the bundle, with R8's mapping, as its `app-release-v0.1.0` artifact for 30 days. If the upload is skipped or can't be fixed, download it with `gh run download <run-id> -n app-release-v0.1.0` and upload it in Play Console by hand. Without the signing secrets the run fails, and you can build the bundle in the worktree instead and check its signature:
   ```bash
   ./gradlew bundleRelease
   jarsigner -verify app/build/outputs/bundle/release/app-release.aab
   ```
   jarsigner should print `jar verified.`. Warnings after it about the certificate are normal for a self-signed upload key. `jar is unsigned.` means the build didn't find the four properties. jarsigner exits 0 either way, so read what it prints.

## Conventions

- **Design:** follow [DESIGN.md](DESIGN.md) for palette, type, shapes, layout and copy. Its Do and don't is checked twice, while writing the change and in review (§ 2, § 5), with the same rules both times.
- **Pure logic in plain Kotlin objects with JVM unit tests.** Examples: `AppIndex`, `FavoritesOrder`, `WidgetIds`, `DotMatrix`, `TemperatureUnit`, `OpenMeteo` parsing, `FeedParser`, `News`, `Backup`. `org.json`, `kxml2` (XmlPullParser) and `kotlinx-coroutines-test` are available in tests.
- **Bugs get a regression test** that fails without the fix; for a bug fix it stands in for the instrumented test below. See [TESTING.md](TESTING.md#regression-tests).
- **Behaviour a user would notice gets an instrumented test.** A new store gets a case in `StoresTest`; a new home-screen flow gets one in `HomeScreenTest`. See [TESTING.md](TESTING.md).
- **Storage:** DataStore Preferences with a `ReplaceFileCorruptionHandler`, reads through `resilient()` (`data/Resilient.kt`), and writes that catch `IOException`. Never crash the home screen on storage errors.
- **Activity starts:** guard every one (`ActivityNotFoundException`, `SecurityException`). A launcher must not crash.
- **UI text:** comes from `strings.xml`, with a translation in every `values-<code>/strings.xml` ([Translations](../CONTRIBUTING.md#translations)), and goes through `cased()` with the look's `letterSpacing`, so the Industrial caps style applies everywhere. `LookTheme` provides the look to Material components too.
- **Default style:** Industrial, for both the clock and the look. Widgets keep 20dp rounded corners (`WIDGET_SHAPE`) in every look.
- **Shell:** in zsh, never name a variable `path`. It's tied to `$PATH` and breaks every command after it.

## Where things are

| Area | Path |
| --- | --- |
| Activity, add-widget and settings flows | `app/src/main/java/app/threefoldlauncher/MainActivity.kt` |
| Pager, Main page, search, A-Z rail, page fling, tag chips and the tag view, scene signals (clock, Android Auto, place tracking) | `home/` |
| App list, icons, app shortcuts | `apps/` |
| Favorites ordering | `favorites/` |
| Favorites storage and groups, scene logic and editors, location for place rules | `scenes/` (see [SCENES.md](SCENES.md)) |
| App tags: grouping, storage, tags sheet | `tags/` |
| Clock layouts, dot matrix, date and weather header | `clock/`, `weather/` |
| Now-playing strip and media session watching | `media/` |
| Notification dots listener | `notifications/` |
| Style enums, looks, theme, style picker | `style/` |
| Wallpapers: drawn designs, follow-theme live wallpaper, News blur, photo crop | `wallpaper/` |
| Widget host, row/page layout, picker and its search, previews, settings | `widgets/` |
| News page, feed parser, feed settings, background refresh | `news/` |
| Storage helpers (`resilient()`), settings export and import | `data/` |
| Brand colour scheme and theme, test tags, shared controls (button roles, `LookTextField`, `BrandSheet`) | `ui/` |
| Screenshots for the README and the store listing, and how to retake them | `docs/screenshots/` |
| Play Store listing: text, graphics and form answers | `docs/store/` |
| Instrumented tests, emulator script, CI's list of failed tests | `app/src/androidTest/`, `scripts/emulator.sh`, `scripts/failed-tests.py`, `docs/TESTING.md` |
| Open work and milestones | GitHub issues (milestones are #1–#5) |
