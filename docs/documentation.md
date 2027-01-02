<h1 align="center">🛠️ Morphe Desktop Documentation</h1>

This is the complete documentation for Morphe Desktop. Morphe desktop offers both a GUI and a CLI. The [GUI](#gui) is how most people will use it, with a powerful [CLI](#cli) underneath for power users and automation. This documentation covers both, plus common workflows. If you’re brand new, start with the [first-run guide](../README.md#first-run), then come back here.

Now that you've done your first run, let's dig deeper into how the magic happens and how to make it even better.

<h2 id="table-of-contents">📖 Table of contents</h2>

- [Prerequisites](#prerequisites)
- [Where Morphe stores its files](#where-files-stored)
- [GUI](#gui)
  - [The two modes](#gui-modes)
  - [The TopBar & Navigation Pill](#gui-window)
  - [Simple mode](#gui-simple)
  - [Expert mode](#gui-expert)
  - [Managing patch sources](#gui-expert-sources)
    - [Moving sources between Desktop and Manager](#gui-expert-sources-manager)
  - [Browsing patches & versions](#gui-expert-source)
  - [Signing key verification & trust](#gui-signing-trust)
  - [Custom app icons (Icon Studio)](#gui-icon-studio)
  - [Link handling ("open with")](#gui-expert-links)
  - [Your apps](#gui-your-apps)
  - [Batch patching](#gui-batch)
  - [APK download helpers](#gui-download-helpers)
  - [Settings](#gui-settings)
    - [Output file & naming](#gui-settings-output)
    - [Signing](#gui-settings-signing)
    - [Strip libs](#gui-settings-striplibs)
    - [Patched app runtime logs](#gui-settings-runtimelogs)
    - [Developer options](#gui-settings-developer)
    - [Notifications](#gui-settings-notifications)
    - [Storage & cache](#gui-settings-storage)
  - [Installing to a device](#gui-adb)
- [CLI](#cli)
  - [General flags](#general-flags)
  - [patch](#subcommand-1-patch)
  - [list-patches](#subcommand-2-list-patches)
  - [list-versions](#subcommand-3-list-versions)
  - [options-create](#subcommand-4-options-create)
  - [utility](#subcommand-5-utility)
    - [install](#utility-install)
    - [uninstall](#utility-uninstall)
    - [clear-cache](#utility-clear-cache)
    - [update](#utility-update)
  - [Value Types Reference](#value-types-reference)
- [Writing a download helper](#download-helper-protocol)
- [Building](#building)

<h2 id="prerequisites">🤝 Prerequisites</h2>

1. Java Runtime Environment 21 or above ([Azul Zulu JRE](https://www.azul.com/downloads/?version=java-21-lts&package=jre#zulu), [Temurin](https://adoptium.net/temurin/releases?version=21&os=any&arch=any) or [OpenJDK](https://jdk.java.net/archive/)).
2. Morphe Desktop jar file (morphe-desktop-*-all.jar). Download the latest from [here](https://github.com/MorpheApp/morphe-desktop/releases/latest).

   **Alternative: Homebrew (macOS/Linux).** Install [Homebrew](https://brew.sh), then run `brew install morphe`. Homebrew installs OpenJDK as a dependency. Run `morphe --help` to get started. See the [Morphe formula](https://formulae.brew.sh/formula/morphe).
3. If using CLI: Patches MPP file (patches-*.mpp). Download the latest Morphe official patch files from [here](https://github.com/MorpheApp/morphe-patches/releases/latest).
4. If using CLI: Desired app file (app.apk or app.apkm). Download your apk from [APK Mirror](https://www.apkmirror.com/).
5. [Optional] [Android Debug Bridge (ADB)](https://developer.android.com/studio/command-line/adb) If you want to install the patched APK file to your device directly from your computer.

<h2 id="where-files-stored">📂 Where Morphe stores its files</h2>

Morphe keeps its runtime data: cached patch files, logs, scratch space for patching, and the default signing keystore in a single **`morphe-data/`** folder. By default, this folder is created **next to the JAR** you run, so it survives upgrades and is easy to find. 
If that location isn't writable (e.g. running from an IDE, or from a read-only install path), Morphe falls back to **`~/morphe/`**. The startup logs print which one is in use (look for `Morphe data root: ...`).

You can override the location entirely with the **`MORPHE_DATA_DIR`** environment variable. Point it at a writable directory and Morphe uses that as the data root, ahead of both the JAR-adjacent default and the `~/morphe/` fallback. This is meant for read-only or package-manager installs, where the JAR's own folder isn't writable and you'd rather choose the location than land in `~/morphe/`. If the path you set isn't writable, Morphe logs a warning and ignores it.

Homebrew sets `MORPHE_DATA_DIR` to `$(brew --prefix)/var/morphe` by default, so Morphe's data persists separately from the installed application. You can override it by setting `MORPHE_DATA_DIR` before running `morphe`.

```
morphe-data/
  patches/         # cached .mpp patch bundles
  logs/            # application logs
  tmp/             # per-run patching scratch (the default --temporary-files-path location)
  original-apks/   # kept original APKs, the latest version of each patched app (see Keep original APKs)
  downloaded-apks/ # APKs fetched by download helpers (see APK download helpers)
  helper-requests/ # scratch folders for running download helper requests (deleted after each one)
  libs/            # GUI runtime (Skiko, JNA) downloaded on the first GUI launch
  updates/         # temporary staging for self-updates (cleaned up on startup)
  morphe.keystore  # shared default signing key (see --keystore)
  config.json      # preferences + configured sources
  blocked-sources.json # cached remote patch source blocklist (enforced offline too)
```

Both the GUI and the CLI use this folder. In the GUI you can open it from **Settings → System → Storage & cache → Open app data** (located in the Storage sub-page header, with **Open logs** inline on the **Logs** row). On the CLI, `--temporary-files-path` defaults to `tmp/` (override it to send scratch elsewhere) and `--keystore` defaults to `morphe.keystore` here.

The **`libs/`** folder is special: it only appears once you open the **GUI**. Morphe ships as a single small jar, and to keep that download small it does not bundle the GUI's platform-specific rendering library (Skiko) or its native-access library (JNA). The first time you launch the GUI, Morphe downloads the correct builds for your operating system and architecture from Maven Central, verifies each one by checksum, and caches them here while showing a brief setup window. The CLI needs none of these, so running from a terminal never downloads anything. Every later GUI launch reuses this cache and works offline.

[APK download helpers](#gui-download-helpers) register in a separate per-user folder outside `morphe-data/`, so every Morphe install on the computer sees the same helpers. See [the helpers folder](#helper-registering).

> [!TIP]
> **Choosing a custom location.** If neither default suits you (for example, a package-manager install lands the JAR in a read-only, system-wide path), set the **`MORPHE_DATA_DIR`** environment variable to a writable directory. When it's set and usable, Morphe uses it as the data root ahead of everything else. If the value isn't a writable directory, Morphe logs a warning and ignores it. On Linux, if `MORPHE_DATA_DIR` is unset but `XDG_DATA_HOME` is exported, a *fallback* install uses `$XDG_DATA_HOME/morphe`. An existing `~/morphe/` folder is always kept as-is so upgrades never strand your data. Either way, the startup log line (`Morphe data root: ...`) tells you which location won.

<h2 id="gui">GUI</h2>

The GUI is the window you get when you double-click the jar and for most people, it's the easiest way to use Morphe. No flags to memorize, no quoting mistakes, no terminal history full of 47 almost-right commands. Point, click and patch.

In your [first run](../README.md#first-run) you used the GUI's **Simple mode**, the streamlined, beginner-friendly path. Below we go deeper into both **Simple mode** and **Expert mode**, as well as the unified navigation bar, patch source management, and signing key verification introduced in GUI 2.0.

<h3 id="gui-modes">The two modes</h3>

The GUI runs in one of two modes:


| Mode                 | Who it's for               | What you control                                                                                                                      |
|----------------------|----------------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| **Simple** (default) | First-timers, fast patches | Streamlined workflow: drop an APK, pick the patch source on the card if multiple sources support it, and click **Patch** with default patches (always follows each source's **Stable** or **Pre-release** channel) |
| **Expert**           | Regular users, Power users | Full pipeline: manage sources, browse & pin patch bundle versions, select individual patches & edit their options, native-lib stripping, signing, and a live CLI-command preview |

<p align="center">
  <img src="images/documentation/gui/simple_home.png" width="45%" alt="Simple mode home" style="vertical-align: middle" />
  <img src="images/documentation/gui/expert_home.png" width="45%" alt="Expert mode home" style="vertical-align: middle" />
</p>

On first launch you're in **Simple** mode. Switch anytime in **Settings → Advanced → Patching → Expert mode → Toggle ON**. *[Morphe will remember that.]*

<p align="center">
  <img src="images/documentation/gui/expert_mode_on.png" width="60%" alt="Expert mode toggle" style="vertical-align: middle"/>
</p>

<h3 id="gui-simple">Simple mode</h3>

Simple mode is the beginner path, covered step-by-step in the [first-run guide](../README.md#first-run):
1. On the **Apps** page, drag and drop an APK anywhere on the window, or click any app card to open its right-hand **Inspector** with compatible APK download links and a drop strip.
2. Morphe analyzes the package and checks patch compatibility across your enabled sources.
3. If multiple patch sources support the app, an inline source picker on the **Staged APK** card lets you choose your preferred source (Morphe remembers your choice per app).
4. Click **Patch** to immediately begin patching using tested default patches.
5. The patching screen streams progress in a clean circular indicator, and on completion brings you straight to the handoff result screen where you can open the output folder, copy the path, install to connected ADB devices, launch the patched app on your device, or view the **Patching report**. If a patch run fails or is cancelled, a dedicated failure screen appears with a root-cause summary, an **Error details** diagnostics dialog, and the **Patching report**.

> [!NOTE]
> In Simple mode, clicking **Patches** or **Version** on a source card to browse patches or releases is disabled, and any source pinned to a specific version in Expert mode automatically follows its configured release channel (**Stable** or **Pre-release**) while in Simple mode.

<h3 id="gui-expert">Expert mode</h3>

Expert mode is a four-screen patching pipeline giving you complete control over every step: **Apps (Home) → Patch selection → Patching → Result**, alongside the **Sources** tab for managing patch sources and bundle versions. Each screen below lists its controls (and the CLI flag it maps to, where there is one), then explains the details.

<h4 id="gui-window">The TopBar & Navigation Pill</h4>

The top bar sits at the top of the window and provides persistent navigation:

<p align="center">
  <img src="images/documentation/gui/topbar.png" width="80%" alt="Topbar" style="vertical-align: middle"/>
</p>

The **Navigation Pill** sits in the center of the bar on Home with an animated sliding indicator across the three primary pages. On workflow sub-screens (such as patch selection, patching, and result), the pill is replaced by a back button and screen title on the left and a **Settings** icon button next to the device indicator on the right:

| Control                   | What it does                                                                                                                                                                                                                                                           |
|---------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Sources** tab           | Opens the **Sources page** to add, edit, filter, sort, reorder, refresh, or remove patch sources, switch release channels (**Stable** / **Pre-release**), browse versions (Expert mode), and review signing keys – see [Managing patch sources](#gui-expert-sources). |
| **Apps** tab              | Opens the **Apps page** with the unified apps catalog grid and the contextual right-hand Inspector (APK staging, app details, updates summary, and device status). |
| **Settings** tab / button | Opens the integrated **Settings page** for preferences, storage & cache management, signing, native lib stripping, and about info – see [Settings](#gui-settings).                                                                                                     |
| **Loading indicator**     | Displays an animated loading pill while patch manifests and releases are being fetched.                                                                                                                                                                               |
| **Offline badge**         | Appears when internet connectivity is unavailable; click to retry loading remote sources.                                                                                                                                                                              |
| **Device indicator**      | Shows the connected ADB device (or "No devices connected"). Click to choose the target device for installs.                                                                                                                                                            |

<h4 id="gui-expert-home">1. Pick your APK</h4>

The **Apps** page uses a responsive master–detail workspace: an adaptive **apps catalog grid** on the left and a smart contextual **Inspector** on the right.

| Control                                          | What it does                                                                                                               | CLI equivalent                                                             |
|--------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------|
| Drag & drop / **Browse files**                   | Drop or select one APK to stage it in the Inspector, or 2+ files (`.apk`, `.apkm`, `.xapk`, `.apks`) to open [Batch patching](#gui-batch) | positional `<apk>` argument                                                |
| **Apps catalog grid** & filters                  | Browse supported and patched apps with **All**, **Patched**, **Updates**, and **On device** chips, **By source**, **Select**, and sort | informational – compare with [`list-versions`](#subcommand-3-list-versions) |
| **Patch source selector**                        | Choose which enabled source to patch with (in Simple mode when multiple sources support the staged APK)                    | `-p <source>`                                                              |
| **Change APK**                                   | Swap the staged file                                                                                                       | –                                                                          |
| **Patch** (Simple mode)                          | Immediately patch using default patches and selected source                                                                | runs the `patch` command with defaults                                     |
| **Continue** / **Continue anyway** (Expert mode) | Proceed to patch selection                                                                                                 | `--force` (when it reads *Continue anyway*)                                |

Drag an APK anywhere onto the **Apps** page to bring up a full-window translucent overlay (**Drop APK(s) anywhere to patch** — dropping 1 file stages & inspects it, dropping 2+ files opens [Batch patching](#gui-batch) directly with all of them queued), or click the drop zone in the Inspector to browse. Split-APK bundles (`.apkm` / `.xapk` / `.apks`) are merged into a single APK automatically.

**Left pane (Apps catalog grid).** Displays supported and previously patched apps as compact cards in an adaptive multi-column grid, controlled by a unified toolbar:
- **Pinnable filter chips**: **All**, **Patched**, contextual **Updates** (shown when updates are available), and contextual **On device** (shown when an ADB device is ready or apps are detected). Hover any chip to reveal a pin icon that sets it as the default Home view.
- **Search**: Filters by app name or package name (shown when more than 4 apps are listed).
- **By source**: Appears when multiple patch sources provide apps; groups cards under each app's highest-priority source (with an **Other** group for orphaned records).
- **Select**: Switches cards to checkboxes and shows a floating bottom multi-select bar for [Batch patching](#gui-batch).
- **Sort dropdown**: **Recommended**, **Name A–Z**, **Name Z–A**, **Updates first**, or **Recently patched**.

Each card displays the app icon, name, form factor badge, a compact status line (*Recommended · v…*, *Any version*, *Patched · v…*, *Patched · v… · On device*, *Update available · v…*, *Modified*, or *APK missing*), a status dot, and a quick-update button or **Install ready** / **Patched** badge. Right-click (or customize) any card to change its color/gradient.

<p align="center">
  <img src="images/documentation/gui/supported_apps.png" width="70%" alt="Apps catalog grid" style="vertical-align: middle"/>
</p>

**Right pane (Contextual Inspector).** Adapts automatically across five states:
- **Idle**: Shows a clickable time-of-day greeting phrase (toggleable under **Settings → Appearance → App cards → Greeting phrases**), the **Drop APK(s) here** zone, an **Updates available (N)** summary panel (with per-app `vOld → vNew` rows and **Patch all**) when updates exist, and a connected ADB device pill (*"N patched apps installed"*).
- **App selected** *(click any app card)*: Displays the app identity card (with status and device badges), quick actions for patched apps (**Last patched**, update advice or newer-patch note, **Update** / **Re-patch**, **Install (ADB)** / **Reinstall (ADB)**, **Open output folder**, and **Full options…**), **Download compatible APK** (**Latest Stable**; plus in Expert mode **Latest Experimental** and clickable **All supported stable versions** / **All supported experimental versions** chips), **Patches from** source badges, and a pinned mini drop strip (*"Downloaded the APK? Drop it here or click to browse"*).
- **Helper download**: Shows live download progress and a **Cancel** button while letting you continue browsing other apps in the grid.
- **Analyzing**: Displays a loading indicator (*"Analyzing"* / *"Reading app metadata…"*) while reading the APK.
- **Staged APK**: Shows the **Staged APK** header with a close (`×`) button, a compact 2×2 metadata grid (**Version**, **Build**, **Size**, **Min SDK**), **Arch** badges (in Expert mode, highlighting your connected device's architecture when multiple are present), **From** source badges (or an inline dropdown in Simple mode when multiple sources apply), a **Downloaded by** badge when fetched by a [download helper](#gui-download-helpers), a compatibility status bar (**Recommended**, **Supported**, **Experimental**, **Build unsupported**, or **Unsupported**), and **Change APK** + **Patch** (Simple) / **Continue** (Expert) buttons.

<p align="center">
  <img src="images/documentation/gui/home-apk-selected.png" width="35%" alt="Staged APK inspector" style="vertical-align: middle"/>
</p>

> [!TIP]
> Click any app card to open its **Inspector**, where each link under **Download compatible APK** opens that app's download page on [APKMirror](https://www.apkmirror.com/) or other related sites. Grab the **Recommended** version: matching versions ensures all default patches apply cleanly. With a device connected, that is the newest version its Android version can install, and versions that need a newer Android are dimmed. With a trusted [download helper](#gui-download-helpers), the links can fetch the APK and load it for you instead.

> [!NOTE]
> If your APK's version doesn't match what the patches expect, the button changes to **Continue anyway** (in Expert mode). Proceeding is the GUI's equivalent of the CLI's `--force`. Incompatible patches are skipped, and the ones that do apply may or may not work.

<p align="center">
  <img src="images/documentation/gui/home-version-warning.png" width="35%" alt="Staged APK inspector with version warning" style="vertical-align: middle"/>
</p>

<h4 id="gui-expert-sources">Managing patch sources</h4>

The **Sources page** (accessed via the **Sources** tab in the top navigation pill) lets you manage the patch sources Morphe fetches from: add community sources (GitHub, GitLab, or Codeberg repos, GitHub pull requests, `.json` bundle manifest URLs, or `morphe.software/add-source` links), switch release channels, reorder priority, refresh, or remove them on demand. Adding more than one source is the GUI counterpart to passing several `-p` URLs on the CLI: their patches show up together, grouped by bundle, on the patch selection screen.

The page header displays a live summary (`N of M enabled, X patches across Y apps`), a **Reload patches** refresh button, an **Add source** button, and a **`⋯` More actions** menu to [move sources to or from Morphe Manager](#gui-expert-sources-manager). Below it, enabled and disabled sources appear in a responsive grid of **source cards**, each displaying:
- **Header**: source avatar with its priority number (`1`, `2`, …), source name, status tags (**Built-in**, **Disabled**, **Failed**, **Blocked**), inline bundle **size & release date** (hover for the exact timestamp), a per-card **Refresh** button, an enable/disable toggle (locked when only one source remains enabled), and a **`⋯` More actions** menu (**Report an issue**, **Edit**, and **Remove** for custom sources).
- **Facts strip**:
  - **Patches**: patch count (clickable in Expert mode for both remote and local sources to open the **Patches** view).
  - **Version**: active version tag with circular icon badges for **Pinned**, **Local**, **Pull request**, and **Cached** (clickable in Expert mode on remote sources to open **All versions**).
  - **Signed**: short fingerprint preview with a copy button (shown alongside **Version** when space allows; hover to inspect the fingerprint, click to copy the full key).
  - **Apps**: app count; clickable to open a searchable **Apps** dropdown listing every supported app with its icon, name, and patch count.
- **Channel / status row**: a segmented **Stable / Pre-release** switch on remote repository sources (switching to **Pre-release** asks you to confirm, since pre-release builds are still in development). Local, developer folder, GitHub PR, non-channel JSON, and offline sources show an info icon with their status note (*"Replace the file manually to update"*, *"Uses the newest .mpp in this folder"*, *"Auto-updates from the latest PR build"*, *"Updates from the JSON manifest"*, or the offline cached notice).
- **Footer bar**: contextual quick actions – **Open repo** for remote sources, a highlighted **Update to `<version>`** paired with **Open repo** when a newer release is available, **Show in folder** (with the active `.mpp` filename) for local sources, **Open pull request** for PR sources, **Review signing key ›** on signer mismatch, or **Retry** on load failure.

**Sorting, filtering & searching.** When two or more sources are configured, an inline toolbar appears above the grid:
- **Filter chips** (with live counts): **All**, **Enabled**, contextual **Disabled** (shown when any source is disabled), and contextual **Need attention** (shown when any source is blocked, has a signing key mismatch, or failed to load).
- **Search**: Filters by source name, repository URL / local file path, or supported app name / package name (ranking name matches first, then URL/path, then apps).
- **Sort dropdown** (persisted across launches): **Manual** (priority order), **Enabled first**, **Last updated** (most recently released enabled sources first; disabled or unloaded sources without timestamps sort last), **Name (A to Z)**, or **Name (Z to A)**.

**Reordering.** Drag any source card directly to change its position in the grid. The priority number on each avatar represents **load priority** – lower numbers are loaded first. If two sources ship a patch or class with identical names, the higher-priority (lower-numbered) source wins. Cards always keep their global priority badge numbers, and drag-to-reorder is active in **Manual** sort with no active filter or search.

**Adding & editing sources.** Click **Add source** and choose **Remote** (accepts GitHub, GitLab - including nested groups such as `gitlab.com/group/subgroup/repo` - or Codeberg repo URLs, GitHub pull request URLs, `.json` bundle manifests, or `morphe.software/add-source` links with live URL validation; private GitHub/GitLab repositories and private `.json` manifests work when an access token is configured under **Settings → Advanced → Access tokens**) or **Local** (pick a `.mpp` file, or a build folder when [Developer options](#gui-settings-developer) is enabled — you can also drag a `.mpp` file or folder directly onto the preview card inside the dialog). The **Add source** dialog also includes a **More apps** card linking to community patches.

<a id="gui-expert-sources-manager"></a>**Moving sources between Desktop and Manager.** Sources you added in the Morphe Manager Android app don't have to be added again by hand, and the other way around. You move them in a file, so the two apps are not kept in sync.

*From Manager to Desktop:*
1. In Morphe Manager, open **Settings → Backup → Morphe settings** and tap **Export**.
2. Keep **Sources** selected and save the file. You can clear the other sections, since Desktop only reads the sources.
3. Move the file to your computer.
4. In Morphe Desktop, open the **Sources** tab, click **`⋯`** → **Import from Manager** → **Choose file**, and select it.

*From Desktop to Manager:*
1. On the **Sources** tab, click **`⋯`** → **Export for Manager** and save the file.
2. Move the file to your phone.
3. In Morphe Manager, open **Settings → Backup → Morphe settings**, tap **Import**, keep **Sources** selected, and choose the file.
4. Choose **Merge with existing**.

> [!WARNING]
> **Replace existing** in Manager removes every remote source on the phone that is not in the file. Choose **Merge with existing** to keep them.

- **What moves**: GitHub, GitLab, and Codeberg repositories, GitHub pull requests, and `.json` links, each with its name, whether it is enabled, and its **Stable** / **Pre-release** channel.
- **What doesn't**: local `.mpp` files and folders are never imported or exported, because they only exist on one device. Add them again on the other one. Access tokens don't move either, so pull requests and private repositories need a token set up on each device.
- **What is skipped on import**: sources you already have, which stay as they are, and sources on the blocklist. New sources are added to the end of the list.

**Local sources & Folder watching.** A local source can point at a `.mpp` file on disk. When [Developer options](#gui-settings-developer) is enabled, local sources can also point at a build **folder** and an **Ignored .mpp patterns** editor appears at the bottom of the Sources page. Morphe automatically loads the newest `.mpp` built into that directory, and clicking **Reload patches** re-scans on demand without restarting the app.

**Remote source blocklist.** Morphe checks remote patch sources against a remote blocklist (cached in `morphe-data/blocked-sources.json` so offline launches still enforce it). Blocked sources cannot be added (showing the reason if provided). If an already-configured source is added to the blocklist, Morphe automatically disables it, marks the card with a **Blocked** tag (leaving only **Remove** available), and shows a non-dismissible **Blocked patch source detected** error banner on Home directing you to review and remove it in **Sources**.

> [!NOTE]
> In **Simple mode**, clicking **Patches** or **Version** on a source card to browse patches or releases is disabled, and any source pinned to a specific version in Expert mode automatically follows its configured channel.

<p align="center">
  <img src="images/documentation/gui/sources-page.png" width="75%" alt="Patch sources page" style="vertical-align: middle"/>
</p>

<h4 id="gui-expert-source">Browsing patches &amp; versions</h4>

In **Expert mode**, patch sources split browsing into two dedicated screens: click **Patches** on any enabled source card (remote or local) for the **Patches** browser, or click **Version** on any enabled remote source card for the **All versions** timeline.

**Patches view** *(click **Patches** on a source card)*:
- **Header & toolbar**: Displays the metadata bar (channel, release date, bundle size, patch and app counts with `+N` / `-N` deltas compared to the in-use release), a **Delete** button for cached non-in-use remote releases, and a **`⋯` menu** (**Export options.json**, **Show in folder**). Below it sit a collapsible **All versions** rail toggle (on remote sources, letting you inspect/compare other releases and click **Use `<version>`** in place), **Search apps and patches**, and an **App filter dropdown** (`All`, individual apps with icons, package names, and patch counts, plus **Universal patches**).
- **Apps and patches table**: Connected cards for each supported app (plus **Universal patches**) showing **Recommended** versions, clickable **Supported versions** and experimental download chips (highlighting newly added versions, dropped versions with strikethrough, and experimental versions), and per-app patch counts with deltas. Expand any card to browse its adaptive staggered grid of patch cards with **New**, **Removed**, **Off by default**, and expandable **Options** badges. Uncached releases show a **Download** card with a live progress bar.

<p align="center">
  <img src="images/documentation/gui/patches-browser.png" width="75%" alt="Patches browser screen" style="vertical-align: middle"/>
</p>

**All versions timeline** *(click **Version** on a remote source card)*:

| Control                                                               | What it does                                        | CLI equivalent                                                      |
|-----------------------------------------------------------------------|-----------------------------------------------------|---------------------------------------------------------------------|
| **Stable / Pre-release** switch + **Search versions** + timeline rail | Browse, filter, and inspect available releases      | `-p <repo-url>` (+ `--prerelease` for **Pre-release**)              |
| **Auto-update** switch / **Use `<version>`**                          | Follow the channel automatically or pin a release   | `-p <repo-url>/releases/tag/<tag>` (when pinned)                    |
| **Delete**                                                            | Remove a cached non-in-use release from disk        | –                                                                   |
| **`⋯` → Export options.json**                                         | Save an `options.json` for the selected release     | [`options-create`](#subcommand-4-options-create) / `--options-file` |
| **`⋯` → Show in folder** / **Download only** / **Open release page**  | Reveal cached `.mpp`, pre-fetch, or open in browser | –                                                                   |

- **Left pane (Version timeline)**: Switch between **Stable** and **Pre-release** (with release counts; hidden when offline, showing cached releases instead) or filter with **Search versions** and `↑`/`↓` arrow keys. Releases are grouped around the active version (**Newer**, **In use** tagged as *Following stable*, *Following pre-release*, or *Pinned*, and **Older**), showing **Version**, **Released**, and **Size**. Selecting a different release draws an **upgrade** (`↑`) or **downgrade** (`↓`) timeline path from the in-use version, and cached releases show a green checkmark (**Downloaded**).
- **Right pane (Version details)**:
  - **Hero & actions**: Displays the selected tag, downloaded checkmark, **Latest** badge, and the metadata bar (channel, release date, bundle size, patch and app counts with `+N` / `-N` delta badges). Use **Auto-update** (on the latest release of a channel) to toggle between following new releases and staying pinned, click **Delete** to remove a cached non-in-use release, or open **`⋯`** for **Download only**, **Export options.json**, **Show in folder**, and **Open release page**.
  - **Status row**: Shows **In use** + mode badges, or a relative offset (*"N versions newer/older than"*) with a clickable chip to jump back to the in-use release and a **Use `<version>`** button once the release is downloaded.
  - **Download prompt**: Uncached releases show a *"Download this bundle to use this version"* card with a **Download** button and live progress bar.
  - **What's new**: Displays formatted markdown release notes for the selected version.

<p align="center">
  <img src="images/documentation/gui/patch-versions.png" width="75%" alt="All versions screen" style="vertical-align: middle"/>
</p>

> [!NOTE]
> **`⋯` → Export options.json** writes an options file describing every patch and its settings – the same artifact the CLI's [`options-create`](#subcommand-4-options-create) produces. Edit it and feed it back via `--options-file` for repeatable, scriptable runs.

<h5 id="gui-signing-trust">Signing key verification & trust</h5>

To protect against tampered releases and compromised third-party repositories, Morphe cryptographically verifies every patch bundle before loading it:

- **Official Morphe Patches**: Automatically verified against Morphe's pinned official signing key.
- **Community Sources**: Uses a Trust-On-First-Use (TOFU) model. When a signed bundle is first loaded from a source, its public key fingerprint is pinned and shown via the **Signed** cell in the source card's facts strip (when space allows; hover to inspect the fingerprint, click to copy the full key).
- **Key Changes**: If a source's signing key changes, or if a release is unexpectedly unsigned or signed by an unknown key, Morphe refuses the unverified bundle, marks the card with a **Failed** tag and a signing-key-changed notice, and adds a **Review signing key ›** footer action.
- **Reviewing & Trusting**: Clicking **Review signing key ›** opens the **Trust the new key?** (`SigningKeyTrustDialog`) dialog, showing the **Trusted key** fingerprint alongside the **New key** fingerprint (click to copy). Only click **Trust** if the developer has officially announced a key rotation.

<h4 id="gui-expert-selection">2. Select patches</h4>

The full patch list from your selected bundle(s), with a running **"N of M selected"** count.

| Control                                                   | What it does                                                                | CLI equivalent                                   |
|-----------------------------------------------------------|-----------------------------------------------------------------------------|--------------------------------------------------|
| Patch toggle                                              | Enable / disable a patch                                                    | `-e` / `-d` (or `--ei` / `--di`)                 |
| Search                                                    | Filter the list                                                             | –                                                |
| **Patch Bundle Pills**                                    | Switch between patch bundles with live selection counts                     | –                                                |
| Options editor                                            | Edit a patch's option values                                                | `-O key=value`                                   |
| **Patch defaults** / **Your defaults**                    | Whether you've changed a patch's options                                    | –                                                |
| Strip-libs summary                                        | Which native-lib architectures will be kept                                 | `--striplibs` (set in [Settings](#gui-settings)) |
| **Root mount mode**                                       | Toggle root mount presets (locks required patches, disables MicroG/GmsCore) | `--mount`                                        |
| **Continue patching even if a patch fails**               | Keep going when a patch errors instead of aborting the whole run            | `--continue-on-error`                            |
| **Command preview** (**Copy** / **Expand** / **Compact**) | The exact CLI command for your selections                                   | – (it *is* the CLI command)                      |
| **Patch (N)**                                             | Start patching the N selected patches                                       | runs the `patch` command                         |

- **Patch Bundle Pills & Grouping**: When multiple patch sources are loaded, Morphe presents each bundle in a pill capsule (`PatchBundlePill`) showing the bundle name, enabled patch count (`N / M`), and whether any patches match your search query. Within each bundle, patches are automatically organized into structured, collapsible categories (Universal, Ungrouped, and functional categories) by default.

<p align="center">
  <img src="images/documentation/gui/patch-selection.png" width="60%" alt="Patch Selection Screen" style="vertical-align: middle"/>
</p>

- **Options**: Patches with configurable options show an options count. Click on this to expand and edit. Values are typed, see the [Value Types Reference](#value-types-reference) for how strings / booleans / lists are formatted. **Patch defaults** means untouched. **Your defaults** means you've customized it. Rich option controls include color/hex pickers and the **custom icon** option, which opens the [Icon Studio](#gui-icon-studio).

<p align="center">
  <img src="images/documentation/gui/patch-options.png" width="60%" alt="Patch Selection Options" style="vertical-align: middle"/>
</p>

- **Strip libs**: A summary chip shows whether native libs will be stripped (**Stripping native libs** / **No stripping needed** / **No native libs**). Change the kept architectures under [Settings → Advanced → Strip libs](#gui-settings-striplibs).
- **Required patches**: Patches the source requires for the chosen install type, such as MicroG support for a normal install, are marked **Required** and stay on while you use patches from a single source. With patches selected from several sources you can turn them off.
- **Root mount mode**: When toggled on, configures patch selections for mounting over the official stock app on a rooted device. Patches required for root installation are locked on, while patches incompatible with root mounting (such as GmsCore / MicroG support) are locked off and marked as unavailable. Adds the `--mount` flag to the Command Preview.
- **Continue patching even if a patch fails**: By default a failed patch aborts the whole run. Enable this to skip the failure and apply the rest. The GUI's equivalent of the CLI's `--continue-on-error`.
- **Command preview**: The exact CLI invocation your choices produce. **Copy** it to reproduce this run in a terminal or drop it into a script. **Expand** / **Compact** toggles full vs condensed.

<p align="center">
  <img src="images/documentation/gui/command-preview.png" width="75%" alt="Command Preview" style="vertical-align: middle"/>
</p>

> [!TIP]
> The Command Preview is the best way to *learn* the CLI: configure a patch visually, copy the command, and you've got a reproducible one-liner. Handy for scripting or sharing exactly what you ran.

<h4 id="gui-icon-studio">Custom app icons (Icon Studio)</h4>

Some patches can replace the app's launcher icon. When a patch exposes a **custom icon** option (for example the **Custom branding** patch on the official Morphe patches), its row in the options editor shows action buttons instead of a plain text field:

| Control                         | What it does                                                                                   |
|---------------------------------|------------------------------------------------------------------------------------------------|
| **Design icon** / **Edit icon** | Open the **Icon Studio** to build a new icon (or re-open the one you saved)                    |
| **Select folder**               | Point the option at an already-prepared icon folder. E.g. one exported from the Morphe Manager |
| **Delete**                      | Clear the icon and delete its saved project + generated files                                  |

The patch expects a specific icon folder on disk, but you never have to build that by hand. The Icon Studio generates it and sets the option to its path. The row reads **Custom icon ready** once set, **No custom icon set** otherwise.

<p align="center">
  <img src="images/documentation/gui/icon-studio-option.png" width="60%" alt="Custom icon option row" style="vertical-align: middle"/>
</p>

**Foreground vs. background.** Android adaptive icons are two layers: an **opaque background** and a **foreground** on top (the foreground may be transparent). The launcher masks the combined result into whatever shape the device uses. The Icon Studio mirrors this with two panels:

- **Foreground**: Your logo/mark, built from stacked **layers**. Each layer is an **Image**, **Text**, or a **Shape** (circle, square, rounded, triangle, and more). Per layer you get **Transform** (move / scale / rotate, with **Reset position**), color, and effects like **Shadow**, **Glow**, **Stroke**. Text layers add **Bold** / **Italic** / **Underline** / **Strike**; **Duplicate** copies a layer.
- **Background**: A **Solid** color, a **Gradient** (**Linear** / **Radial** / **Conic**), or an **Image**.

> [!IMPORTANT]
> **Transparency is the #1 reason a custom icon looks wrong**, and the two layers have opposite rules:
> - **The foreground should be transparent** around your mark. That cut-out is what makes the monochrome and notification icons read as a *shape*. A fully opaque foreground turns them into a solid block. If you import an opaque image the Studio **warns you** but won't auto-edit it (that could mangle a real icon). Fix it yourself with a transparent PNG, or use a **Text** / **Shape** layer instead.
> - **The background must be opaque**. Adaptive backgrounds can't be see-through. Here the Studio handles it *for* you. A transparent background image is **automatically flattened** onto a solid base, so backgrounds just work. (Although it is highly recommended to use a proper, fully opaque background.)

Colors come from a picker with saveable swatches, **TEMPLATES** give you starting points, and **UNDO** / **REDO** cover mistakes. Your work autosaves (the header shows **SAVED**), so **Edit icon** reopens exactly where you left off.

**Live previews.** The right side shows how the icon renders in three real contexts:

- **Adaptive** – the normal launcher icon (foreground over background).
- **Monochrome** – the themed/monochrome icon (Android 13+): a tinted silhouette of the *foreground*.
- **Notification / Status bar** – the small white silhouette used in the status bar and notifications, again derived from the foreground.

Because the monochrome and notification icons come from the foreground's shape and transparency, a background-only icon shows nothing in those two previews. That's expected, and the Studio points it out.

> [!NOTE]
> **Preview shapes** (circle, squircle, rounded, square) are only a *preview* of how different launchers might mask your icon. You don't pick the final shape. The device's launcher decides that, so your icon just needs to look right under any of them.

Hit **Save icon** to export the folder and wire it into the option (**Cancel** discards the current session), then patch as usual – the new icon is applied during patching.

<p align="center">
  <img src="images/documentation/gui/icon-studio.png" width="60%" alt="Icon Studio" style="vertical-align: middle"/>
</p>

<h4 id="gui-expert-patching">3. Patching</h4>


| Control                        | What it does               | CLI equivalent               |
|--------------------------------|----------------------------|------------------------------|
| Live log + **N/total** counter | Streams progress           | (same output the CLI prints) |
| **Copy all**                   | Copy the full log          | –                            |
| **Log file → Reveal / View**   | Open the saved log on disk | –                            |
| **Cancel**                     | Stop the run               | –                            |

Morphe executes the patching pipeline and streams progress in real time:
- In **Simple mode**, patching runs inside a streamlined progress screen (`SimplePatchingContent`) featuring a progress indicator ring, the active step message, a completed patch count, and a **Cancel** button.
- In **Expert mode**, patching displays real-time **CPU and I/O usage monitoring graphs**, a live log stream with an **N/total** counter, and quick access to view or reveal saved log files (`morphe-data/logs/`, reachable via Settings → System → Storage & cache → Open logs).

On failure or cancellation in either mode, Morphe presents a unified failure screen (`PatchingFailureScreen`) matching the handoff Result layout:

- **Headline & App card**: Displays `Step 1 · Failed` or `Step 1 · Cancelled`, `<App> failed.` / `<App> was cancelled.`, elapsed duration (in Expert mode), the failing patch name when known, and the input APK card (with package name, patch count/source, and input filename in Expert mode).
- **Error details & Diagnostics dialog**: On failure, a clickable red error card summarizes the failing patch and extracted root cause. Click **Error details ›** to open the structured **Diagnostics** dialog (`PatchErrorDialog`), containing two collapsible sections — **Diagnostics** (App, Package, Version, Patches, Failed patch, Source, Desktop, Patcher, Runtime, Native libs, OS, Arch, RAM free, Storage free) and **Technical details** (the full stack trace) — plus a one-click **Copy** button formatted for bug reports.
- **Cancellation state**: When cancelled, an info card (*"No output APK created"*) confirms your original APK was left untouched.
- **Recovery & report actions**: Use **Change patches** (in Expert mode, to jump back to Patch selection), **Copy error**, or the **"Also"** row to clean up remaining temporary files (**Clean up**) and **View full logs** (Expert mode). The footer provides **Patching report** (showing a warning count badge if any warnings occurred, opening `PatchRunReportDialog` with collapsible **Warnings** and full patching **Logs** plus **Copy**) and **Start over** to return to Home.

On success, the UI advances to the result screen.

<p align="center">
  <img src="images/documentation/gui/patching.png" width="60%" alt="Patching Screen" style="vertical-align: middle"/>
</p>

> [!TIP]
> If a patch fails, click **Error details ›** or **Copy error** to grab the full diagnostics and stack trace, open **Patching report** for warnings and run logs, or check **View full logs** / **Settings → System → Storage & cache → Open logs** for the saved log file on disk. It's exactly what to attach to a bug report.

<p align="center">
  <img src="images/documentation/gui/patching-error.png" width="60%" alt="Patching Screen Error" style="vertical-align: middle"/>
</p>

<h4 id="gui-expert-result">4. Result</h4>

After patching succeeds, Morphe lands on a unified PC-to-device **handoff screen** (`ResultScreen`) designed to show what sits on your computer, check what is already on your connected device(s), and install in one flow.

| Control                                                                 | What it does                                                                                                                                                                                   | CLI equivalent                                        |
|-------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------------------------------------|
| **On this computer** card (**Open folder** / **Copy path**)             | Locate or copy the patched APK path; Expert mode also shows **Patches**, **Signed** key & fingerprint, and **File** path tooltip                                                               | output path is set by `-o` / `--out`                  |
| **Install / Update / Mount on `<device>`** (or **Enable ADB**)          | Install to one or more ready ADB devices (shows multi-device picker when 2+ devices are connected), or enable ADB if off                                                                       | `-i` / [`utility install`](#utility-install)          |
| **Open on device** / **Open on all** / **Unmount** / **Another device** | Launch the installed app on the device(s), unmount a root-mounted app, or install onto another connected device                                                                                | –                                                     |
| **"Also" status chips** *(Expert mode)*                                 | Clickable status chips for temporary files (**Clean up**), kept original APK, web link routing (**Route now** / **Undo**), replaced app notice, and post-install APK deletion (**Delete now**) | `--disable-purge`, `--save-original`, `--route-links` |
| **Run log** *(Expert mode)*                                             | Opens a slide-over drawer with timestamped step-by-step logs for patching, signing, saving, cleanup, device checks, ADB install, link routing, and APK deletion                                | –                                                     |
| **Patching report** *(Footer)*                                          | Opens the `PatchRunReportDialog` with collapsible **Warnings** (with inline warning count badge when warnings occurred) and full patching **Logs**                                             | –                                                     |
| **Patch another** *(Footer)*                                            | Return to the home screen to start over with a new APK                                                                                                                                         | –                                                     |

- **Simple mode vs. Expert mode**: **Simple mode** keeps the screen focused on the app card (**Open folder** / **Copy path**), the main install / open action, warning-only pre-install checks, **Patching report**, and **Patch another**. **Expert mode** adds elapsed patch duration, full app card facts (package, patch count & source, signing key & short fingerprint, filename), detailed pre-install device checks, the **"Also"** status row, and the slide-over **Run log** drawer.
- **Pre-install device checks**: Before installing, Morphe inspects each ready device to tell you whether it will be a fresh install, an in-place Morphe update (preserving app data), installed alongside the stock app, or blocked by a **signature conflict** (offering **Replace and install** with a data-wipe confirmation or a **Signing settings** shortcut). Root mount runs check that the matching stock app version is installed.
- **Live install progress**: Installing displays a progress ring and step indicators across `Uninstalling existing…` → `Installing…` / `Updating…` / `Mounting…` → `Routing links…` → `Deleting APK…` (based on your [ADB & installation](#gui-settings) and [After installing with ADB](#gui-expert-links) settings).

<p align="center">
  <img src="images/documentation/gui/result.png" width="60%" alt="Result screen" style="vertical-align: middle"/>
</p>

> [!NOTE]
> ADB is optional. Without it, use **Open folder** or **Copy path** on the **On this computer** card to grab the patched APK and install it however you like.

<h4 id="gui-expert-links">Link handling ("open with")</h4>

After installing to a device, Morphe can make the patched app handle its supported web links, so those links open in the patched app instead of your browser or the stock app. It's ADB-only and fully reversible.

| Control                                                                              | What it does                                                                                                                                                | CLI equivalent                                      |
|--------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------|
| **Route links to patched app** (*Settings → Advanced → After installing with ADB*)   | Automatically route the app's supported web links after every ADB install                                                                                   | [`utility install --route-links`](#utility-install) |
| **Also disable stock app links** (*Settings → Advanced → After installing with ADB*) | Hand the stock app's links over too – applies when a rename patch is used and the stock app is installed                                                    | `--disable-stock <stockPackage>`                    |
| **Link handling "Also" chip** (*Result screen, Expert mode*)                         | Shows current link routing state; click **Route now** after installing, **Undo** to restore default link handling, or click before install to open Settings | –                                                   |

Turn on **Route links to patched app** (and optionally **Also disable stock app links**) under **Settings → Advanced → After installing with ADB** to apply link routing automatically after every ADB install. On the Result screen in **Expert mode**, the **"Also"** row also lets you route links on demand with **Route now**, revert with **Undo**, or retry on failure.

<p align="center">
  <img src="images/documentation/gui/link-handling-toggle.png" width="60%" alt="Link Handling toggle" style="vertical-align: middle"/>
</p>

<h3 id="gui-your-apps">Your apps</h3>

The **Apps** page unifies supported and previously patched apps into one catalog grid with pinnable filter chips: **All**, **Patched**, contextual **Updates** (when updates exist), and contextual **On device** (when an ADB device is ready or apps are detected). Outdated apps show a quick-update icon button right on the card and are summarized in the **Updates available (N)** panel inside the idle Home Inspector (with per-app `vOld → vNew` rows and **Patch all** to queue every outdated app in one [Batch patching](#gui-batch) run). You can also toggle **Select** in the toolbar to multi-select apps across any filter.

Morphe checks release changelogs across versions when computing patch updates, so bundle releases that only affect other apps do not trigger false update badges (while the Inspector still shows a subtle note when a newer bundle is available).

<p align="center">
  <img src="images/documentation/gui/your-apps.png" width="60%" alt="Your Apps section" style="vertical-align: middle"/>
</p>

Click any patched app card to open the **App detail inspector** with its **Last patched** date and version, update advice (or newer-patch note), quick actions (**Update** / **Re-patch**, **Install (ADB)** / **Reinstall (ADB)**, **Open output folder**), and **Full options…**. Clicking **Full options…** opens the full details dialog with the complete breakdown and actions:


| Action        | What it does                                                                                      | CLI equivalent                            |
|---------------|---------------------------------------------------------------------------------------------------|-------------------------------------------|
| **Install**   | Install the patched APK to the connected device (shows **Install ready** when the build is ready) | [`utility install`](#utility-install)     |
| **Update**    | Re-resolve patches and re-patch when a newer patch (or app version) is available                  | re-run [`patch`](#subcommand-1-patch)     |
| **Re-patch**  | Patch the same app again with your saved settings                                                 | re-run [`patch`](#subcommand-1-patch)     |
| **Uninstall** | Remove the patched app from the connected device                                                  | [`utility uninstall`](#utility-uninstall) |
| **Forget**    | Remove the entry from Your apps (history only – doesn't touch the device)                         | –                                         |

The detail view provides a comprehensive breakdown of the patched app:
- **Collapsible patch and option sections**: Applied patches and custom option values are cleanly organized into disclosure sections with a built-in search filter.
- **Source re-selection & fallback**: If the patch source originally used to patch the app is currently disabled or has been removed, the dialog alerts you and provides an inline dropdown to select an alternative compatible source (or re-enable the original source).

**Uninstall vs. Forget.** *Uninstall* removes the app from your phone. Its dialog has an **"Also remove from Your apps"** checkbox to clear the history entry at the same time. *Forget* only drops the history entry and leaves the installed app untouched.

> [!NOTE]
> When Morphe installs over ADB it records a non-Play installer source, so the Play Store won't silently update (and overwrite) your patched app. This is automatic, there's no setting for it.

<p align="center">
  <img src="images/documentation/gui/your-apps-details-dialog.png" width="60%" alt="Your Apps details dialog" style="vertical-align: middle"/>
</p>

<h3 id="gui-batch">Batch patching</h3>

Patch multiple apps in a single queued run instead of configuring them one by one. Batch patching works in both **Simple mode** and **Expert mode** and processes every queued app sequentially from a single preflight screen.

#### Starting a batch

You can start (or append to) a batch from **Home → Apps** in three ways:

- **Multi-select (*Select*):** Click **Select** next to the catalog filter chips (**All**, **Patched**, **Updates**, **On device**) to switch cards into checkboxes and open the floating bottom selection bar. Check apps across any filter, use **Select all** / **Deselect all**, and click **Patch selected (N)** (or **Add to queue (N)** when a saved queue already exists).
- **Updates panel (*Patch all*):** When previously patched apps have updates available, click **Patch all** in the **Updates available** panel inside the Home Inspector to queue all outdated apps at once.
- **Multi-APK drop or file picker:** Drag and drop 2 or more `.apk`, `.apkm`, `.xapk`, or `.apks` files onto the **Apps** page (the full-window drop overlay reads *"Drop 2+ files to open Batch Patcher"*), or click to select multiple files at once.

<p align="center">
  <img src="images/documentation/gui/batch-home-select.png" width="55%" alt="Home multi-select for batch patching" style="vertical-align: middle"/>
</p>

#### Preflight review

Once opened, Morphe inspects dropped APKs and automatically resolves local files for each queued package from files you attached, kept copies in `morphe-data/original-apks/`, and your patched-app history. Each app appears as a card showing its version, source APK, patch count, bundle names, and status badge (**Ready**, **APK needed**, **Unsupported version**, **Root mount**, etc.):

| Control                                     | What it does                                                                                                                                    |
|---------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------|
| **+ Add APKs** / drag & drop                | Add more `.apk` / `.apkm` / `.xapk` / `.apks` files to the queue (dropping onto the window automatically attaches or appends)                   |
| **Attach APK** / **Change APK**             | Pick a local APK or split bundle for an app (or replace its current file)                                                                       |
| **Download APK**                            | Opens the app's download link when an APK is needed, outdated, or mismatched, or asks a trusted [download helper](#gui-download-helpers) for it |
| **Force version**                           | Override a version mismatch and queue an **Unsupported version** APK anyway (marked **Forced**)                                                 |
| **Source** *(Simple mode)*                  | Switch patch source when multiple enabled sources support the app                                                                               |
| **Edit patches**                            | Opens the full [Patch selection](#gui-expert-selection) screen in batch-edit mode (`Save selection (N)` syncs choices back to the queue)        |
| **# Mount** *(Expert mode)*                 | Toggle root mount mode for that app                                                                                                             |
| **Exclude** / **Include**                   | Temporarily skip an app without removing it from the queue                                                                                      |
| **Install / Mount when finished**           | Shown when ADB is enabled and a device is connected; automatically installs/mounts patched apps after the batch finishes                        |
| **Start batch (N)** / **Clear** / **Close** | Run all ready apps, clear the queue, or leave preflight (**Keep queue** saves the queue across restarts; **Clear queue** discards it)           |

<p align="center">
  <img src="images/documentation/gui/batch-preflight.png" width="70%" alt="Batch patching preflight screen" style="vertical-align: middle"/>
</p>

#### Running, status banner &amp; finished

- **Sequential execution:** Clicking **Start batch (N)** patches each ready app in order. In **Simple mode** it shows the circular progress view; in **Expert mode** it shows live logs and performance graphs. Use **Stop** in the header to cancel the active item and skip remaining queued apps while keeping already-patched outputs.
- **Live Home status banner:** Returning to **Home** while a queue is planning, running, finished, or kept shows a live **Batch queue** banner at the top (**View** / **Open queue**). Competing single-app patch runs are blocked while a batch is active.
- **Finished actions:** When the batch ends, each succeeded card provides **Install** (or **Mount**) / **Retry**, **Open folder**, and **Patching report** (showing a warning count badge when warnings occurred), while failed items offer **View error** (opening the structured **Diagnostics** dialog) and **Patching report**. You can also click **Install all (N)** or **Retry unfinished** from the bottom bar.

> [!NOTE]
> By default (**Settings → System → ADB & installation → On signature conflict** set to **Ask every time**), Morphe does not auto-uninstall an existing app on a signature mismatch when installing over ADB (whether individually, via **Install all**, or automatically) — conflicts are reported per app so existing app data stays safe. Switching **On signature conflict** to **Replace** will automatically uninstall conflicting apps (erasing their data) before installing. Batch ADB installs also honor **Delete APK after installing**.

<h3 id="gui-download-helpers">APK download helpers</h3>

A **download helper** is a separate third-party app that downloads original APKs for Morphe. Helpers are optional. Without one, version tags open a download page in your browser.

#### Setting up a helper

1. Run the helper once. It registers itself with Morphe. You can also pick its file under **Settings → System → APK download helpers → Add helper…**. Morphe asks before it runs the file once to read its name and version.
2. Open Morphe. If it's already open, click **Rescan** in the same Settings section.
3. When Morphe asks **Trust this helper?**, check the file it shows and click **Trust**. If you choose **Not now**, you can trust it later in Settings.

If you move the helper, run it again from its new place and trust it again.

> [!WARNING]
> A helper is a normal program with full access to your computer. Only trust helpers from people you trust.

#### Getting an APK

Click a version tag in an app's **Inspector** on Home or in its **Full options…** details dialog:

| Menu item                    | What it does                                                         |
|------------------------------|----------------------------------------------------------------------|
| **Download with `<helper>`** | Downloads this version with that helper. One download runs at a time |
| **Open in browser**          | Opens the download page                                              |
| **Review `<helper>`**        | Opens the trust prompt for a helper you haven't trusted yet          |

The Home screen shows the progress and a **Cancel** button. You can look at other apps in the list while it downloads. Morphe checks the package and version of the file, then loads it. It also accepts another version your patches support, and tells you when that happens. Any other file is deleted.

If a download fails, the card shows the reason and lets you **Retry**, **Try `<version>`** or **Open in browser**.

Downloaded APKs are kept in `morphe-data/downloaded-apks/`, named `<package>-<version>.<ext>`. Clear them under [Storage & cache](#gui-settings-storage). Patched APKs are never saved in that folder: when no **Save to** output folder is set, they go where the app's previous patched APK was saved, or to your home folder.

> [!NOTE]
> The **Supported versions** chips on the [Patches](#gui-expert-source) browser screen always open the browser.

#### In batch patching

In [Batch patching](#gui-batch), **Download APK** uses the first trusted helper. Turn on **Download APKs automatically in batch** to fetch every missing APK, one app at a time. Starting or clearing the batch stops any downloads still running. Excluding an app or picking an APK for it yourself stops its download.

#### Settings

**Settings → System → APK download helpers** lists every helper Morphe has found:

| Control                                  | What it does                                                        |
|------------------------------------------|---------------------------------------------------------------------|
| **Rescan**                               | Look for new helpers                                                |
| **Open folder**                          | Open the [helpers folder](#helper-registering)                      |
| **Add helper…**                          | Add a helper by picking its `.jar` or executable                    |
| **Trust** / **Untrust**                  | Allow or stop using a helper                                        |
| **Forget**                               | Remove a helper from the list. The helper app itself is not deleted |
| **Open helper right away**               | Skip the menu on a version tag when exactly one helper is trusted   |
| **Download APKs automatically in batch** | Fetch missing APKs in a batch with the first trusted helper         |
| **Building a helper?**                   | Opens [Writing a download helper](#download-helper-protocol)        |

A helper tagged **Missing** is no longer at its saved path. Run it again from its new place, or forget it.

<p align="center">
  <img src="images/documentation/gui/download-helpers-setting.png" width="65%" alt="APK download helpers settings" style="vertical-align: middle"/>
</p>

<h3 id="gui-settings">Settings</h3>

Open Settings from the **Settings** tab in the Home navigation pill, or via the top-right **Settings** button on any workflow sub-screen. Think of it as the GUI's equivalent of the CLI flag set: most settings map directly to a `patch` flag.

Settings uses a responsive layout:
- **Left sidebar**: **Search settings**, the three categories (**Appearance**, **Advanced**, **System**) with scroll-spy chapter links, patching lock icons, red problem dots, and a clickable **Status footer** showing active issues, app version & update status, connected device & ADB status, disk cache usage, and active signing key fingerprint. (On narrow windows, search and category tabs sit at the top.)
- **Contextual right side panel** *(wide windows)*:
  - **Appearance** → **Live preview**: A scaled preview of the Home screen reflecting theme, accent, corners, outlines, background animation, and app cards in real time.
  - **Advanced** → **Your next patch**: A live summary of your next patching pipeline — active/skipped steps, example output filename and folder, kept architectures, signing key, and web link routing.
  - **System** → **Storage & cache**: A compact 3D storage cylinder, used/free disk space, configuration health badge, and a **Manage caches** shortcut.

#### Appearance

| Setting                                | What it does                                                                                                                                                                | Default                 | CLI equivalent |
|----------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|-------------------------|----------------|
| **Display language**                   | Switch the app language (opens an inline searchable language pane with a Crowdin link)                                                                                      | System                  | –              |
| **Theme mode**                         | App color scheme: System, Light, Dark, **Pure black**                                                                                                                       | System                  | –              |
| **Color style**                        | Palette style: **Morphe** (tinted Morphe palette) or **Monochrome** (grayscale monochrome)                                                                                  | Morphe                  | –              |
| **Accent color**                       | Custom accent color applied across the UI (available when Color style is Morphe)                                                                                            | Morphe Blue (`#A4C9FF`) | –              |
| **Sharp corners** *(Effects)*          | Square off cards, dialogs, and buttons                                                                                                                                      | Off                     | –              |
| **Outlines** *(Effects)*               | Draw thin edges around cards, panels, and buttons                                                                                                                           | On                      | –              |
| **Background animation** *(Effects)*   | Choose an animated background style (e.g. Circles, Rings, Mesh, Space), **None**, or **Random** (with **Change background**: **On launch**, **Daily**, or **Every 3 days**) | Circles                 | –              |
| **Parallax effect** *(Effects)*        | Background shifts smoothly with the mouse                                                                                                                                   | On                      | –              |
| **Animations** *(Motion)*              | Controls result-screen motion effects: **Follow system**, **Full**, or **Reduced** (simple fades)                                                                           | Follow system           | –              |
| **Color for every card** *(App cards)* | Customize default card color/gradient while keeping individually customized cards intact                                                                                    | Default                 | –              |
| **More apps card** *(App cards)*       | Show/hide the community patches card under your apps                                                                                                                        | On                      | –              |
| **Greeting phrases** *(App cards)*     | Show/hide the clickable time-of-day greeting message in the Home inspector                                                                                                  | On                      | –              |

#### Advanced

| Setting                                                        | What it does                                                                                                                                 | Default                                                                               | CLI equivalent                                                                             |
|----------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| **Expert mode** *(Patching)*                                   | Switch between Simple mode and Expert mode (locked from workflow sub-screens)                                                                | Off (Simple mode)                                                                     | –                                                                                          |
| **Save to** *(Output file)*                                    | Save patched APKs in the **APK's folder** or a **Custom…** folder                                                                            | APK's folder                                                                          | `-o` / `--out`                                                                             |
| **Folder per app** *(Output file)*                             | Save each app's patched APKs in its own subfolder                                                                                            | On                                                                                    | applies when `-o` is omitted                                                               |
| **File name** *(Output file)*                                  | Tokenized filename template with live preview                                                                                                | `{app}-{version}-patches-{patches}`                                                   | applies when `-o` is omitted                                                               |
| **Route links to patched app** *(After installing with ADB)*   | Open supported web links in the patched app instead of the browser or stock app                                                              | Off                                                                                   | [`utility install --route-links`](#utility-install)                                        |
| **Also disable stock app links** *(After installing with ADB)* | Stop the stock app from opening those links (when a rename patch is used and stock app is installed)                                         | Off                                                                                   | `--disable-stock <stockPackage>`                                                           |
| **Signing**                                                    | Keystore, credentials, keystore generator, certificate viewer, and export                                                                    | Shared `morphe.keystore`, alias `Morphe`, key password `Morphe`, store password empty | `--keystore`, `--keystore-password`, `--keystore-entry-alias`, `--keystore-entry-password` |
| **Strip libs**                                                 | Native-lib architectures to keep in patched APKs                                                                                             | Keep all                                                                              | `--striplibs`                                                                              |
| **Developer options** *(Developer)*                            | Unlock patch-developer workflows (folder local sources, **Fingerprint validation**, **Android SDK verification**, **Android SDK directory**) | Off                                                                                   | `--validate`, `--verify-with-sdk`                                                          |
| **Patched app runtime logs** *(Diagnostics)*                   | Capture logcat from a connected device after a patched app misbehaves                                                                        | –                                                                                     | –                                                                                          |
| **Access tokens**                                              | GitHub (`public_repo` / `repo`) and GitLab (`read_api`) Personal Access Tokens for PR sources, private repositories, and higher rate limits  | –                                                                                     | `GITHUB_TOKEN` / `GH_TOKEN`, `GITLAB_TOKEN` / `GL_TOKEN`                                   |

#### System

| Setting                                                | What it does                                                                                                                                                                        | Default                        | CLI equivalent                                |
|--------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------|-----------------------------------------------|
| **About**                                              | App version with live update badge, **View changelogs**, **Documentation**, and **Open Source licenses**                                                                            | –                              | `-V` / `--version`                            |
| **Check for updates** *(Updates)*                      | **Stable**, **Dev**, or **Off** app update checks                                                                                                                                   | Dev on dev builds, else Stable | [`utility update --channel`](#utility-update) |
| **Download missing app icons** *(Network)*             | Fetch Play Store icons from `publicmetadata.co.uk` when not found locally or on a device                                                                                            | On                             | –                                             |
| **Auto-cleanup temp files** *(Files)*                  | Delete scratch files after patching                                                                                                                                                 | On                             | On by default; `--disable-purge` to turn off  |
| **Keep original APKs** *(Files)*                       | **Copy**, **Move**, or **Off**: keep each app's original APK in `morphe-data/original-apks/`                                                                                        | Copy                           | `--save-original` (`OFF` unless set here)     |
| **Kept original APKs** *(Files)*                       | Inspect disk usage and delete kept original APKs or open `original-apks/`                                                                                                           | –                              | –                                             |
| **Auto-start ADB** *(ADB & installation)*              | Start the ADB server on launch so connected devices are detected                                                                                                                    | Off                            | enables `-i` / install features               |
| **Auto-install after patching** *(ADB & installation)* | Automatically install or mount patched apps on the selected device once patching finishes                                                                                           | Off                            | `-i` / `--install`, `--mount`                 |
| **Delete APK after installing** *(ADB & installation)* | **Keep**, **After success**, or **Always** delete the patched APK after ADB installation                                                                                            | Keep                           | –                                             |
| **On signature conflict** *(ADB & installation)*       | **Ask every time** or **Replace** (uninstalls existing differently-signed app, erasing its data)                                                                                    | Ask every time                 | –                                             |
| **Helper apps** *(APK download helpers)*               | Trust, add, or forget helper apps that download original APKs for you, plus **Open helper right away** and **Download APKs automatically in batch** ([more](#gui-download-helpers)) | No helpers, both toggles Off   | –                                             |
| **System notifications** *(Notifications)*             | Background-only alerts for **Patching finished**, **Install finished or failed**, and **Play a sound**, plus **Send test**                                                          | On (sound Off)                 | –                                             |
| **Storage & cache**                                    | Live disk usage bar; opens the inline **Storage & cache** sub-page                                                                                                                  | –                              | [`utility clear-cache`](#utility-clear-cache) |

<p align="center">
  <img src="images/documentation/gui/settings.png" width="75%" alt="Settings page" style="vertical-align: middle"/>
</p>

A couple of items worth expanding on:

- **Search, health checks & inline sub-views** - **Search settings** filters across **Appearance**, **Advanced**, and **System** simultaneously (keeping matching nested groups expanded). Live health checks flag missing custom output folders, locked keystores, rejected GitHub tokens, or missing ADB when **Auto-start ADB** is enabled, surfacing problem dots in the sidebar and clickable warnings in the status footer. Modified rows show per-setting reset controls, and **Reset appearance** resets all Appearance settings (other than language). **Display language**, **About**, **View changelogs**, **Open Source licenses**, and **Storage & cache** open as inline sub-views inside Settings.
- **Mode switching & patching lock** - Switching **Expert mode** is only available when Settings is opened from Home; opening Settings from any workflow sub-screen locks the toggle (*"Return home to change mode"*). While patching runs, a top warning banner displays the active app, progress ring, and **View progress** button, and settings that affect patching output are locked until patching finishes; **Appearance**, **Diagnostics**, **About**, **Network**, **Notifications**, and **Storage & cache** remain interactive throughout.
- **About, Changelogs & Licenses** - **Settings → System → About** displays the application version with a live **Up to date** / **Update available** badge, **View changelogs**, **Documentation**, and **Open Source licenses**. The Changelog pane (also opened directly from update banners) features structured release notes parsed into categorized sections (*App support*, *Fixes*, *Improvements*, *New*, *Performance*, *Changes*) with change counters, clickable links, inline code chips, and release status badges (*Installed*, *Latest*, *Pre-release*).
- **Download missing app icons** *(Settings → System → Network)* - Icons extracted from local APKs or connected devices always display. When this toggle is on, Morphe also fetches missing Play Store icons from `publicmetadata.co.uk` (cached for 30 days; sends the app's package name). When off, apps without a local or device icon show their initial instead.
- **Keep original APKs** *(Settings → System → Files)* - after a successful patch, Morphe keeps a copy of the APK you patched in `morphe-data/original-apks/`, named `<package>-<version>.<ext>`, and the app's repatch dialog uses that copy from then on, so you can tidy up your Downloads folder without losing it. The segmented switch chooses **Copy** (the default), **Move**, which also removes the APK from where you picked it, or **Off**. When you **Forget** or **Uninstall** an app that has a kept APK, the dialog offers to delete that APK as well. When no **Save to** output folder is set, repatching from a kept APK saves the patched APK where the app's previous one was saved.
- **ADB & installation** *(Settings → System → ADB & installation)* - when **Auto-start ADB** is off, Morphe never starts the ADB server and installing is unavailable (when enabled, it shows a **Running** badge, or a **Get Platform Tools** button if ADB is missing). **Auto-install after patching** automatically installs (or root-mounts) finished APKs onto the selected connected device on the Result screen (pausing for confirmation if a warning such as a signature conflict is detected) and turns on **Install / Mount when finished** by default in batch patching. **Delete APK after installing** controls whether the patched APK stays on your computer after an ADB install (**Keep**, **After success**, or **Always** — removing it even if installation fails). **On signature conflict** defaults to **Ask every time** (keeping existing app data safe until you confirm **Replace and install** on the Result screen), or can be set to **Replace** to automatically uninstall conflicting apps (permanently erasing their app data) before installing; a shortcut links directly to **Signing** if you prefer to reuse the same keystore.
- **Route links to patched app** *(Settings → Advanced → After installing with ADB)* - when on, every ADB install is followed by routing the app's supported web links to the patched app (the [Link handling](#gui-expert-links) step, run automatically). A nested **Also disable stock app links** option also stops the original app from opening those links – applies when a rename patch is used and the stock app is installed. Both are reversible and need a connected device.
- **Check for updates** *(Settings → System → Updates)* - **Stable** checks stable releases only; **Dev** surfaces pre-releases and stable releases; **Off** disables update checks (defaults to **Dev** on dev builds, else **Stable**; **Dev** stays selected after updating to a stable release). When a newer release is found and you're running a signed release JAR in a writable folder, you can update in-app from the Home update banner, **Settings → System → About**, or **Changelog**: Morphe downloads the new JAR into `morphe-data/updates/`, verifies its cryptographic signature against the running JAR's signing certificate, swaps the JAR (renaming versioned `morphe-desktop-*-all.jar` files or updating symlinks and custom filenames in place), and restarts automatically (pausing at **Restart now** if a patch or batch run is active). Homebrew installs prompt `brew upgrade morphe`, and unsigned or read-only installs fall back to opening the release page.
- **Access tokens** *(Settings → Advanced → Access tokens)* - with **GitHub** and **GitLab** tabs and **Create a token on GitHub** / **Create a token on GitLab** shortcuts that pre-select the default scope (`public_repo` on GitHub - pick `repo` if you need access to private repositories - and `read_api` on GitLab). Morphe verifies tokens against the host's user API on view and save (as well as in live Settings health checks), showing the signed-in account name when valid or highlighting the tab and warning if expired or revoked (rejected tokens are skipped until replaced or removed). Saved tokens in `config.json` (`gitHubPat` / `gitLabPat`) take precedence, falling back to `GITHUB_TOKEN` / `GH_TOKEN` and `GITLAB_TOKEN` / `GL_TOKEN`.

<h4 id="gui-settings-output">Output file &amp; naming</h4>

Located under **Settings → Advanced → Output file**, this section controls where patched APKs are saved and how they are named (previewed live in **Your next patch** and honored by both the GUI and CLI when `-o` / `--out` is omitted):

- **Save to**: Choose **APK's folder** (default, saves next to the input APK) or **Custom…** to pick a fixed output directory. APKs kept or [downloaded](#gui-download-helpers) by Morphe are the exception: their patched APKs go where the app's previous one was saved, or to your home folder.
- **Folder per app**: When on (default), creates a subfolder named after the app inside the output directory.
- **File name**: Editable filename template (default `{app}-{version}-patches-{patches}`) with clickable token chips, a live example preview, unknown-token validation, and a **Reset** button. Tokens without a value automatically drop the literal separator immediately before them:

| Token | Inserts |
|---|---|
| `{app}` | App name |
| `{version}` | App version |
| `{patches}` | Patches version |
| `{package}` | Package name |
| `{arch}` | Architectures in the patched APK, `+`-joined: the kept ones when stripping, otherwise all of the APK's (`universal` if it has no native libraries) |
| `{apkVerCode}` | Version code from the patched APK's manifest |
| `{date}` | Patch date (`YYYY-MM-DD`) |
| `{time}` | Patch time (`HH-mm-ss`) |

<h4 id="gui-settings-signing">Signing</h4>

Located under **Settings → Advanced → Signing**, this is the GUI face of the `--keystore*` flags. Morphe signs every patched APK so it's installable; by default it uses a single shared keystore in its data folder (see [Where Morphe stores its files](#where-files-stored)) and reuses it across runs – Android only lets you update an installed app with an APK signed by the **same** key, so a stable keystore keeps re-patches installable over old builds. While using Morphe's default keystore, its credential fields are read-only; browse to a custom keystore or generate a new one to edit credentials.


| Control                   | What it does                                              |
|---------------------------|-----------------------------------------------------------|
| Keystore path + **Browse** | Point at your own keystore file                           |
| **Reset**                 | Revert to Morphe's auto-generated default keystore        |
| **Keystore password**     | Password for the keystore file (default: empty / same as key password) |
| **Key alias**             | The key entry's alias (default: `Morphe`)                 |
| **Key password**          | The key entry's password (default: `Morphe`)              |
| **Verify credentials**    | Check the keystore opens with the entered alias/passwords |
| **Generate keystore**     | Opens the **New keystore** dialog to enter keystore password (optional), alias, and key password, then pick a save location |
| **Certificate**           | View certificate alias, issuer, validity, and SHA-256 / SHA-1 fingerprints |
| **Export**                | Save the key as a `.p12` keystore that opens with the key password |

<p align="center">
  <img src="images/documentation/gui/keystore-setting.png" width="60%" alt="Keystore signing setting" style="vertical-align: middle"/>
</p>

<a id="gui-settings-signing-manager"></a>**Using the same key as Morphe Manager.** Desktop and Manager each generate their own key, so Android refuses to install an APK from one over an app patched by the other. Sign with one key in both to update such apps without uninstalling them:

1. In Morphe Manager, open **Settings → Backup → Signing key** and tap **Export**.
2. Move the file to your computer and keep it there. Desktop signs with the file where it is.
3. In Morphe Desktop, open **Settings → Advanced → Signing**, click **Browse**, and select it.
4. Click **Verify credentials**. A key Manager generated uses `Morphe` as both alias and key password, with the keystore password left empty. If you imported your own key into Manager, enter its alias and password.

To use the Desktop key in Manager instead, click **Export** here, move the file to your phone, and pick it with **Import** in the same Manager dialog. Apps already installed with the key you stop using have to be uninstalled once, which erases their data.

> [!WARNING]
> If Morphe can't find the configured keystore it warns *"Keystore not found – patching will fail until you restore it, pick another, or reset."* Use **Reset** to fall back to the default, or **Browse** to a valid one.

> [!NOTE]
> Morphe signs with **PKCS12** (`.p12` / `.pfx`), **BKS** and **JKS** (`.jks`) keystores as they are, telling them apart by their contents rather than their extension. Keystores it generates or exports are PKCS12, which other signing tools open too. (Same note as the CLI [`--keystore`](#subcommand-1-patch) flag.)

<h4 id="gui-settings-striplibs">Strip libs</h4>

Located under **Settings → Advanced → Strip libs**, choose which native-library architectures to keep in the patched APK; everything else is stripped, shrinking the file. This sets the default the Patch selection screen reports, and maps to the CLI's `--striplibs`.


| Architecture  | Use it for                             |
|---------------|----------------------------------------|
| `arm64-v8a`   | ARM 64-bit – most modern phones        |
| `armeabi-v7a` | ARM 32-bit – older phones              |
| `x86_64`      | Intel 64-bit – emulators / Chromebooks |
| `x86`         | Intel 32-bit – legacy emulators        |

<p align="center">
  <img src="images/documentation/gui/strip-libs-setting.png" width="60%" alt="Strip-libs setting" style="vertical-align: middle"/>
</p>

> [!WARNING]
> Only strip architectures your device doesn't use. If you keep just `arm64-v8a` and install on a 32-bit device (or the wrong emulator), the app won't run. When unsure, keep your phone's architecture (almost always `arm64-v8a`).

<h4 id="gui-settings-runtimelogs">Patched app runtime logs</h4>

Located under **Settings → Advanced → Diagnostics**, this debugging aid captures logcat from a connected device after a patched app crashes or misbehaves, to attach to a bug report. **Clear device logs** wipes logcat before you reproduce the issue; **Save device logs** then pulls the filtered output to a file. Both require a connected, ADB-authorized device.

<p align="center">
  <img src="images/documentation/gui/logcat-logs.png" width="60%" alt="Logcat Logs" style="vertical-align: middle"/>
</p>

<h4 id="gui-settings-developer">Developer options</h4>

This section is for people **building** patches and other developers. Off by default. Toggling it on unlocks patch-development tools under **Settings → Advanced → Developer** as well as folder source workflows. Please feel free to make a request in the issues tab if you feel a feature could be added here.

- **Fingerprint validation** – validate that each `match()` matches only one method (slower patching, useful when testing patches).
- **Android SDK verification** – verify patched DEX and APK files using Android SDK tools (`d8`, `zipalign`), with an **Android SDK directory** picker (**Auto-detected** / **Browse** / **Reset**).
- **Folder sources** – normally a local source points at a single `.mpp` file. With Developer options on, the add/edit source dialog gains a **Folder** button next to **File**. Pick a folder and Morphe always loads the **newest `.mpp`** inside it. Point it at your patch build-output directory once and you never re-pick the file: each rebuild is used on the next load. Clicking **Reload patches** (top-right of the [Sources page](#gui-expert-sources)) re-scans on demand, so a patch you just built shows up without leaving the screen. Build outputs like `*-sources.mpp` and `*-javadoc.mpp` are always ignored, and with Developer options enabled you can add your own **Ignored .mpp patterns** at the bottom of the Sources page.

> [!NOTE]
> Existing folder sources keep working even if you later turn Developer options back off. The toggle only gates *creating* them.

<h4 id="gui-settings-notifications">Notifications</h4>

Located under **Settings → System → Notifications**, Morphe can send system notifications when background tasks finish while Morphe isn't the focused window:

- **System notifications** (default On, with a **Send test** button)
- **Patching finished** (default On) – notify when patching succeeds or fails
- **Install finished or failed** (default On) – notify when ADB installation finishes or fails
- **Play a sound** (default Off) – plays the system notification sound

They're always native: Notification Center on macOS, notification banners on Windows, and `notify-send` on Linux (install libnotify if your distro doesn't ship it). If the desktop refuses one, for example because a similar notification was just shown, Morphe logs why instead of showing a fallback popup.

<h4 id="gui-settings-storage">Storage &amp; cache</h4><a id="gui-tools"></a>

Located under **Settings → System → Storage & cache**, clicking the storage row (or **Manage caches** / the footer **Disk** row) opens a dedicated inline sub-page featuring an interactive 3D stacked storage cylinder with a hover-linked legend showing total used and free disk space:


| Action | What it does |
|---|---|
| **Open app data** *(header)* | Open Morphe's data folder – the `morphe-data/` directory (see [Where Morphe stores its files](#where-files-stored)) |
| **Open logs** *(on the Logs row)* | Open the application logs folder (`morphe-data/logs/`) in your file manager |
| Per-category **Clear** / **Clear all** | Clear **Patches**, **Temporary files**, **Logs**, **App icon cache**, **Avatar cache**, and **Downloaded APKs** individually or all at once |

> [!NOTE]
> Patched APKs are never affected. Each clear action asks for confirmation and safely removes cached files from `morphe-data/`. Nothing is irreversible: patches, avatars, and app icons are re-fetched or extracted as needed, and a [download helper](#gui-download-helpers) can fetch a cleared APK again.

**Open Source licenses.** Accessible under **Settings → System → About → Open Source licenses**, this opens an inline searchable pane listing the open-source licenses for every third-party library Morphe bundles (alongside a **Notice** dialog with attribution details). Use the search box to filter by library name, SPDX ID, or coordinate – handy for license compliance, or just to see what's under the hood.

<p align="center">
  <img src="images/documentation/gui/licenses-browser.png" width="60%" alt="Open Source licenses pane" style="vertical-align: middle"/>
</p>

<h3 id="gui-adb">Installing to a device (ADB)</h3>

Morphe can push patched APKs straight to your phone over ADB:

1. Enable **Auto-start ADB** under **Settings → System → ADB & installation** (off by default).
2. Connect your phone via USB (or Wi-Fi debugging) with **USB debugging** enabled, and accept the authorization prompt on the device.
3. The **device indicator** in the top bar shows it; click to pick a device if several are connected.
4. After patching, click **Install on `<device>`** (or **Update on `<device>`**, or select multiple devices) on the Result screen and use **Open on device** once done — or click **Install** / **Install all** on the [Batch patching](#gui-batch) finished screen. You can also enable **Auto-install after patching**, **Delete APK after installing**, and **On signature conflict** under **Settings → System → ADB & installation**.

<p align="center">
  <img src="images/documentation/gui/device-indicator.png" width="60%" alt="Device Indicator" style="vertical-align: middle"/>
</p>

Device states you may see: **Ready** (good to go), **Unauthorized** (accept the USB-debugging prompt on the phone), **Offline** (reconnect / check the cable), and **No devices connected**.

> [!NOTE]
> ADB is entirely optional: it only powers install-to-device. You can always patch without it and install the output APK manually.

<h2 id="cli">CLI</h2>

Prefer the terminal, or automating Morphe in a script or CI? The CLI exposes everything the [GUI](#gui) does – if you just want to patch an app, the GUI above is the easier path.

The CLI suite is an extremely powerful tool.
It has some general flags but is mainly divided into 5 main sub-commands (and they all lived in harmony, until the fire nation attacked. Caught that reference?):

![img.png](images/documentation/cli/cli_overview.png)

<h3 id="general-flags">General flags</h3>

#### `-h`, `--help`:

Shows all the general flags and sub commands available.

```
# Downloaded JAR:
java -jar morphe-desktop-*-all.jar --help

# Homebrew:
morphe --help
```

#### `-V`, `--version`:

Shows the current version of the morphe-desktop.jar

```
java -jar morphe-desktop-*-all.jar --version
```

<h3 id="subcommand-1-patch">Subcommand 1: <code>patch</code></h3>

This is the most fundamental sub-command. Add the `patch` keyword to run this sub-command.

```
# Downloaded JAR:
java -jar morphe-desktop-*-all.jar patch [flag/s]

# Homebrew:
morphe patch [flag/s]
```

Here is a quick lookup for all the flags under this subcommand:


| Flag                           | Description                                                                        |
|--------------------------------|------------------------------------------------------------------------------------|
| `-p`, `--patches`              | Paths to .mpp files, directories, or remote repos/PRs (repeatable, one per bundle) |
| `--prerelease`                 | Fetch latest dev pre-release instead of stable release                             |
| *(positional arg)*             | APK file to patch                                                                  |
| `-o`, `--out`                  | Path to save the patched APK to                                                    |
| `-e`, `--enable`               | Enable a patch by name                                                             |
| `--ei`                         | Enable a patch by index                                                            |
| `-d`, `--disable`              | Disable a patch by name                                                            |
| `--di`                         | Disable a patch by index                                                           |
| `-O`, `--options`              | Set patch option values (e.g.`-Okey=value`)                                        |
| `--exclusive`                  | Disable all patches except explicitly enabled ones                                 |
| `-f`, `--force`                | Skip APK version compatibility check                                               |
| `-i`, `--install`              | Install to ADB device (optional serial)                                            |
| `--mount`                      | Install by mounting over existing app (requires root)                              |
| `--keystore`                   | Path to keystore file for signing                                                  |
| `--keystore-password`          | Keystore password                                                                  |
| `--keystore-entry-alias`       | Alias of the key pair in the keystore                                              |
| `--keystore-entry-password`    | Password for the keystore entry                                                    |
| `--signer`                     | Signer name in the APK signature                                                   |
| `--unsigned`                   | Skip signing the final APK                                                         |
| `--keep-signature`             | Keep the signature of the input APK instead of signing the patched APK             |
| `-t`, `--temporary-files-path` | Path to store temp files                                                           |
| `--disable-purge`              | Keep this run's scratch files (deleted after patching by default)                  |
| `--save-original`              | Keep the input APK in `morphe-data/original-apks/`: `COPY`, `MOVE`, or `OFF`        |
| `--striplibs`                  | Architectures to keep, comma-separated (e.g.`arm64-v8a,x86`)                       |
| `--verify-with-sdk`            | Verify the patched DEX/APK using an Android SDK                                    |
| `--validate`                   | Verify each fingerprint `match()` matches only one method    |
| `--continue-on-error`          | Continue patching if a patch fails                                                 |
| `--options-file`               | Path to options JSON file                                                          |
| `--options-update`             | Auto-update options JSON file after patching                                       |
| `-r`, `--result-file`          | Path to save patching result JSON                                                  |

> [!NOTE]
> The examples used for each flag below only show the usage of that specific flag, but in practice, you'll almost always combine multiple flags together to customize your patching. Here's an example of a more complete command:
>
> ```
> java -jar morphe-desktop-*-all.jar patch -p patches.mpp -o your_app_patched.apk --striplibs arm64-v8a --force --continue-on-error -d "change package name" -d "spoof signature" "your_app.apk"
> ```

#### `-p`, `--patches`:

Required: Yes

Default: -

This flag specifies the patch file(s) to apply to your APK. You can pass local `.mpp` file paths, directories containing `.mpp` files, or remote URLs (GitHub/GitLab/Codeberg repos, GitHub pull requests, or `.json` bundle manifests), and you can repeat `-p` to combine several bundles in one run (see [Using multiple patch bundles](#using-multiple-bundles) below). When a directory is provided, Morphe automatically detects and resolves the newest `.mpp` bundle inside it. When a remote URL is provided, Morphe checks it against the remote source blocklist (cached in `morphe-data/blocked-sources.json` for offline runs), refuses blocked sources, and downloads and caches allowed bundles on disk for future runs.

```
# Local file or directory:
java -jar morphe-desktop-*-all.jar patch --patches patches-*.mpp your_app.apk
java -jar morphe-desktop-*-all.jar patch --patches /path/to/patches/ your_app.apk
```

You can also pass a GitHub, GitLab (including nested groups such as `https://gitlab.com/group/subgroup/morphe-patches`), Codeberg, or `.json` bundle URL:

```
java -jar morphe-desktop-*-all.jar patch --patches https://github.com/MorpheApp/morphe-patches your_app.apk
java -jar morphe-desktop-*-all.jar patch --patches https://gitlab.com/MorpheApp/morphe-patches your_app.apk
```

Or a specific release tag or Pull Request URL:

```
java -jar morphe-desktop-*-all.jar patch --patches https://github.com/MorpheApp/morphe-patches/releases/tag/v1.0.0 your_app.apk
java -jar morphe-desktop-*-all.jar patch --patches https://github.com/MorpheApp/morphe-patches/pull/123 your_app.apk
```

> [!NOTE]
> Downloading patch bundles from GitHub Pull Requests, private GitHub/GitLab repositories (including nested GitLab groups), or higher-rate-limit GitHub endpoints requires a Personal Access Token:
>
> - **GitHub** ([github.com/settings/tokens](https://github.com/settings/tokens)): classic token with `public_repo` scope for GitHub Actions PR artifacts and higher rate limits, or `repo` scope for private repositories.
> - **GitLab** ([gitlab.com/-/user_settings/personal_access_tokens](https://gitlab.com/-/user_settings/personal_access_tokens)): Personal Access Token with `read_api` scope for private GitLab repositories and nested groups.
>
> Configure tokens via:
>
> - **Environment variables** (CLI): `export GITHUB_TOKEN="ghp_your_token"` (or `GH_TOKEN`), `export GITLAB_TOKEN="glpat-your_token"` (or `GL_TOKEN`)
> - **Settings UI / Config**: In the GUI under **Settings &rarr; Advanced &rarr; Access tokens** (includes **GitHub** and **GitLab** tabs with one-click token creation links)

<h5 id="using-multiple-bundles">Using multiple patch bundles</h5>

`-p` can be repeated to combine several `.mpp` bundles in a single run:

```
java -jar morphe-desktop-*-all.jar patch -p patches-a.mpp -p patches-b.mpp your_app.apk
```

The **name-based** selection flags (`-e`, `-d`, `-O`) apply to the bundle they follow. Each `-p` starts a new bundle, and the selections after it belong to that bundle until the next `-p`:

```
java -jar morphe-desktop-*-all.jar patch -p patches-a.mpp -e "A patch from bundle A" -p patches-b.mpp -d "A patch from bundle B" your_app.apk
```

**Index-based** selections (`--ei`/`--di`) are the exception. Their numbers refer to the combined list across all supplied bundles, not a single one. Run `list-patches` with the same set of `--patches` files to see the combined numbering:

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches-a.mpp --patches patches-b.mpp
```

Then enable/disable by those combined indices. The index points to a patch no matter which bundle it came from, so its position relative to each `-p` doesn't matter:

```
java -jar morphe-desktop-*-all.jar patch -p patches-a.mpp -p patches-b.mpp --ei 57 --di 12 your_app.apk
```

#### `--prerelease`:

Required: No

Default: `false`

When using a GitHub, GitLab, Codeberg, or code-host `.json` URL with `--patches`, fetch the latest dev pre-release instead of the latest stable release. If no dev pre-release is found on the repository, Morphe falls back to the latest stable release automatically.

```
java -jar morphe-desktop-*-all.jar patch --patches https://github.com/MorpheApp/morphe-patches --prerelease your_app.apk
```

#### Positional argument (APK file):

Required: Yes

Default: -

The APK file you want to patch. This is passed directly without a flag name, at the end of the command.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp your_app.apk
```

> [!NOTE]
> Morphe also supports `.apkm`, `.xapk`, and `.apks` files (split APK bundles). If you pass one of these, Morphe will automatically merge the splits into a single APK before patching.

#### `-o`, `--out`:

Required: No

Default: a subfolder named after the app, created next to the input APK – `<app>/<app>-<appVersion>-patches-<patchesVersion>.apk`

Specify a custom output path for the patched APK. When omitted, Morphe honors the **Output file** folder, **Folder per app**, and **File name** pattern saved in `config.json` (configured under **Settings → Advanced → Output file**).

> [!NOTE]
> `<appVersion>` in the default name is read from the APK's manifest (`versionName`). Patching two different versions of the same app therefore produces two differently-named files instead of overwriting each other, even when the input files happen to share a name (for example both called `base.apk`).

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -o /path/to/output.apk your_app.apk
```

#### `-e`, `--enable`:

Required: No

Default: -

Enable a specific patch by its exact name. Can be used multiple times to enable several patches.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -e "Patch name" -e "Another patch" your_app.apk
```

> [!NOTE]
> If a bundle has several patches of the same name for your app, the plain name selects the one made for that app. The others are numbered, such as `"Patch name (2)"`, here and in `-d`. The log lists the ones left out by those names.

#### `--ei`:

Required: No

Default: -

Enable a specific patch by its index number. Can be used multiple times. Use `list-patches` to find the index of each patch.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --ei 1 --ei 5 your_app.apk
```

#### `-d`, `--disable`:

Required: No

Default: -

Disable a specific patch by its exact name. Can be used multiple times.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -d "Patch name" your_app.apk
```

#### `--di`:

Required: No

Default: -

Disable a specific patch by its index number. Can be used multiple times. Use `list-patches` to find the index of each patch.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --di 456 your_app.apk
```

> [!TIP]
> You can combine `-e`, `-d`, `--ei`, `--di` and `--exclusive` in the same command.
>
> ```
> java -jar morphe-desktop-*-all.jar patch -p patches.mpp --exclusive -e "Patch name" --ei 123 your_app.apk
> ```

#### `-O`, `--options`:

Required: No

Default: -

Set option values for patches. Options are key-value pairs passed alongside patch enable flags. To set a value to null, omit the value.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -e "Patch name" -Okey1=value1 -Okey2=value2 your_app.apk
```

To set an option to null:

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -e "Patch name" -Okey1 your_app.apk
```

> [!WARNING]
> Option values are typed. Setting a value with the wrong type can cause the patch to fail. Use `list-patches --with-options` to inspect expected option types.
>
> Common types: `Boolean` (`true`/`false`), `String` (`"text"`), `Int` (`123`), `Long` (`123L`), `Float` (`1.0` / `1.0f`), `List` (`[item1,item2]`), and `File` (`/path/to/file`).

#### `--exclusive`:

Required: No

Default: `false`

Disable all patches except the ones you explicitly enable with `-e` or `--ei`. Useful when you only want a specific set of patches applied.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --exclusive -e "Patch name" your_app.apk
```

#### `-f`, `--force`:

Required: No

Default: `false`

Skip the APK version compatibility check. By default, Morphe will warn you and skip patches that aren't compatible with your APK's version. This flag forces all compatible patches to run regardless.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --force your_app.apk
```

> [!TIP]
> Patches are built for specific app versions.
> If you're using versions that are newer or older than the recommended ones, Morphe will skip all the incompatible patches (which is almost all of them since the version don't match) by default. **Use `--force` to apply them anyway** - they may still work fine, especially on recent versions.

#### `-i`, `--install`:

Required: No

Default: -

Automatically install the patched APK to a connected ADB device after patching.

If no serial is provided, Morphe installs to the first connected device. You can optionally specify a device serial.

```
# Install to default connected device:
java -jar morphe-desktop-*-all.jar patch -p patches.mpp your_app.apk -i
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -i --mount your_app.apk

# Install to a specific device by serial:
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -i SERIAL123 your_app.apk
```

> [!TIP]
> Make sure ADB is working before using this flag:
>
> ```
> adb shell exit
> ```

#### `--mount`:

Required: No

Default: `false`

Install the patched APK by mounting it on top of the original app. Requires root access and the original app to be installed on the device.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -i --mount your_app.apk
```

> [!NOTE]
> Make sure you have root permissions:
>
> ```
> adb shell su -c exit
> ```

#### `--keystore`:

Required: No

Default: the shared `morphe-data/morphe.keystore` (see [Where Morphe stores its files](#where-files-stored))

Path to a keystore file containing a private key and certificate pair to sign the patched APK with. If not specified, Morphe uses a single shared keystore in its data folder – auto-creating it on the first run and reusing it afterwards. Reusing one keystore is intentional: Android only lets you update an installed app with an APK signed by the **same** key, so a stable keystore means you can re-patch and reinstall over a previous build.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --keystore /path/to/keystore.p12 your_app.apk
```

> [!NOTE]
> The patcher signs with **PKCS12** (`.p12`/`.pfx`), **BKS** and **JKS** (`.jks`) keystores as they are, detecting the format from the file's contents (not its extension). The keystore it creates on the first run is PKCS12.

#### `--keystore-password`:

Required: No

Default: the key entry password (`--keystore-entry-password`), or none for a BKS keystore

Password to open the **keystore file** itself. A PKCS12 keystore conventionally shares the key *entry* password, which is how Morphe creates its default keystore, so you typically only need this flag when supplying your own keystore whose store password differs.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --keystore keystore.jks --keystore-password "mypassword" your_app.apk
```

> [!NOTE]
> The CLI and the Morphe Manager Android app share the same keystore defaults (alias `"Morphe"`, password `"Morphe"`), so a keystore generated by either tool works in the other without extra flags.

#### `--keystore-entry-alias`:

Required: No

Default: `"Morphe"`

The alias of the private key entry inside the keystore.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --keystore keystore.jks --keystore-entry-alias "my-alias" your_app.apk
```

#### `--keystore-entry-password`:

Required: No

Default: `"Morphe"`

Password for the specific keystore entry.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --keystore keystore.jks --keystore-entry-password "mypassword" your_app.apk
```

#### `--signer`:

Required: No

Default: `"Morphe"`

The name of the signer embedded in the APK signature.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --signer "My Signer" your_app.apk
```

#### `--unsigned`:

Required: No

Default: `false`

Skip signing the patched APK entirely. The output APK will not be signed and cannot be installed directly on a device without signing it separately.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --unsigned your_app.apk
```

#### `--keep-signature`:

Required: No

Default: `false`

Copy the signature of the input APK to the patched APK instead of signing it with a keystore. This covers the v1 signature files and the APK Signing Block with the v2 and v3 signatures. For a split bundle, the signature of its base APK is used. Patching fails right away if the input APK is not signed. Cannot be combined with `--unsigned`, and the `--keystore` and `--signer` options have no effect.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --keep-signature your_app.apk
```

> [!WARNING]
> The original signature is not valid for the patched APK. Android refuses to install it unless the device is rooted and has signature verification disabled.

#### `-t`, `--temporary-files-path`:

Required: No

Default: `morphe-data/tmp/` next to the JAR (falls back to `~/morphe/tmp/`)

Path to a directory where Morphe stores temporary files during patching.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -t /tmp/morphe-temp your_app.apk
```

#### `--disable-purge`:

Required: No

Default: `false`

By default, this run's scratch files are deleted once patching finishes. Pass this flag to keep them instead - useful for debugging a failed patch. Does not affect cached patches, other sessions, or config.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --disable-purge your_app.apk
```

#### `--save-original`:

Required: No

Default: `OFF`

Keeps the input APK in `morphe-data/original-apks/` after a successful patch, named `<package>-<version>.<ext>`. Only the latest kept version of each app stays: keeping a new one replaces the copy of the earlier version. The patch history then points at the kept APK, so the app can be repatched after the input APK is gone, and patching a kept APK again without `-o` saves the patched APK where the run that kept it saved its own.


| Value  | Description                                                                                       |
|--------|---------------------------------------------------------------------------------------------------|
| `COPY` | Copies the input APK there and leaves it where it is.                                             |
| `MOVE` | Copies the input APK there, then deletes it from where it was.                                    |
| `OFF`  | Doesn't keep the input APK. Default when **Keep original APKs** was never set in the GUI.         |

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --save-original MOVE your_app.apk
```

#### `--striplibs`:

Required: No

Default: -

Comma-separated list of native library architectures to **keep**. All other architectures will be stripped from the APK, reducing file size.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --striplibs arm64-v8a,armeabi-v7a your_app.apk
```

#### `--verify-with-sdk`:

Required: No

Default: - (verification is skipped)

Verify the patched DEX and APK files using a local Android SDK after patching. Helpful for catching corrupt output before installing on a device. Pass a path to your SDK install directory, or pass the flag without a path to let Morphe auto-discover one.

Unpatched apps can already have DEX problems, such as library code that refers to a class the app does not include. If the patched DEX files have any problems, the original DEX files are verified as well, and only problems the original does not have make patching fail.

Patched code that uses a method or field the app does not have is logged as a warning and does not make patching fail, as extensions can have code for other versions of the app. Check that such code does not run for the version you patched.

If `d8` also fails on an original DEX file, Morphe logs a warning instead, as `d8` cannot tell whether the patched file has a new problem.

```
# Specify SDK path explicitly:
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --verify-with-sdk /path/to/android-sdk your_app.apk

# Auto-discover SDK (place the flag after the APK or before another flag):
java -jar morphe-desktop-*-all.jar patch -p patches.mpp your_app.apk --verify-with-sdk
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --verify-with-sdk --unsigned your_app.apk
```

> [!NOTE]
> When you pass `--verify-with-sdk` without a path, Morphe resolves the SDK in this order:
>
> 1. `$ANDROID_HOME`
> 2. `$ANDROID_SDK_ROOT`
> 3. OS-default install location:
>    - macOS: `~/Library/Android/sdk`
>    - Windows: `~/AppData/Local/Android/Sdk`
>    - Linux: `~/Android/Sdk`
>
> If none of those resolve to a real SDK, Morphe errors out with a hint to either set one of the env vars or supply a path explicitly.

#### `--validate`:

Required: No

Default: `false`

For patch developers. Forces every fingerprint `match()` to behave like `matchSingle()`, so patching fails if a fingerprint matches more than one method. This verifies a fingerprint cannot match a different method if a later version of the app changes the order of its classes or methods. Usage of `matchAll()` is unaffected. Patching is slower, because each fingerprint searches all classes.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --validate your_app.apk
```

#### `--continue-on-error`:

Required: No

Default: `false`

By default, patching stops on the first patch failure. This flag lets Morphe continue applying the remaining patches even if one fails.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --continue-on-error your_app.apk
```

#### `--options-file`:

Required: No

Default: -

Path to a JSON file that controls which patches are enabled/disabled and their option values. Generate one using the `options-create` subcommand.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --options-file options.json your_app.apk
```

> [!NOTE]
> If the file you specify doesn't exist yet, Morphe will automatically generate one with default values at that path and use it for the current patch. This means you can skip `options-create` entirely - just pass a path to a non-existent file and Morphe will create it for you.

> [!NOTE]
> Command-line flags (`-e`, `-d`, `--ei`, `--di`, `-O`) take precedence over the options and selections defined in `--options-file`.

> [!TIP]
> The options file is great for repeatable patching. Generate it once (either with `options-create` or by letting `--options-file` auto-generate it), tweak it, and reuse it every time you patch.

#### `--options-update`:

Required: No

Default: `false`

Automatically update the options JSON file after patching to reflect the current patches. Without this flag, the file is left unchanged. New patches get added, removed patches get cleaned up.

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --options-file options.json --options-update your_app.apk
```

#### `-r`, `--result-file`:

Required: No

Default: -

Path to save a JSON file containing the patching result. The file records:

- the package name and version of the patched app
- whether patching succeeded overall
- the result of each patching step
- the list of applied patches
- the list of failed patches, with their error details

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -r result.json your_app.apk
```

---

<h3 id="subcommand-2-list-patches">Subcommand 2: <code>list-patches</code></h3>

Lists all available patches from the supplied MPP files. Useful for finding patch names, indices, compatible packages, and options before patching.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp [flag/s]
```

Here is a quick lookup for all the flags under this subcommand:


| Flag                             | Description                                            |
|----------------------------------|--------------------------------------------------------|
| `--patches`                      | Paths to .mpp files, directories, or remote repos/PRs  |
| `--prerelease`                   | Fetch latest dev pre-release instead of stable release |
| `--out`                          | Write patch list to a file instead of stdout           |
| `-d`, `--with-descriptions`      | Show patch descriptions                                |
| `-p`, `--with-packages`          | Show compatible packages                               |
| `-v`, `--with-versions`          | Show compatible versions                               |
| `-o`, `--with-options`           | Show patch options                                     |
| `-u`, `--with-universal-patches` | Include patches compatible with any app                |
| `-i`, `--index`                  | Show patch index                                       |
| `-f`, `--filter-package-name`    | Filter patches by package name                         |
| `-x`, `--include-experimental`   | Include experimental app versions in the output        |

#### `--patches`:

Required: Yes

Default: -

One or more paths to `.mpp` patch files, directories containing `.mpp` files, or remote repository URLs (GitHub/GitLab/Codeberg repos, GitHub pull requests, or `.json` bundle manifests) to list patches from. When a directory is provided, Morphe automatically detects and resolves the newest `.mpp` bundle inside it. When a remote URL is provided, Morphe downloads the bundle and caches it on disk for future runs.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp
java -jar morphe-desktop-*-all.jar list-patches --patches /path/to/patches/
java -jar morphe-desktop-*-all.jar list-patches --patches https://github.com/MorpheApp/morphe-patches
```

#### `--prerelease`:

Required: No

Default: `false`

When using a GitHub, GitLab, Codeberg, or code-host `.json` URL with `--patches`, fetch the latest dev pre-release instead of the latest stable release (automatically falling back to the other channel if the preferred channel is not available).

```
java -jar morphe-desktop-*-all.jar list-patches --patches https://github.com/MorpheApp/morphe-patches --prerelease
```

#### `--out`:

Required: No

Default: -

Write the patch list to a file instead of printing to stdout. Useful in environments where `>` redirection is not available.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --out patches-list.txt
```

#### `-d`, `--with-descriptions`:

Required: No

Default: `true`

Show the description of each patch. Enabled by default - use `--with-descriptions=false` to hide them.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --with-descriptions=false
```

#### `-p`, `--with-packages`:

Required: No

Default: `false`

Show the packages each patch is compatible with.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --with-packages
```

#### `-v`, `--with-versions`:

Required: No

Default: `false`

Show the compatible app versions for each patch. Requires `--with-packages` to be useful.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --with-packages --with-versions
```

#### `-o`, `--with-options`:

Required: No

Default: `false`

Show the configurable options for each patch, including their keys, types (`Boolean`, `String`, `Int`, `Long`, `Float`, `List`, `File`), default values, and possible values.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --with-options
```

#### `-u`, `--with-universal-patches`:

Required: No

Default: `true`

Include patches that are compatible with any app (universal patches). Use `--with-universal-patches=false` to only show patches targeting specific packages.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --with-universal-patches=false
```

#### `-i`, `--index`:

Required: No

Default: `true`

Show the index of each patch. The index can be used with `--ei` and `--di` in the `patch` subcommand.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp
```

#### `-f`, `--filter-package-name`:

Required: No

Default: -

Only show patches that are compatible with the specified package name.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --filter-package-name com.google.android.youtube
```

#### `-x`, `--include-experimental`:

Required: No

Default: `false`

By default, only stable app versions are listed. Pass this flag to also include experimental versions.

```
java -jar morphe-desktop-*-all.jar list-patches --patches patches.mpp --include-experimental
```

---

<h3 id="subcommand-3-list-versions">Subcommand 3: <code>list-versions</code></h3>

Lists the most common compatible app versions for the patches in the supplied MPP files. Useful for knowing which APK version to download before patching.

```
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp [flag/s]
```

Here is a quick lookup for all the flags under this subcommand:


| Flag                           | Description                                            |
|--------------------------------|--------------------------------------------------------|
| `--patches`                    | Paths to .mpp files, directories, or remote repos/PRs  |
| `--prerelease`                 | Fetch latest dev pre-release instead of stable release |
| `-f`, `--filter-package-names` | Filter by package names                                |
| `-u`, `--count-unused-patches` | Include unused patches in the version count            |
| `-x`, `--include-experimental` | Include experimental app versions in the output        |

#### `--patches`:

Required: Yes

Default: -

One or more paths to `.mpp` patch files, directories containing `.mpp` files, or remote repository URLs (GitHub/GitLab/Codeberg repos, GitHub pull requests, or `.json` bundle manifests). When a directory is provided, Morphe automatically detects and resolves the newest `.mpp` bundle inside it. When a URL is provided, Morphe downloads the bundle and caches it on disk for future runs.

```
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp
java -jar morphe-desktop-*-all.jar list-versions --patches /path/to/patches/
java -jar morphe-desktop-*-all.jar list-versions --patches https://github.com/MorpheApp/morphe-patches
```

#### `--prerelease`:

Required: No

Default: `false`

When using a GitHub, GitLab, Codeberg, or code-host `.json` URL with `--patches`, fetch the latest dev pre-release instead of the latest stable release (automatically falling back to the other channel if the preferred channel is not available).

```
java -jar morphe-desktop-*-all.jar list-versions --patches https://github.com/MorpheApp/morphe-patches --prerelease
```

#### `-f`, `--filter-package-names`:

Required: No

Default: -

Only show versions for the specified package names. Can be used to check versions for a specific app, or specified multiple times to filter for multiple apps.

```
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp -f com.google.android.youtube
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp -f com.google.android.youtube -f com.google.android.apps.youtube.music
```

#### `-u`, `--count-unused-patches`:

Required: No

Default: `false`

Include patches that are not enabled by default when calculating the most common compatible versions. By default, only patches that are enabled are counted.

```
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp --count-unused-patches
```

#### `-x`, `--include-experimental`:

Required: No

Default: `false`

By default, only stable app versions are counted and shown. Pass this flag to also include experimental versions.

```
java -jar morphe-desktop-*-all.jar list-versions --patches patches.mpp --include-experimental
```

---

<h3 id="subcommand-4-options-create">Subcommand 4: <code>options-create</code></h3>

Creates or updates an options JSON file for controlling which patches are enabled/disabled and their option values. The generated file can be passed to the `patch` subcommand with `--options-file`.

```
java -jar morphe-desktop-*-all.jar options-create [flag/s]
```

Here is a quick lookup for all the flags under this subcommand:


| Flag                           | Description                                            |
|--------------------------------|--------------------------------------------------------|
| `--patches`                    | Paths to .mpp files, directories, or remote repos/PRs  |
| `--prerelease`                 | Fetch latest dev pre-release instead of stable release |
| `-o`, `--out`                  | Path to the output JSON file                           |
| `-f`, `--filter-package-name`  | Filter patches by package name                         |

#### `-p`, `--patches`:

Required: Yes

Default: -

One or more paths to `.mpp` patch files, directories containing `.mpp` files, or remote repository URLs (GitHub/GitLab/Codeberg repos, GitHub pull requests, or `.json` bundle manifests) to generate options from. When a directory is provided, Morphe automatically detects and resolves the newest `.mpp` bundle inside it. Multiple `-p` flags can be supplied to include options from multiple bundles in a single file. When a URL is provided, Morphe downloads the bundle and caches it on disk for future runs.

```
java -jar morphe-desktop-*-all.jar options-create -p patches.mpp -o options.json
java -jar morphe-desktop-*-all.jar options-create -p /path/to/patches/ -o options.json
java -jar morphe-desktop-*-all.jar options-create -p https://github.com/MorpheApp/morphe-patches -o options.json
```

#### `--prerelease`:

Required: No

Default: `false`

When using a GitHub, GitLab, Codeberg, or code-host `.json` URL with `--patches`, fetch the latest dev pre-release instead of the latest stable release (automatically falling back to the other channel if the preferred channel is not available).

```
java -jar morphe-desktop-*-all.jar options-create -p https://github.com/MorpheApp/morphe-patches --prerelease -o options.json
```

#### `-o`, `--out`:

Required: Yes

Default: -

Path to the output JSON file. If the file already exists, Morphe merges the current patches into it - preserving your existing settings, adding new patches, and removing patches that no longer exist. If the existing file is corrupted or contains invalid JSON, Morphe warns and regenerates a fresh options file.

```
java -jar morphe-desktop-*-all.jar options-create -p patches.mpp -o options.json
```

> [!TIP]
> Run this command again after updating your .mpp file to keep your options file in sync. Existing settings are preserved.

#### `-f`, `--filter-package-name`:

Required: No

Default: -

Only include patches compatible with the specified package name in the generated options file.

```
java -jar morphe-desktop-*-all.jar options-create -p patches.mpp -o options.json -f com.google.android.youtube
```

#### Options JSON Workflow

The options JSON file lets you save your patch preferences and reuse them across multiple patching sessions. Here's the typical workflow:

**Step 1: Generate the options file**

Use `options-create` to generate a JSON file with all available patches and their default settings:

```
java -jar morphe-desktop-*-all.jar options-create -p patches.mpp -o options.json
```

**Step 2: Edit the file**

Open `options.json` in any text editor. You can enable/disable patches and set option values. The file contains a list of patch bundles, each with patch entries that look like:

```json
{
  "patchName": {
    "enabled": true,
    "options": {
      "optionKey": "optionValue"
    }
  }
}
```

Set `"enabled": false` to disable a patch, or change option values as needed.

**Step 3: Patch using the options file**

Pass your customized options file to the `patch` command:

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp --options-file options.json your_app.apk
```

**Step 4: Keep the file in sync (optional)**

When you update your .mpp file to a newer version, patches may be added or removed. You have two ways to sync:

- Re-run `options-create` - this merges new patches in while preserving your existing settings:

  ```
  java -jar morphe-desktop-*-all.jar options-create -p patches.mpp -o options.json
  ```
- Use `--options-update` during patching - this auto-updates the file after patching:

  ```
  java -jar morphe-desktop-*-all.jar patch -p patches.mpp --options-file options.json --options-update your_app.apk
  ```

> [!NOTE]
> CLI flags (`-e`, `-d`, `--ei`, `--di`, `-O`) always take precedence over the options file. If you enable a patch via CLI that the options file disables, the CLI wins. Morphe will log when this happens.

> [!TIP]
> You can also skip `options-create` entirely. If you pass `--options-file` with a path that doesn't exist yet, Morphe will auto-generate the file with defaults for you.

---

<h3 id="subcommand-5-utility">Subcommand 5: <code>utility</code></h3>

Parent command for utility operations. It allows for things like manually installing or uninstalling apps via ADB, clearing the cache directory, or self-updating Morphe Desktop. Has four sub-subcommands: `install`, `uninstall`, `clear-cache`, and `update`.

<h4 id="utility-install"><code>utility install</code></h4>

Manually install an APK file to one or more ADB-connected devices.

```
java -jar morphe-desktop-*-all.jar utility install [flag/s] [device-serial...]
```


| Flag               | Description                                                               |
|--------------------|---------------------------------------------------------------------------|
| `-a`, `--apk`      | APK file to install                                                       |
| `-m`, `--mount`    | Mount over an existing app (requires package name and root)               |
| `--route-links`    | After installing, route the app's supported web links to it ("open with") |
| `--disable-stock`  | With`--route-links`: also stop the named stock package from handling them |
| *(positional arg)* | ADB device serial(s)                                                      |

##### `-a`, `--apk`:

Required: Yes

Default: -

Path to the APK file you want to install.

```
java -jar morphe-desktop-*-all.jar utility install -a patched_app.apk
```

##### `-m`, `--mount`:

Required: No

Default: -

Mount the APK on top of an existing app instead of a regular install. Pass the package name of the app to mount over. Requires root access.

```
java -jar morphe-desktop-*-all.jar utility install -a patched_app.apk -m com.google.android.youtube
```

##### `--route-links`:

Required: No

Default: -

After installing, route the app's supported web links to it ("open with"), so they open in the patched app instead of the browser or the stock app. The package name is read from the APK, so no value is needed.

```
java -jar morphe-desktop-*-all.jar utility install -a patched_app.apk --route-links
```

##### `--disable-stock`:

Required: No

Default: -

Use with `--route-links`. Also stops the named stock package from handling those links – needed when a rename patch was applied and the original app is still installed.

```
java -jar morphe-desktop-*-all.jar utility install -a patched_youtube.apk --route-links --disable-stock com.google.android.youtube
```

##### Positional argument (device serials):

Required: No

Default: First connected device

One or more ADB device serials to install to. If not provided, installs to the first connected device.

```
java -jar morphe-desktop-*-all.jar utility install -a patched_app.apk SERIAL1 SERIAL2
```

---

<h4 id="utility-uninstall"><code>utility uninstall</code></h4>

Manually uninstall a patched app from one or more ADB-connected devices.

```
java -jar morphe-desktop-*-all.jar utility uninstall [flag/s] [device-serial...]
```


| Flag                   | Description                          |
|------------------------|--------------------------------------|
| `-p`, `--package-name` | Package name of the app to uninstall |
| `-u`, `--unmount`      | Unmount instead of uninstall         |
| *(positional arg)*     | ADB device serial(s)                 |

##### `-p`, `--package-name`:

Required: Yes

Default: -

The package name of the app to uninstall.

```
java -jar morphe-desktop-*-all.jar utility uninstall -p com.google.android.youtube
```

##### `-u`, `--unmount`:

Required: No

Default: `false`

If the app was installed by mounting (using `--mount`), use this flag to unmount it instead of a regular uninstall.

```
java -jar morphe-desktop-*-all.jar utility uninstall -p com.google.android.youtube --unmount
```

##### Positional argument (device serials):

Required: No

Default: First connected device

One or more ADB device serials to uninstall from. If not provided, uninstalls from the first connected device.

```
java -jar morphe-desktop-*-all.jar utility uninstall -p com.google.android.youtube SERIAL1 SERIAL2
```

<h4 id="utility-clear-cache"><code>utility clear-cache</code></h4>

Delete Morphe's cached data: downloaded patch files, logs, temporary scratch files, cached avatars, cached app icons, and APKs fetched by [download helpers](#gui-download-helpers) (`downloaded-apks/`). By default it clears all categories and prints a confirmation message.

```
java -jar morphe-desktop-*-all.jar utility clear-cache [flag/s]
```


| Flag                | Description                                                       |
|---------------------|-------------------------------------------------------------------|
| `--info`            | Show current cache usage breakdown without clearing               |
| `--patches`         | Target only cached patch bundles (`patches/`)                     |
| `--logs`            | Target only log files (`logs/`)                                   |
| `--temp`            | Target only temporary scratch files (`tmp/`)                      |
| `--avatars`         | Target only cached remote avatars (`avatars/`)                    |
| `--app-icons`       | Target only cached app icons (`app-icons/`)                       |
| `--downloaded-apks` | Target only APKs fetched by download helpers (`downloaded-apks/`) |

##### `--info`:

Required: No

Default: `false`

Inspect disk usage and file counts across cache categories without deleting any files:

```
java -jar morphe-desktop-*-all.jar utility clear-cache --info
```

<h4 id="utility-update"><code>utility update</code></h4>

Check for newer Morphe Desktop releases and install signed updates directly from the terminal.

```
java -jar morphe-desktop-*-all.jar utility update [flag/s]
```


| Flag            | Description                                         |
|-----------------|-----------------------------------------------------|
| `-c`, `--check` | Check for updates without downloading or installing |
| `--channel`     | Release channel to check (`STABLE` or `DEV`)        |

##### `-c`, `--check`:

Required: No

Default: `false`

Check whether a newer release is available and print its download link without downloading or modifying the installed JAR:

```
java -jar morphe-desktop-*-all.jar utility update --check
```

##### `--channel`:

Required: No

Default: Current build's channel (`DEV` on dev builds, `STABLE` otherwise)

Choose which release channel to check (`STABLE` or `DEV`):

```
java -jar morphe-desktop-*-all.jar utility update --channel DEV
```

> [!NOTE]
> Self-updating verifies that the downloaded JAR's cryptographic signature matches the running JAR's certificate before replacing it. Versioned `morphe-desktop-*-all.jar` files are renamed to the new version and the previous JAR is removed, while symlinks and custom filenames are updated in place. Homebrew installations refuse self-updating and direct you to run `brew upgrade morphe`.

---

<h3 id="value-types-reference">Value Types Reference</h3>

When setting patch options with `-O` or in an options JSON file, values are typed. Using the wrong type can cause a patch to fail. Here are the supported types and how to format them:


| Type                  | Example                | Notes                             |
|-----------------------|------------------------|-----------------------------------|
| String                | `string`               | Plain text                        |
| Boolean               | `true`, `false`        |                                   |
| Integer               | `123`                  | Whole numbers                     |
| Double                | `1.0`                  | Decimal numbers                   |
| Float                 | `1.0f`                 | Decimal with`f` suffix            |
| Long                  | `1234567890`, `1L`     | Large numbers, optional`L` suffix |
| List                  | `[item1,item2,item3]`  | Comma-separated, no spaces        |
| List (mixed types)    | `[item1,123,true,1.0]` | Items are parsed by their type    |
| Empty list (any type) | `[]`                   |                                   |
| Typed empty list      | `int[]`                | Empty list of a specific type     |
| Nested empty list     | `[int[]]`              |                                   |
| List with null/empty  | `[null,'','"]`         |                                   |

**Escaping:**

Quotes and commas inside strings need to be escaped with `\`:

- `\"` - escaped double quote
- `\'` - escaped single quote
- `\,` - escaped comma (treated as part of the string, not a list separator)

List items are parsed recursively, so escaping works inside lists too:


| What you want       | How to write it       |
|---------------------|-----------------------|
| Integer as a string | `[\'123\']`           |
| Boolean as a string | `[\'true\']`          |
| List as a string    | `[\'[item1,item2]\']` |
| Null as a string    | `[\'null\']`          |

**Example command:**

```
java -jar morphe-desktop-*-all.jar patch -p patches.mpp -e "Patch name" -OstringKey=\'1\' your_app.apk
```

This sets `stringKey` to the string `"1"` instead of the integer `1`.


<h2 id="download-helper-protocol">🧩 Writing a download helper</h2>

A download helper is any program Morphe can start with a request file. The current protocol version is **1**.

1. The helper [registers itself](#helper-registering) in a per-user folder.
2. The user [trusts](#helper-trust) it.
3. Morphe starts it with a [request](#helper-request) and an empty output folder.
4. The helper puts one file in the output folder and [exits](#helper-answer).
5. Morphe [checks the file](#helper-checks) and loads it.

<h3 id="helper-registering">Registering a helper</h3>

Each time the helper starts, write `<id>.json` to the helpers folder. Create the folder if it doesn't exist. Write to a temporary name first, then rename it, so Morphe never reads a half-written file.

| OS      | Helpers folder                                                                                                       |
|---------|----------------------------------------------------------------------------------------------------------------------|
| Windows | `%APPDATA%\Morphe\download-helpers\`                                                                                 |
| macOS   | `~/Library/Application Support/Morphe/download-helpers/`                                                             |
| Linux   | `$XDG_CONFIG_HOME/morphe/download-helpers/`, or `~/.config/morphe/download-helpers/` when `XDG_CONFIG_HOME` is unset |

```json
{
  "protocolVersion": 1,
  "id": "com.example.download-helper",
  "name": "Example Download Helper",
  "version": "1.4.0",
  "author": "Example Dev",
  "website": "https://github.com/example/download-helper",
  "launch": {
    "type": "jar",
    "path": "/Users/me/Apps/download-helper.jar"
  }
}
```

| Field             | Required | Meaning                                                                            |
|-------------------|----------|------------------------------------------------------------------------------------|
| `protocolVersion` | Yes      | Highest protocol version the helper supports                                       |
| `id`              | Yes      | Unique, stable id. `[a-z0-9._-]`, at most 100 characters. Must match the file name |
| `name`            | Yes      | Shown to the user, cut at 50 characters                                            |
| `version`         | Yes      | Shown to the user. Any string, cut at 50 characters                                |
| `author`          | No       | Shown to the user, cut at 50 characters                                            |
| `website`         | No       | Must be `https`                                                                    |
| `launch.type`     | Yes      | `jar` runs with Morphe's own Java. `executable` runs directly                      |
| `launch.path`     | Yes      | Absolute path to an existing file                                                  |

Morphe ignores files that are invalid or over 64 KB.

#### Adding by hand

When the user picks a file with **Add helper…** and confirms, Morphe runs it with `--morphe-describe`. Print the registration JSON to standard output and exit with code `0` within 10 seconds. `launch` can be left out.

<h3 id="helper-trust">Trust</h3>

Morphe never starts a registered helper the user hasn't trusted. Trust is tied to `id` and `launch.path`. A new version at the same path stays trusted. A new path has to be trusted again.

<h3 id="helper-request">The request</h3>

Morphe creates a folder for each request and uses it as the working directory:

```
morphe-data/helper-requests/<requestId>/
    request.json
    output/          (empty)
```

It then starts the helper:

```
<java> -jar <launch.path> --morphe-request <absolute path to request.json>
```

Executables get the same arguments. Standard input is closed. Standard output and standard error go to Morphe's log, up to 1 MB. Requests run one at a time, and the folder is deleted after each one.

#### request.json

```json
{
  "protocolVersion": 1,
  "requestId": "6f1c2d0e-3a8b-4f61-9d2e-1b7c5a4e9f20",
  "caller": { "name": "Morphe Desktop", "version": "2.7.0" },
  "packageName": "com.google.android.youtube",
  "appName": "YouTube",
  "appColor": "#FF0033",
  "versionName": "20.44.38",
  "versionCodes": [1553923520, 1553923264],
  "deviceVersionCode": 1553923520,
  "compatibleVersionNames": ["20.43.40", "20.40.45"],
  "supportedAbis": ["arm64-v8a", "armeabi-v7a"],
  "formFactor": "mobile",
  "allowSplitArchive": true,
  "stockInstallRequired": false,
  "webSearchUrl": "https://www.apkmirror.com/apk/google-inc/youtube/youtube-20-44-38-release/",
  "fallbackWebUrl": "https://duckduckgo.com/?q=YouTube+20.44.38+apk",
  "outputDir": "/Users/me/morphe-data/helper-requests/6f1c2d0e-3a8b-4f61-9d2e-1b7c5a4e9f20/output"
}
```

| Field                    | Always there | Meaning                                                                                |
|--------------------------|--------------|----------------------------------------------------------------------------------------|
| `protocolVersion`        | Yes          | Version of this request. Ignore fields you don't know                                  |
| `requestId`              | Yes          | Unique per request                                                                     |
| `caller`                 | Yes          | Name and version of the app asking                                                     |
| `packageName`            | Yes          | The app to download                                                                    |
| `appName`                | Yes          | Its display name                                                                       |
| `appColor`               | No           | The app's accent color, `#RRGGBB`                                                      |
| `versionName`            | No           | The version to download. Absent when any version works                                 |
| `versionCodes`           | Yes          | Build codes of `versionName`. May be empty                                             |
| `deviceVersionCode`      | No           | The build code to prefer, based on the order of `supportedAbis`                        |
| `compatibleVersionNames` | Yes          | Other versions Morphe accepts. May be empty                                            |
| `supportedAbis`          | Yes          | ABIs, most preferred first                                                             |
| `formFactor`             | Yes          | `mobile`, `tv`, `wearable` or `automotive`                                             |
| `allowSplitArchive`      | Yes          | Whether `apkm`, `apks` and `xapk` are accepted. `false` means `apk` only               |
| `stockInstallRequired`   | Yes          | Whether the original app must also be installed on the phone. Currently always `false` |
| `webSearchUrl`           | Yes          | Download page for this build. Try it first and follow redirects                        |
| `fallbackWebUrl`         | Yes          | Web search to use when `webSearchUrl` doesn't work                                     |
| `outputDir`              | Yes          | Where to put the downloaded file                                                       |

<h3 id="helper-answer">The answer</h3>

Put exactly one `.apk`, `.apkm`, `.apks` or `.xapk` file in `outputDir` and exit with code `0`. Use a name ending in `.part` while downloading, then rename it. Morphe ignores `.part` files.

| Exit code     | Meaning                          |
|---------------|----------------------------------|
| `0`           | The file is in `outputDir`       |
| `2`           | The user cancelled in the helper |
| Anything else | The download failed              |

#### result.json

Optional. Write it next to `request.json` before exiting. It must be under 64 KB.

```json
{
  "message": "No download found for 20.44.38 (arm64-v8a, phone). The newest one is 20.43.40.",
  "source": "apkmirror.com"
}
```

| Field     | Meaning                                                                      |
|-----------|------------------------------------------------------------------------------|
| `message` | Shown to the user when the download fails. Plain text, cut at 300 characters |
| `source`  | Host name of the site the file came from. Shown on the APK card              |

<h3 id="helper-progress">Progress and cancelling</h3>

To show a progress bar, keep `progress.json` next to `request.json` up to date. Write to a temporary name first, then rename it. Morphe reads it twice a second. It must be under 64 KB, and all fields are optional.

```json
{ "downloadedBytes": 64012288, "totalBytes": 149527552, "message": "Downloading from apkmirror.com" }
```

When the user clicks **Cancel** in Morphe, the helper and every process it started are asked to stop (`SIGTERM` on macOS and Linux) and are killed after 5 seconds. Anything in `outputDir` is deleted.

<h3 id="helper-checks">What Morphe checks</h3>

- `outputDir` holds exactly one regular file with an allowed extension. Links are rejected.
- The package is `packageName`.
- The version is `versionName` or one of `compatibleVersionNames`. Any version is accepted when `versionName` is absent.

A file that fails a check is deleted, and the user sees why. Morphe does not check who signed the APK, so only download from sites that serve original APKs.

<h2 id="building">🔨️ Building</h2>

Want to build Morphe Desktop from source instead of grabbing a release? Here's how.

**Requirements:** Java Development Kit 21 or above (e.g. [Azul Zulu](https://www.azul.com/downloads/?package=jdk#zulu) or [OpenJDK](https://jdk.java.net/archive/)).

1. Clone the repository:

   ```bash
   git clone git@github.com:MorpheApp/morphe-desktop.git
   cd morphe-desktop
   ```

2. Build it:

   ```bash
   ./gradlew build
   ```

> [!NOTE]
> If the build fails with an authentication error, you need to authenticate to GitHub Packages. Create a personal access token with the `read:packages` scope [here](https://github.com/settings/tokens/new?scopes=read:packages&description=Morphe), then add it to `~/.gradle/gradle.properties`:
>
> ```properties
> gpr.user = your-github-username
> gpr.key = your-token
> ```

When the build finishes, the runnable JAR is at `build/libs/morphe-desktop-<version>-all.jar`.
