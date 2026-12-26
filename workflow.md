Fork maintenance and customization workflow for morphe-patches

Goal
- First fetch upstream and update my code i noticed now they pushed right now.
- Apply my preferred YouTube and YouTube Music defaults.
- Release from my fork without requiring MorpheApp private secrets.

Repository setup
1. Ensure taking pull from remotes:
   - origin: my fork
   - upstream: https://github.com/MorpheApp/morphe-patches.git
2. Sync and prepare main locally (do not push main yet):
   - git fetch upstream --tags
   - git fetch origin --tags
   - Some older tag names point to different commits on upstream and origin. If a fetch reports
     `would clobber existing tag`, do not use `--force`, delete tags, or rewrite the fork's existing
     remote tags. Inspect the reported names and preserve origin's established tags.
   - Verify that both main branch refs and the new stable upstream tag were fetched despite any old
     tag collisions. For this update, compare `git rev-parse upstream/main` with
     `git ls-remote upstream refs/heads/main`, and inspect `git show v2.5.0 --no-patch` against
     `git ls-remote upstream refs/tags/v2.5.0` (including the peeled `^{}` ref for annotated tags).
     If needed, fetch the branch with `git fetch upstream main --no-tags` and a missing new tag with
     `git fetch upstream tag v2.5.0`; fetch origin's branch with `git fetch origin main --no-tags`.
   - git checkout main
   - git merge --ff-only origin/main   (pick up the last `chore: Release` commit made by CI)
   - git merge upstream/main           (a plain merge is required; --ff-only fails because the fork carries its own commits)
   - Resolve conflicts, verify the defaults below, and update CHANGELOG.md and this file as needed.
   - Commit the merge and any defaults fixes before continuing.
3. Push upstream's new stable tags to the fork BEFORE pushing main:
   - git tag --merged main | grep -v -- "-dev" | sort -V   (compare against `git ls-remote --tags origin`)
   - PowerShell equivalent: `git tag --merged main --sort=version:refname | Where-Object { $_ -match '^v\d+\.\d+\.\d+$' }`
   - git push origin vX.Y.Z ...
   - Why: semantic-release derives the next version from the newest stable tag present on origin.
     Without upstream's tags the fork would re-release an already-used upstream version number and
     the release notes would replay every upstream commit since the fork's last tag.
   - Never push the `-dev` prerelease tags; the fork only releases from `main`.
4. After the missing stable tags are present on origin, push the prepared main branch:
   - git push origin main
   - This push starts the fork release workflow. Do not push main before step 3.

Recurring merge conflicts (and how they are resolved)
- `.github/workflows/release.yml` — keep the fork's `github.repository == 'MorpheApp/morphe-patches'` +
  `env.<SECRET> != ''` guards, take upstream's action version bumps.
  Add `continue-on-error: true` to the `Attest` step so transient Sigstore transparency log (Rekor) 404
  propagation issues do not fail the release run after release assets have already been published.
- `CHANGELOG.md` — take upstream's side, but keep the fork's own most recent `## [x.y.z]` section
  (upstream does not have it) and place it in date order below upstream's new sections. Then prepend
  a fresh `# Unreleased` section describing the fork changes; semantic-release prepends the generated
  notes above it, and a follow-up `chore: Fold fork notes ... [skip ci]` commit merges the two.
- `README.md`, `patches-list.json`, `patches-bundle.json` — take upstream's side; all three are
  regenerated during the release.
- `gradle.properties` — take upstream's `version`; `gradle-semantic-release-plugin` bumps it anyway.
- Source/string conflicts — keep upstream's identifiers and structure, re-apply only the fork's
  default values and display text. For the current downloader use `morphe_download_mode = DEFAULT`,
  `morphe_external_downloader_overlay_button = TRUE`, and the `com.video.fun.app` package default.
  The old `morphe_external_downloader` and `morphe_external_downloader_action_button` settings are
  deprecated migration keys; do not restore them as active settings or change their FALSE defaults.
- `.releaserc` vs `.releaserc.js` — upstream ships `.releaserc` (JSON); the fork **deleted** it and
  ships `.releaserc.js` instead so the backmerge plugin can be added conditionally. A plain merge
  keeps the deletion silently as long as upstream leaves `.releaserc` untouched. If upstream ever
  edits `.releaserc`, git raises a modify/delete conflict: keep the deletion (`git rm .releaserc`)
  and port the upstream change into `.releaserc.js` by hand. cosmiconfig prefers `.releaserc` over
  `.releaserc.js`, so the two files must never exist at the same time.

Local build verification
- `./gradlew build -PnoProguard` needs a token with the `read:packages` scope to resolve
  `app.morphe.patches` from `https://maven.pkg.github.com/MorpheApp/registry`:
  `export GITHUB_ACTOR=atanuroy22; export GITHUB_TOKEN=<PAT with read:packages>`
- The default `gh auth token` does not carry `read:packages`, so a local build fails at
  `settings.gradle.kts` plugin resolution. CI builds fine with its own `GITHUB_TOKEN`;
  when no scoped PAT is available, rely on the release workflow run for build verification.

Global patch behavior
- Disable environment check warning at the top of `check(Activity context)` in
  `extensions/shared/library/src/main/java/app/morphe/extension/shared/checks/CheckEnvironmentPatch.java`
  (note the path: `extensions/shared/`, not `extensions/shared-youtube/`):
  // Environment checks disabled.
  Check.disableForever();
  if (context != null) {
      return;
  }
- As of upstream v1.41.0 the nag screen is also permanently disabled upstream
  ("FIXME: Nag screen is permanently turned off"), so the fork edit is now belt-and-braces.
  Keep it anyway - it costs nothing and survives if upstream re-enables the dialog.

YouTube defaults to enforce
1. MORPHE Youtube package name
   - Set MORPHE_YOUTUBE_PACKAGE_NAME to com.google.android.apps.youtube.kids in morphe-patches\patches\src\main\kotlin\app\morphe\patches\youtube\misc\gms\Constants.kt
   - Note: upstream v2.8.0 added `fixMicroGPackageName()` in
     `patches/src/main/kotlin/app/morphe/patches/shared/misc/gms/MicroGSupportPatch.kt` to prepend
     `app.morphe.` to non-original package names for Morphe MicroG 8.0. The fork overrides
     `fixMicroGPackageName` to return `packageName` unchanged (and updates
     `patches/src/test/kotlin/app/morphe/patches/shared/misc/gms/FixMicroGPackageNameTest.kt`)
     so the configured package names are preserved. Note that Morphe MicroG 8.0 / stream spoofing
     upstream expects the `app.morphe.` prefix if using Morphe's MicroG 8.0 API spoofing.

2. External downloader
   - Disable Override download action button. morphe_download_mode = DownloadMode.DEFAULT
   - Enable show external download button.(morphe_external_downloader_overlay_button = true)
   - Set default package name to com.video.fun.app (morphe_external_downloader_name).
   - Note: upstream v1.48.0 refactored downloads into `morphe_download_mode` (DEFAULT | IN_APP | EXTERNAL)
     and `morphe_external_downloader_overlay_button`. The fork keeps `DOWNLOAD_MODE = DownloadMode.DEFAULT`
     and sets `EXTERNAL_DOWNLOADER_OVERLAY_BUTTON = true` and `EXTERNAL_DOWNLOADER_PACKAGE_NAME = "com.video.fun.app"`.
   - Keep the deprecated `morphe_external_downloader` and `morphe_external_downloader_action_button`
     migration keys at their upstream FALSE defaults; they no longer control the current UI.

3. Player
   - Enable hide endscreen cards button.(morphe_hide_end_screen_cards = true)
   - Enable hide end screen suggested video button.(morphe_hide_end_screen_suggested_video = true)

4. Video
   - Enable remember video quality changes.(morphe_remember_video_quality_last_selected = true in SharedYouTubeSettings.java; moved upstream v2.2.0 from Settings.java)
   - Enable remember playback speed changes.(morphe_remember_playback_speed_last_selected = true)
   - Enable advanced video quality menu.(morphe_advanced_video_quality_menu = true)
   - Enable remember shorts quality changes.(morphe_remember_shorts_quality_last_selected = true)

5. General and navigation
   - Set default app name to custom preset index 2.
   - Set custom name entry 2 to Premium Youtube.
   - Set default header logo to Premium.(morphe_header_logo = HeaderLogo.PREMIUM)
   - Set default app icon style to Original.

6. Shorts
   - Enable hide shorts on home feed button by default.(morphe_hide_shorts_home = true)

7. Seekbar
   - Enable slide to seek.(morphe_slide_to_seek = true)
   - Enable tap to seek.(morphe_tap_to_seek = true)

8. Feed
   - Disable hide mix playlists button by default.
   - Disable hide 'you may like' section button by default.(morphe_hide_you_may_like_section = false)
   - Disable hide 'notify me' button by default.(morphe_hide_notify_me_button = false)
   - Disable hide 'show more' button by default.(morphe_hide_show_more_button = false)
   - (Obsolete) `morphe_hide_latest_posts` no longer exists upstream - the setting was removed,
     so there is nothing to enforce. Kept here only so the item is not re-added by mistake.
   - Enable hide YouTube Doodles button by default.(morphe_hide_youtube_doodles = true)

9. Swipe controls
   - Enable swipe to change videos.(morphe_swipe_change_video = true)
   - Enable brightness gesture.(morphe_swipe_left_zone = SwipeZoneAction.BRIGHTNESS)
   - Enable volume gesture.(morphe_swipe_right_zone = SwipeZoneAction.VOLUME)
   - Enable auto-brightness gesture.(morphe_swipe_lowest_value_enable_auto_brightness = true)
   - Note: upstream v1.40.0 replaced the `morphe_swipe_brightness` / `morphe_swipe_volume` /
     `morphe_swipe_speed` booleans with the three zone enums `morphe_swipe_left_zone` /
     `morphe_swipe_right_zone` / `morphe_swipe_top_zone` (`SwipeZoneAction` = OFF | VOLUME |
     BRIGHTNESS | SPEED). Leave the top zone OFF.

10. Miscellaneous
   - (Obsolete) `morphe_announcements` was removed upstream as of v2.2.0 - the entire announcements patch and setting were deleted, so there is nothing to enforce. Kept here only so the item is not re-added by mistake.
   - Keep its replacement update notice disabled: `morphe_patches_update_notice = UpdateNoticeType.OFF`
     (`SharedSettings.PATCHES_UPDATE_NOTICE`). Do not restore the removed announcements setting.

11. Settings entry name (upstream v1.41.0)
   - Upstream added `morphe_settings_name` (SharedSettings.SETTINGS_NAME, default "DEFAULT") plus the
     `morphe_settings_name_*` strings, letting the user rename the settings entry at runtime.
   - Leave the default at "DEFAULT": it falls back to `morphe_settings_title`, which the fork already
     overrides to `Extra Settings`. No fork change is needed for this feature.

12. About
   - Hide the About section inside Premium Settings/Extra settings. ("About" button located above "Ads" button.i want to hide the button because it is not useful for me.)
   - In upstream v2.5.0, omit `PreferenceScreen.addAboutPreference(PreferenceScreen.MISCELLANEOUS)`
     from `patches/src/main/kotlin/app/morphe/patches/youtube/misc/settings/SettingsPatch.kt`.
     This replaces the old `preferences += NonInteractivePreference("morphe_settings_screen_00_about", ...)` block.
   - Keep the `NonInteractivePreference` import: the settings new-indicator days and clear controls use it.
   - Preserve upstream's About toolbar drawables (`morphe_settings_screen_about.xml` and
     `morphe_settings_screen_about_bold.xml`) and `*PreferenceScreen.screenIconFiles` in `copyResources`.

YouTube Music defaults to enforce
1. YT Music package name
   - Set targetPackage and morphe_custom_music_package_name to app.revanced.android.apps.youtube.music in morphe-patches\patches\src\main\kotlin\app\morphe\patches\music\misc\gms\Constants.kt  and morphe-patches\extensions\youtube\src\main\java\app\morphe\extension\youtube\settings\Settings.java respectively.
   - Note: upstream v1.40.0 renamed `morphe_music_package_name` (MORPHE_MUSIC_PACKAGE_NAME) to
     `morphe_custom_music_package_name` (CUSTOM_MUSIC_PACKAGE_NAME) and changed its default to "".
     The old key survives only as DEPRECATED_MORPHE_MUSIC_PACKAGE_NAME for migration.

2. General
   - Set custom branding entry 2 to YT Music Premium.
   - Set default icon style to Original.

Crowdin-pull-push workflow
1. Disable pull and push completely in crowdin_pull.yml and crowdin_push.yml.
2. Do NOT use `on: []` - GitHub rejects an empty trigger list as an invalid workflow file and
   creates a failed run on every push. Use instead:
     on:
       workflow_dispatch:
   plus `if: false` on every job, which is valid YAML, never triggers automatically and does
   nothing even if someone dispatches it manually.

Expected files to modify
- SharedYouTubeSettings.java
- Settings.java
- strings.xml
  - `values/youtube/strings.xml`: `morphe_custom_branding_name_entry_2` = `Premium Youtube`,
    `morphe_custom_branding_name_entry_3` = `YT Premium`, `morphe_header_logo_entry_4` = `Premium`,
    `morphe_show_settings_button_type_summary` (`Extra Settings`), `morphe_queue_flyout_title`,
    `morphe_queue_type_entry_3`, `morphe_queue_type_entry_4`, `morphe_queue_manager_playlist_title`.
  - `values/shared/strings.xml`: `morphe_settings_title` = `Extra Settings`,
    `morphe_settings_import_reset`, `morphe_settings_search_idle_description`,
    `morphe_settings_name_title`, `morphe_show_menu_icons_title`, `morphe_language_title`,
    `morphe_pref_import_export_summary`, `morphe_settings_about_update_hint`,
    `morphe_debug_toast_on_error_title`, `morphe_debug_toast_on_error_user_dialog_message`,
    `morphe_debug_export_logs_summary`.
  - `values/shared-youtube/strings.xml`: Android VR and web sign-in `Premium Youtube` messages.
  - `values/music/strings.xml`: `morphe_custom_branding_name_entry_2` = `YT Music Premium`,
    `morphe_custom_branding_name_entry_3` = `Music Premium`, `morphe_header_logo_entry_2` = `Premium`.
  - `morphe_settings_submenu_title` was removed upstream; do not recreate it. Keep Premium Settings display text where the current resources still use it.
- MicroGSupportPatch.kt & FixMicroGPackageNameTest.kt (preserve configured package names without forced `app.morphe.` prefix)
- CustomBrandingPatch.java (extensions/shared-youtube/.../patches/CustomBrandingPatch.java -
  getDefaultAppNameIndex() = 2 and getDefaultIconStyle() = BrandingTheme.ORIGINAL)
- BaseCustomBrandingPatch.kt (patches/src/main/kotlin/app/morphe/patches/shared/layout/branding/BaseCustomBrandingPatch.kt -
  set DEFAULT_ICON_STYLE_NAME = ORIGINAL_USER_ICON_STYLE_NAME so patch-time default launcher icon and manifest alias resolve to Original)
- Constants.kt
- CheckEnvironmentPatch.java (extensions/shared/library/...)
- SettingsPatch.kt (YouTube - remove the About preference)
- .releaserc.js

Release process from fork
1. Commit using semantic-release trigger format (example):
   build(Needs bump): set preferred defaults
2. Push missing upstream stable tags first, then push main on the fork as described above.
3. GitHub Actions release workflow should:
   - Build patches.
   - Publish release assets using GITHUB_TOKEN.
   - Fetch tags before semantic-release so the release notes and version detection see the full tag history.
   - Preserve the existing fork signing setup and `morphe-signing.pub`. The release can use the fork's
     configured signing material without any MorpheApp private secrets. Keep the manifest's `public_key`
     matched to the key that signs the bundle.
   - Skip website deploy and FCM steps when related secrets/vars are missing.
   - Skip the `@cleyrop-org/semantic-release-backmerge` plugin (configured dynamically in `.releaserc.js`) to avoid git merge conflicts with the outdated local `dev` branch.
4. Wait and fix until a successful release workflow run completes and a new stable release has assets.
5. Fetch origin and fast-forward local main to the CI-generated `chore: Release` commit.
   Verify that patches-bundle.json has the new version and points to that fork release's downloadable bundle.
   If fork notes remain under `# Unreleased`, fold them into the new release section in a
   `chore: Fold fork notes ... [skip ci]` commit and push it, then fetch/fast-forward again if needed.

Manager usage notes
1. Use this source URL in Morphe Manager:
   https://raw.githubusercontent.com/atanuroy22/morphe-patches/refs/heads/main/patches-bundle.json
2. Ensure the JSON includes:
   - version
   - download_url
   - signature_download_url (or empty if not used by your flow)
   - created_at
   - description
   - public_key (generated from morphe-signing.pub for the fork's signed bundle)
3. Keep that JSON updated for each release.

Important
- Do not run destructive git commands.
- Keep changes scoped to defaults only.
- Update CHANGELOG.md whenever behavior changes.
- Document and update this workflow.md file when necessary to keep the fork maintenance procedures up to date.

**NOW COMPLETE THE RELEASE PROCESS AND DONT STOP UNTIL A SUCCESSFUL RELEASE IS COMPLETED ,WAIT FOR NEW STABLE RELEASE IF GOT ANY PROBLEM FIX IT AND WAIT FOR FINAL RELASE AND PATCHES-BUNDLE.JSON IS UPDATED WITH THE NEW RELEASE**

**Do not delete this workflow.md file. If deleted on marge or any other case then restore this file after marge-Because this file is very important to me and it makes the workflow process easy and automate**
