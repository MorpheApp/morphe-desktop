# [2.10.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.9.0...v2.10.0) (2027-01-02)


### Bug Fixes

* Adapt Settings live preview to the 2-column Home layout ([d6ea6b6](https://github.com/MorpheApp/morphe-desktop/commit/d6ea6b62b7dba95eda45718537021d375b1d7c68))
* Don't use another cached patches version when offline ([#524](https://github.com/MorpheApp/morphe-desktop/issues/524)) ([08c682e](https://github.com/MorpheApp/morphe-desktop/commit/08c682e1ad9766badb39919aff2156738ff27ae0))
* Explain how to use the signing key from Manager ([f046f59](https://github.com/MorpheApp/morphe-desktop/commit/f046f59974ac9774908ed9b4a92aaa613a6a5211))
* Keep Dev update channel after updating to a stable release ([3086e81](https://github.com/MorpheApp/morphe-desktop/commit/3086e811c59bf9053104bac49723fb2c729dea57))
* Keep idle home inspector centered with updates or ADB device ([c22286b](https://github.com/MorpheApp/morphe-desktop/commit/c22286b97e322365c3dcb3e89ceb15bb540dee33))
* Keep text option values as typed on the command line ([#522](https://github.com/MorpheApp/morphe-desktop/issues/522)) ([f1264ee](https://github.com/MorpheApp/morphe-desktop/commit/f1264ee0787f6c3ad8a698e07a04c77c89f29ec6))
* Keep the output folder when repatching without a folder per app ([#523](https://github.com/MorpheApp/morphe-desktop/issues/523)) ([8b1f5a7](https://github.com/MorpheApp/morphe-desktop/commit/8b1f5a7f259023ddd309c4f0fc4696e62952b3ff))
* Log which patches still include a disabled one ([7d5ad29](https://github.com/MorpheApp/morphe-desktop/commit/7d5ad2939d0e616055952af12e107a17d4c0ae48))
* Prevent ADB commands from hanging forever ([#514](https://github.com/MorpheApp/morphe-desktop/issues/514)) ([655d324](https://github.com/MorpheApp/morphe-desktop/commit/655d3242569fd6fd657635f2b2e44dc2a8801b79))
* Prevent lost saves of seen patches ([749e4da](https://github.com/MorpheApp/morphe-desktop/commit/749e4da2ca6a4adbfd26f3ce4b3c2bedacef148b))
* Prevent number fields from misreading typed values ([#521](https://github.com/MorpheApp/morphe-desktop/issues/521)) ([94b7de1](https://github.com/MorpheApp/morphe-desktop/commit/94b7de16eba9913932d59ffe725ebedf1ea5d23a))
* Refresh only the chosen source and keep errors on failed ones ([160581f](https://github.com/MorpheApp/morphe-desktop/commit/160581f7aaa3d1a26b78edc9982013fa50dfbfe0))
* Show apps right away instead of waiting for slow sources ([1133fa0](https://github.com/MorpheApp/morphe-desktop/commit/1133fa07d4e79342f5128eef0d6547c54a993cd6))
* Smooth out language picker closing transition ([232734a](https://github.com/MorpheApp/morphe-desktop/commit/232734a511db4a57df8a573ea61e50584b51e94a))
* Stop long translations from breaking or squeezing UI text ([eccbaa5](https://github.com/MorpheApp/morphe-desktop/commit/eccbaa54c64cd064c9b48d4115294f2106e64a2c))


### Features

* Add inline card color preview and adaptive text contrast ([855524a](https://github.com/MorpheApp/morphe-desktop/commit/855524acf2037052a28a4a205baeea63dd1c5fdb))
* Add notifications for batch patching, batch installs, and mounts ([27ad973](https://github.com/MorpheApp/morphe-desktop/commit/27ad973d19a278174e85b2f639d1e453b72f2c3f))
* Add on-demand translation for changelogs and patch descriptions ([20fc142](https://github.com/MorpheApp/morphe-desktop/commit/20fc14268d3564d09198fb58eabc194045115579))
* Add rotating messages to Simple patching screen ([05c6e47](https://github.com/MorpheApp/morphe-desktop/commit/05c6e476f325b7946e6df73c2d101b1b4c7234f6))
* Add seasonal themes with holiday backgrounds and greetings ([7cdb1d6](https://github.com/MorpheApp/morphe-desktop/commit/7cdb1d63a162694ec89bf95864ba0078a1f0e1e0))
* Add selection badge and active language subtitle to language picker ([b91f70f](https://github.com/MorpheApp/morphe-desktop/commit/b91f70f513310e48c3b5dfee4b77334228e9aed1))
* Add sort, filter, and search to the patch sources page ([a737669](https://github.com/MorpheApp/morphe-desktop/commit/a737669f70c6c8b8b70acc152699693fda0052f8))
* Allow hiding apps from the home catalog ([06b2fe1](https://github.com/MorpheApp/morphe-desktop/commit/06b2fe1621213afdb91cee35a3a78e71bded9b5b))
* Animate banner counters and smooth out banner transitions ([67cb9a2](https://github.com/MorpheApp/morphe-desktop/commit/67cb9a219e3552ddc3d5b8d73b5a4509b1bef167))
* **cli:** Add `--keep-signature` option ([#509](https://github.com/MorpheApp/morphe-desktop/issues/509)) ([3f4f6f1](https://github.com/MorpheApp/morphe-desktop/commit/3f4f6f149b7ff2f72e0d6d2ea53587e8730469bf))
* Import and export patch sources to and from Manager ([33d3237](https://github.com/MorpheApp/morphe-desktop/commit/33d3237484cc97196842512d04168f4556dd26ba))
* Remember window size and maximized state between launches ([3dc936e](https://github.com/MorpheApp/morphe-desktop/commit/3dc936e12f2960dae7f44c1c2ea9a8b11da7d9af))
* Resume interrupted downloads instead of starting over ([5d12143](https://github.com/MorpheApp/morphe-desktop/commit/5d12143fbdd01bea530148a9020c4853b9be1263))
* Show up to 100 releases for GitHub and GitLab sources ([7929bd8](https://github.com/MorpheApp/morphe-desktop/commit/7929bd8bcb8b4a203e1caf72be7f0b323c4a3802))

# [2.10.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v2.10.0-dev.5...v2.10.0-dev.6) (2027-01-01)


### Features

* Add sort, filter, and search to the patch sources page ([a737669](https://github.com/MorpheApp/morphe-desktop/commit/a737669f70c6c8b8b70acc152699693fda0052f8))

# [2.10.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.10.0-dev.4...v2.10.0-dev.5) (2026-12-31)


### Bug Fixes

* Prevent ADB commands from hanging forever ([#514](https://github.com/MorpheApp/morphe-desktop/issues/514)) ([655d324](https://github.com/MorpheApp/morphe-desktop/commit/655d3242569fd6fd657635f2b2e44dc2a8801b79))


### Features

* Add notifications for batch patching, batch installs, and mounts ([27ad973](https://github.com/MorpheApp/morphe-desktop/commit/27ad973d19a278174e85b2f639d1e453b72f2c3f))
* Remember window size and maximized state between launches ([3dc936e](https://github.com/MorpheApp/morphe-desktop/commit/3dc936e12f2960dae7f44c1c2ea9a8b11da7d9af))

# [2.10.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.10.0-dev.3...v2.10.0-dev.4) (2026-12-30)


### Bug Fixes

* Explain how to use the signing key from Manager ([f046f59](https://github.com/MorpheApp/morphe-desktop/commit/f046f59974ac9774908ed9b4a92aaa613a6a5211))
* Keep Dev update channel after updating to a stable release ([3086e81](https://github.com/MorpheApp/morphe-desktop/commit/3086e811c59bf9053104bac49723fb2c729dea57))
* Refresh only the chosen source and keep errors on failed ones ([160581f](https://github.com/MorpheApp/morphe-desktop/commit/160581f7aaa3d1a26b78edc9982013fa50dfbfe0))
* Show apps right away instead of waiting for slow sources ([1133fa0](https://github.com/MorpheApp/morphe-desktop/commit/1133fa07d4e79342f5128eef0d6547c54a993cd6))


### Features

* Allow hiding apps from the home catalog ([06b2fe1](https://github.com/MorpheApp/morphe-desktop/commit/06b2fe1621213afdb91cee35a3a78e71bded9b5b))
* Animate banner counters and smooth out banner transitions ([67cb9a2](https://github.com/MorpheApp/morphe-desktop/commit/67cb9a219e3552ddc3d5b8d73b5a4509b1bef167))
* Import and export patch sources to and from Manager ([33d3237](https://github.com/MorpheApp/morphe-desktop/commit/33d3237484cc97196842512d04168f4556dd26ba))
* Resume interrupted downloads instead of starting over ([5d12143](https://github.com/MorpheApp/morphe-desktop/commit/5d12143fbdd01bea530148a9020c4853b9be1263))
* Show up to 100 releases for GitHub and GitLab sources ([7929bd8](https://github.com/MorpheApp/morphe-desktop/commit/7929bd8bcb8b4a203e1caf72be7f0b323c4a3802))

# [2.10.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.10.0-dev.2...v2.10.0-dev.3) (2026-12-29)


### Bug Fixes

* Keep idle home inspector centered with updates or ADB device ([c22286b](https://github.com/MorpheApp/morphe-desktop/commit/c22286b97e322365c3dcb3e89ceb15bb540dee33))
* Smooth out language picker closing transition ([232734a](https://github.com/MorpheApp/morphe-desktop/commit/232734a511db4a57df8a573ea61e50584b51e94a))
* Stop long translations from breaking or squeezing UI text ([eccbaa5](https://github.com/MorpheApp/morphe-desktop/commit/eccbaa54c64cd064c9b48d4115294f2106e64a2c))


### Features

* Add inline card color preview and adaptive text contrast ([855524a](https://github.com/MorpheApp/morphe-desktop/commit/855524acf2037052a28a4a205baeea63dd1c5fdb))
* Add on-demand translation for changelogs and patch descriptions ([20fc142](https://github.com/MorpheApp/morphe-desktop/commit/20fc14268d3564d09198fb58eabc194045115579))
* Add rotating messages to Simple patching screen ([05c6e47](https://github.com/MorpheApp/morphe-desktop/commit/05c6e476f325b7946e6df73c2d101b1b4c7234f6))
* Add selection badge and active language subtitle to language picker ([b91f70f](https://github.com/MorpheApp/morphe-desktop/commit/b91f70f513310e48c3b5dfee4b77334228e9aed1))

# [2.10.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.10.0-dev.1...v2.10.0-dev.2) (2026-12-28)


### Features

* **cli:** Add `--keep-signature` option ([#509](https://github.com/MorpheApp/morphe-desktop/issues/509)) ([3f4f6f1](https://github.com/MorpheApp/morphe-desktop/commit/3f4f6f149b7ff2f72e0d6d2ea53587e8730469bf))

# [2.10.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.9.0...v2.10.0-dev.1) (2026-12-28)


### Bug Fixes

* Adapt Settings live preview to the 2-column Home layout ([d6ea6b6](https://github.com/MorpheApp/morphe-desktop/commit/d6ea6b62b7dba95eda45718537021d375b1d7c68))
* Log which patches still include a disabled one ([7d5ad29](https://github.com/MorpheApp/morphe-desktop/commit/7d5ad2939d0e616055952af12e107a17d4c0ae48))


### Features

* Add seasonal themes with holiday backgrounds and greetings ([7cdb1d6](https://github.com/MorpheApp/morphe-desktop/commit/7cdb1d63a162694ec89bf95864ba0078a1f0e1e0))

# [2.9.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.8.0...v2.9.0) (2026-12-27)


### Bug Fixes

* Don't reload patch sources when switching modes ([0bebad2](https://github.com/MorpheApp/morphe-desktop/commit/0bebad23fa58c84f451899b23e4c0ed5dd59879f))
* Improve patch update detection and changelog matching ([cf2e2aa](https://github.com/MorpheApp/morphe-desktop/commit/cf2e2aab5089b669e530206cc1a8b8869c798181))
* Keep app, source, and brand colors out of Monochrome mode ([1a27cfc](https://github.com/MorpheApp/morphe-desktop/commit/1a27cfc9d6f52f5fb54538c6ef17ce0bba13b52a))
* Keep renamed patches on Repatch and tell same-named ones apart ([0d35b21](https://github.com/MorpheApp/morphe-desktop/commit/0d35b21f1def25fb31574b26b933f3ac84fe879b))
* Prevent window flash and resize jump on startup ([15e5088](https://github.com/MorpheApp/morphe-desktop/commit/15e5088c497e3ab8aa1285892750b4b46ae73c1b))


### Features

* Add random background mode with rotation interval ([dfabaed](https://github.com/MorpheApp/morphe-desktop/commit/dfabaed097c0dc6eac354b2b57bf51f076369029))
* Add remote patch source blocklist ([3c086ad](https://github.com/MorpheApp/morphe-desktop/commit/3c086ad765a6bc57f22d8464b130cddf48182554))
* Add support for APK download helpers ([#507](https://github.com/MorpheApp/morphe-desktop/issues/507)) ([e163b44](https://github.com/MorpheApp/morphe-desktop/commit/e163b4444a3b5795b09311b959eccfec2b3a9124))
* Redesign home screen ([#505](https://github.com/MorpheApp/morphe-desktop/issues/505)) ([44ffe28](https://github.com/MorpheApp/morphe-desktop/commit/44ffe28f78b64cccd5f8e76855ea1d3c680330cf))
* Redesign the patches table and source cards ([#498](https://github.com/MorpheApp/morphe-desktop/issues/498)) ([8cfcda1](https://github.com/MorpheApp/morphe-desktop/commit/8cfcda16ad77cc7115365b6cf281506e494350a2))


### Performance Improvements

* Save accent color once after dragging, not on every tick ([2c41128](https://github.com/MorpheApp/morphe-desktop/commit/2c4112809f018b4558e8b851bad300420c7296b1))

# [2.9.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.9.0-dev.1...v2.9.0-dev.2) (2026-12-26)


### Bug Fixes

* Don't reload patch sources when switching modes ([0bebad2](https://github.com/MorpheApp/morphe-desktop/commit/0bebad23fa58c84f451899b23e4c0ed5dd59879f))
* Keep renamed patches on Repatch and tell same-named ones apart ([0d35b21](https://github.com/MorpheApp/morphe-desktop/commit/0d35b21f1def25fb31574b26b933f3ac84fe879b))
* Prevent window flash and resize jump on startup ([15e5088](https://github.com/MorpheApp/morphe-desktop/commit/15e5088c497e3ab8aa1285892750b4b46ae73c1b))


### Features

* Add remote patch source blocklist ([3c086ad](https://github.com/MorpheApp/morphe-desktop/commit/3c086ad765a6bc57f22d8464b130cddf48182554))


### Performance Improvements

* Save accent color once after dragging, not on every tick ([2c41128](https://github.com/MorpheApp/morphe-desktop/commit/2c4112809f018b4558e8b851bad300420c7296b1))

# [2.9.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.8.0...v2.9.0-dev.1) (2026-12-24)


### Bug Fixes

* Improve patch update detection and changelog matching ([cf2e2aa](https://github.com/MorpheApp/morphe-desktop/commit/cf2e2aab5089b669e530206cc1a8b8869c798181))
* Keep app, source, and brand colors out of Monochrome mode ([1a27cfc](https://github.com/MorpheApp/morphe-desktop/commit/1a27cfc9d6f52f5fb54538c6ef17ce0bba13b52a))


### Features

* Add random background mode with rotation interval ([dfabaed](https://github.com/MorpheApp/morphe-desktop/commit/dfabaed097c0dc6eac354b2b57bf51f076369029))
* Add support for APK download helpers ([#507](https://github.com/MorpheApp/morphe-desktop/issues/507)) ([e163b44](https://github.com/MorpheApp/morphe-desktop/commit/e163b4444a3b5795b09311b959eccfec2b3a9124))
* Redesign home screen ([#505](https://github.com/MorpheApp/morphe-desktop/issues/505)) ([44ffe28](https://github.com/MorpheApp/morphe-desktop/commit/44ffe28f78b64cccd5f8e76855ea1d3c680330cf))
* Redesign the patches table and source cards ([#498](https://github.com/MorpheApp/morphe-desktop/issues/498)) ([8cfcda1](https://github.com/MorpheApp/morphe-desktop/commit/8cfcda16ad77cc7115365b6cf281506e494350a2))

# [2.8.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0...v2.8.0) (2026-12-20)


### Bug Fixes

* Avoid creating an empty output folder in the command preview ([#495](https://github.com/MorpheApp/morphe-desktop/issues/495)) ([c0e881a](https://github.com/MorpheApp/morphe-desktop/commit/c0e881aac1568aa9144b7d577f4d44999fcc223c))
* Collapse hidden pin space and align patching action buttons ([f054b9c](https://github.com/MorpheApp/morphe-desktop/commit/f054b9ca6e56533099f30202a1766b5c2bd85415))
* Install only for the main user and mention other profiles on signature mismatch ([#496](https://github.com/MorpheApp/morphe-desktop/issues/496)) ([a6d6474](https://github.com/MorpheApp/morphe-desktop/commit/a6d6474c439298c91833fedf97101697350f4062))
* Keep saved universal patch picks from other sources ([ab997e4](https://github.com/MorpheApp/morphe-desktop/commit/ab997e481449cb87a92409289768921d10e56675))
* Make unselected patch source pill outlines visible ([ed55b7f](https://github.com/MorpheApp/morphe-desktop/commit/ed55b7f94751404e68b09539454d6a5b8e14231a))
* Show all enabled patch sources when repatching ([75aecc8](https://github.com/MorpheApp/morphe-desktop/commit/75aecc852e5c6356d97185d55e238bfece4e7851))
* Show renamed apps by their patched name in Your apps ([fe3503a](https://github.com/MorpheApp/morphe-desktop/commit/fe3503a153201cd6d6fe05517c2b9d18bcde9ba4))
* Skip the middle tab when switching tabs ([28a565b](https://github.com/MorpheApp/morphe-desktop/commit/28a565bd1bb6dc906bb0c49276a4cbf75a03757c))
* Stop download progress from flickering between parallel sources ([7575591](https://github.com/MorpheApp/morphe-desktop/commit/7575591eae3d50cba9906a3893dd092697b16b67))
* Stop logging cancelled release lookups as fetch errors ([a3cee5f](https://github.com/MorpheApp/morphe-desktop/commit/a3cee5f5471c74489cc92d26af07b16885992c17))
* Update ARSCLib to read APKs in parallel safely ([f2e0c86](https://github.com/MorpheApp/morphe-desktop/commit/f2e0c860396e09730768a714cfbf87ba37c1ff8b))
* Update Patcher dependency ([e1bbf79](https://github.com/MorpheApp/morphe-desktop/commit/e1bbf794fd653346b4ffe9f82f8622cf459e606f))
* Update Patcher dependency ([2b091db](https://github.com/MorpheApp/morphe-desktop/commit/2b091dbdca1851711040248eb6c3492f666e3a40))
* Update Patcher dependency ([c30f8cf](https://github.com/MorpheApp/morphe-desktop/commit/c30f8cfa871df5ff89a1d9469491e61c6ccf0932))
* Update Patcher dependency ([f241759](https://github.com/MorpheApp/morphe-desktop/commit/f2417592462325bd7d2f56859a8f9f520a2ef58a))
* Update Patcher dependency ([bb53832](https://github.com/MorpheApp/morphe-desktop/commit/bb538324625122ae253b9172e151e9dba1e1a98d))


### Features

* Add patch time and version code tokens to output file names ([#500](https://github.com/MorpheApp/morphe-desktop/issues/500)) ([bb9b7a0](https://github.com/MorpheApp/morphe-desktop/commit/bb9b7a0d08c79126538fd2de82ebdab47e0040a2))
* Redesign settings and the patch result screen ([#479](https://github.com/MorpheApp/morphe-desktop/issues/479)) ([ffb2d5f](https://github.com/MorpheApp/morphe-desktop/commit/ffb2d5f8c816b6aaff53d4c6196a2d1f840406b9))

# [2.8.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.6...v2.8.0-dev.1) (2026-12-18)


### Bug Fixes

* Keep saved universal patch picks from other sources ([ab997e4](https://github.com/MorpheApp/morphe-desktop/commit/ab997e481449cb87a92409289768921d10e56675))
* Make unselected patch source pill outlines visible ([ed55b7f](https://github.com/MorpheApp/morphe-desktop/commit/ed55b7f94751404e68b09539454d6a5b8e14231a))
* Show all enabled patch sources when repatching ([75aecc8](https://github.com/MorpheApp/morphe-desktop/commit/75aecc852e5c6356d97185d55e238bfece4e7851))
* Skip the middle tab when switching tabs ([28a565b](https://github.com/MorpheApp/morphe-desktop/commit/28a565bd1bb6dc906bb0c49276a4cbf75a03757c))
* Stop download progress from flickering between parallel sources ([7575591](https://github.com/MorpheApp/morphe-desktop/commit/7575591eae3d50cba9906a3893dd092697b16b67))


### Features

* Redesign settings and the patch result screen ([#479](https://github.com/MorpheApp/morphe-desktop/issues/479)) ([ffb2d5f](https://github.com/MorpheApp/morphe-desktop/commit/ffb2d5f8c816b6aaff53d4c6196a2d1f840406b9))

## [2.7.1-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.5...v2.7.1-dev.6) (2026-12-15)


### Bug Fixes

* Update ARSCLib to read APKs in parallel safely ([f2e0c86](https://github.com/MorpheApp/morphe-desktop/commit/f2e0c860396e09730768a714cfbf87ba37c1ff8b))
* Update Patcher dependency ([e1bbf79](https://github.com/MorpheApp/morphe-desktop/commit/e1bbf794fd653346b4ffe9f82f8622cf459e606f))

## [2.7.1-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.4...v2.7.1-dev.5) (2026-12-13)


### Bug Fixes

* Collapse hidden pin space and align patching action buttons ([f054b9c](https://github.com/MorpheApp/morphe-desktop/commit/f054b9ca6e56533099f30202a1766b5c2bd85415))
* Install only for the main user and mention other profiles on signature mismatch ([#496](https://github.com/MorpheApp/morphe-desktop/issues/496)) ([a6d6474](https://github.com/MorpheApp/morphe-desktop/commit/a6d6474c439298c91833fedf97101697350f4062))
* Show renamed apps by their patched name in Your apps ([fe3503a](https://github.com/MorpheApp/morphe-desktop/commit/fe3503a153201cd6d6fe05517c2b9d18bcde9ba4))
* Stop logging cancelled release lookups as fetch errors ([a3cee5f](https://github.com/MorpheApp/morphe-desktop/commit/a3cee5f5471c74489cc92d26af07b16885992c17))

## [2.7.1-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.3...v2.7.1-dev.4) (2026-12-13)


### Bug Fixes

* Update Patcher dependency ([2b091db](https://github.com/MorpheApp/morphe-desktop/commit/2b091dbdca1851711040248eb6c3492f666e3a40))

## [2.7.1-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.2...v2.7.1-dev.3) (2026-12-13)


### Bug Fixes

* Avoid creating an empty output folder in the command preview ([#495](https://github.com/MorpheApp/morphe-desktop/issues/495)) ([c0e881a](https://github.com/MorpheApp/morphe-desktop/commit/c0e881aac1568aa9144b7d577f4d44999fcc223c))
* Update Patcher dependency ([c30f8cf](https://github.com/MorpheApp/morphe-desktop/commit/c30f8cfa871df5ff89a1d9469491e61c6ccf0932))

## [2.7.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.1-dev.1...v2.7.1-dev.2) (2026-12-13)


### Bug Fixes

* Update Patcher dependency ([f241759](https://github.com/MorpheApp/morphe-desktop/commit/f2417592462325bd7d2f56859a8f9f520a2ef58a))

## [2.7.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0...v2.7.1-dev.1) (2026-12-13)


### Bug Fixes

* Update Patcher dependency ([bb53832](https://github.com/MorpheApp/morphe-desktop/commit/bb538324625122ae253b9172e151e9dba1e1a98d))

# [2.7.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.3...v2.7.0) (2026-12-11)


### Bug Fixes

* Download only the skiko runtime for the current platform ([#488](https://github.com/MorpheApp/morphe-desktop/issues/488)) ([89caf54](https://github.com/MorpheApp/morphe-desktop/commit/89caf54f5259564083ed620a020f97dae0aa8121))
* Keep renamed patch sources from reverting to the bundle name ([52d9a2b](https://github.com/MorpheApp/morphe-desktop/commit/52d9a2b75444a478251f86f18b755e07507d6197))
* Load codeberg and community patch sources reliably ([#486](https://github.com/MorpheApp/morphe-desktop/issues/486)) ([068ff9a](https://github.com/MorpheApp/morphe-desktop/commit/068ff9aaeeca1d6ae0e4cf404c4a805989a28198))
* Update Patcher dependency ([656e56c](https://github.com/MorpheApp/morphe-desktop/commit/656e56c8eed36c9e379aaa26db5944d03505c36a))
* Update Patcher dependency ([7e562c2](https://github.com/MorpheApp/morphe-desktop/commit/7e562c2006eeaf03880769d75c2f4464e6793f22))
* Update Patcher dependency ([7ba1d05](https://github.com/MorpheApp/morphe-desktop/commit/7ba1d05a068fd6c31ea8f6124938ec74f48fab43))
* Update the patcher name in the jar minimize exclusion ([#490](https://github.com/MorpheApp/morphe-desktop/issues/490)) ([c13142f](https://github.com/MorpheApp/morphe-desktop/commit/c13142fb6765b3a0aaf8f2c1a3adb734ab1c898b))


### Features

* Redesign add/edit source dialog + per source refresh + pinnable home tabs ([#477](https://github.com/MorpheApp/morphe-desktop/issues/477)) ([ae4703c](https://github.com/MorpheApp/morphe-desktop/commit/ae4703c4709d6da17f83cea9371b6f9ee79bd1ff))
* **Settings - Credits:** Add contributor popout menu summarizing their contributions to Morphe ([#487](https://github.com/MorpheApp/morphe-desktop/issues/487)) ([e50dd88](https://github.com/MorpheApp/morphe-desktop/commit/e50dd8880d174ba29b39d33d0fa4b7970782a4b4))
* Support GitLab personal access tokens ([5ef4a2d](https://github.com/MorpheApp/morphe-desktop/commit/5ef4a2d6ea044c2228cea78bee652cc92cd69eb2))

# [2.7.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0-dev.5...v2.7.0-dev.6) (2026-12-10)


### Bug Fixes

* Update Patcher dependency ([656e56c](https://github.com/MorpheApp/morphe-desktop/commit/656e56c8eed36c9e379aaa26db5944d03505c36a))

# [2.7.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0-dev.4...v2.7.0-dev.5) (2026-12-10)


### Bug Fixes

* Update Patcher dependency ([7e562c2](https://github.com/MorpheApp/morphe-desktop/commit/7e562c2006eeaf03880769d75c2f4464e6793f22))

# [2.7.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0-dev.3...v2.7.0-dev.4) (2026-12-10)


### Bug Fixes

* Update the patcher name in the jar minimize exclusion ([#490](https://github.com/MorpheApp/morphe-desktop/issues/490)) ([c13142f](https://github.com/MorpheApp/morphe-desktop/commit/c13142fb6765b3a0aaf8f2c1a3adb734ab1c898b))

# [2.7.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0-dev.2...v2.7.0-dev.3) (2026-12-09)


### Bug Fixes

* Download only the skiko runtime for the current platform ([#488](https://github.com/MorpheApp/morphe-desktop/issues/488)) ([89caf54](https://github.com/MorpheApp/morphe-desktop/commit/89caf54f5259564083ed620a020f97dae0aa8121))
* Keep renamed patch sources from reverting to the bundle name ([52d9a2b](https://github.com/MorpheApp/morphe-desktop/commit/52d9a2b75444a478251f86f18b755e07507d6197))


### Features

* Support GitLab personal access tokens ([5ef4a2d](https://github.com/MorpheApp/morphe-desktop/commit/5ef4a2d6ea044c2228cea78bee652cc92cd69eb2))

# [2.7.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.7.0-dev.1...v2.7.0-dev.2) (2026-12-09)


### Bug Fixes

* Load codeberg and community patch sources reliably ([#486](https://github.com/MorpheApp/morphe-desktop/issues/486)) ([068ff9a](https://github.com/MorpheApp/morphe-desktop/commit/068ff9aaeeca1d6ae0e4cf404c4a805989a28198))


### Features

* Redesign add/edit source dialog + per source refresh + pinnable home tabs ([#477](https://github.com/MorpheApp/morphe-desktop/issues/477)) ([ae4703c](https://github.com/MorpheApp/morphe-desktop/commit/ae4703c4709d6da17f83cea9371b6f9ee79bd1ff))

# [2.7.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.4-dev.1...v2.7.0-dev.1) (2026-12-08)


### Features

* **Settings - Credits:** Add contributor popout menu summarizing their contributions to Morphe ([#487](https://github.com/MorpheApp/morphe-desktop/issues/487)) ([e50dd88](https://github.com/MorpheApp/morphe-desktop/commit/e50dd8880d174ba29b39d33d0fa4b7970782a4b4))

## [2.6.4-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.3...v2.6.4-dev.1) (2026-12-05)


### Bug Fixes

* Update Patcher dependency ([7ba1d05](https://github.com/MorpheApp/morphe-desktop/commit/7ba1d05a068fd6c31ea8f6124938ec74f48fab43))

## [2.6.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.2...v2.6.3) (2026-12-03)


### Bug Fixes

* Update Patcher dependency ([e4e4f2c](https://github.com/MorpheApp/morphe-desktop/commit/e4e4f2cad7f9da60a61f133c8667d285b450e966))

## [2.6.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.1...v2.6.2) (2026-12-02)


### Bug Fixes

* Strip escaped quotes from Crowdin translations ([9362696](https://github.com/MorpheApp/morphe-desktop/commit/9362696704667250459666fb2d4f076ad247a868))

## [2.6.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.6.0...v2.6.1) (2026-12-02)


### Bug Fixes

* Update Patcher dependency ([bfad938](https://github.com/MorpheApp/morphe-desktop/commit/bfad93849bf6b5b56b32c8babdca18b071783b60))

# [2.6.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.5.0...v2.6.0) (2026-12-02)


### Bug Fixes

* Narrow patches to a build only by their own source's form factors ([d3f421e](https://github.com/MorpheApp/morphe-desktop/commit/d3f421e4f0db37251540d0450c2980c299369ae2))


### Features

* Add signed in-app and CLI self-updater ([#463](https://github.com/MorpheApp/morphe-desktop/issues/463)) ([0810a4c](https://github.com/MorpheApp/morphe-desktop/commit/0810a4c4781a8cb84c7a32ae59642bd3bfdc2ce8))

# [2.6.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.5.0...v2.6.0-dev.1) (2026-11-30)


### Bug Fixes

* Narrow patches to a build only by their own source's form factors ([d3f421e](https://github.com/MorpheApp/morphe-desktop/commit/d3f421e4f0db37251540d0450c2980c299369ae2))


### Features

* Add signed in-app and CLI self-updater ([#463](https://github.com/MorpheApp/morphe-desktop/issues/463)) ([0810a4c](https://github.com/MorpheApp/morphe-desktop/commit/0810a4c4781a8cb84c7a32ae59642bd3bfdc2ce8))

# [2.5.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0...v2.5.0) (2026-11-30)


### Bug Fixes

* Keep empty keystore entry password when signing ([#472](https://github.com/MorpheApp/morphe-desktop/issues/472)) ([f23031b](https://github.com/MorpheApp/morphe-desktop/commit/f23031b0b47c520d124e2a8e759817564b7d04bc))
* Match patches to the version code of the APK through the patcher ([e456cfb](https://github.com/MorpheApp/morphe-desktop/commit/e456cfbf343e46f0ba760d6827f0cde618cd6521))
* Read and merge bundles the way the manager does ([25c6dcf](https://github.com/MorpheApp/morphe-desktop/commit/25c6dcf2c55109be14b9aa77225c4861b9158e93))
* Remove the bytecode mode setting ([c8fbe36](https://github.com/MorpheApp/morphe-desktop/commit/c8fbe369160c3ac962fbf8bb2ccad95292924804))
* Update Patcher dependency ([fd2d06c](https://github.com/MorpheApp/morphe-desktop/commit/fd2d06c49b87486fda25540d4979d5acc1d5ec8b))


### Features

* Add batch patching and auto-install support ([#462](https://github.com/MorpheApp/morphe-desktop/issues/462)) ([4799cd5](https://github.com/MorpheApp/morphe-desktop/commit/4799cd5da380a32bc23b799473d298fbc2f7594a))
* Offer only the patches of the build an APK is for ([#470](https://github.com/MorpheApp/morphe-desktop/issues/470)) ([4ac71be](https://github.com/MorpheApp/morphe-desktop/commit/4ac71be897e47d8cb31dcdfd9039a47d38533273))

# [2.5.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.5.0-dev.3...v2.5.0-dev.4) (2026-11-29)


### Bug Fixes

* Update Patcher dependency ([fd2d06c](https://github.com/MorpheApp/morphe-desktop/commit/fd2d06c49b87486fda25540d4979d5acc1d5ec8b))

# [2.5.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.5.0-dev.2...v2.5.0-dev.3) (2026-11-29)


### Bug Fixes

* Match patches to the version code of the APK through the patcher ([e456cfb](https://github.com/MorpheApp/morphe-desktop/commit/e456cfbf343e46f0ba760d6827f0cde618cd6521))
* Read and merge bundles the way the manager does ([25c6dcf](https://github.com/MorpheApp/morphe-desktop/commit/25c6dcf2c55109be14b9aa77225c4861b9158e93))

# [2.5.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.5.0-dev.1...v2.5.0-dev.2) (2026-11-28)


### Bug Fixes

* Remove the bytecode mode setting ([c8fbe36](https://github.com/MorpheApp/morphe-desktop/commit/c8fbe369160c3ac962fbf8bb2ccad95292924804))


### Features

* Offer only the patches of the build an APK is for ([#470](https://github.com/MorpheApp/morphe-desktop/issues/470)) ([4ac71be](https://github.com/MorpheApp/morphe-desktop/commit/4ac71be897e47d8cb31dcdfd9039a47d38533273))

# [2.5.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0...v2.5.0-dev.1) (2026-11-28)


### Features

* Add batch patching and auto-install support ([#462](https://github.com/MorpheApp/morphe-desktop/issues/462)) ([4799cd5](https://github.com/MorpheApp/morphe-desktop/commit/4799cd5da380a32bc23b799473d298fbc2f7594a))

# [2.4.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.3.0...v2.4.0) (2026-11-26)


### Bug Fixes

* Correct Strip libs and output naming ([7a59d00](https://github.com/MorpheApp/morphe-desktop/commit/7a59d0060050a2e1fdc816046544b73ce036354c))
* Hide language subtext when it matches the title ([b5c5ae8](https://github.com/MorpheApp/morphe-desktop/commit/b5c5ae89f657ceed8ad6ad620f0f5383621a2d32))
* Prevent concurrent writes from corrupting config ([6e0fb6c](https://github.com/MorpheApp/morphe-desktop/commit/6e0fb6c6afb7a0098132e97b41b479c9b4831ce4))
* Show update badge only when relevant patches are available ([#455](https://github.com/MorpheApp/morphe-desktop/issues/455)) ([4c9a3b8](https://github.com/MorpheApp/morphe-desktop/commit/4c9a3b8f972bf7ac22418258776b25e6f3146508))
* Stop root mount from keeping the old patched APK ([97be3df](https://github.com/MorpheApp/morphe-desktop/commit/97be3df70f3d90ea6304d09f6494024fbe58e419))
* Support fractional scaling on X11 and XWayland ([#446](https://github.com/MorpheApp/morphe-desktop/issues/446)) ([edfe717](https://github.com/MorpheApp/morphe-desktop/commit/edfe717d39456e26ffb6e2cd0a18fca2b2b73e8c))
* Unmount root mounted apps with the whole command ([#460](https://github.com/MorpheApp/morphe-desktop/issues/460)) ([547f1f5](https://github.com/MorpheApp/morphe-desktop/commit/547f1f52558b85f850b2890b5760de01e8e5f40b))
* Update Patcher and ARSCLib dependency ([683899a](https://github.com/MorpheApp/morphe-desktop/commit/683899a9f2bcb531a3998de8ee3396dd6237f720))


### Features

* Add Codeberg and JSON patch source support ([b37c7b1](https://github.com/MorpheApp/morphe-desktop/commit/b37c7b1e3c8743147b51884b80eeca5236c7ec90))
* Add option to keep original APKs for repatching ([#445](https://github.com/MorpheApp/morphe-desktop/issues/445)) ([4c8659b](https://github.com/MorpheApp/morphe-desktop/commit/4c8659b25f9320993c4a405a20dda49399c76cc6))
* Install patched apps compiled with their baseline profile ([#459](https://github.com/MorpheApp/morphe-desktop/issues/459)) ([5950617](https://github.com/MorpheApp/morphe-desktop/commit/5950617dfff3f286821c068c9d9d416612291b42))


### Performance Improvements

* Speed up startup and loading of apps and patch options ([#454](https://github.com/MorpheApp/morphe-desktop/issues/454)) ([9683a7d](https://github.com/MorpheApp/morphe-desktop/commit/9683a7d82fb5b1c9dc010d2228f213bddf7b1481))

# [2.4.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0-dev.4...v2.4.0-dev.5) (2026-11-26)


### Features

* Add Codeberg and JSON patch source support ([b37c7b1](https://github.com/MorpheApp/morphe-desktop/commit/b37c7b1e3c8743147b51884b80eeca5236c7ec90))

# [2.4.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0-dev.3...v2.4.0-dev.4) (2026-11-25)


### Bug Fixes

* Unmount root mounted apps with the whole command ([#460](https://github.com/MorpheApp/morphe-desktop/issues/460)) ([547f1f5](https://github.com/MorpheApp/morphe-desktop/commit/547f1f52558b85f850b2890b5760de01e8e5f40b))


### Features

* Install patched apps compiled with their baseline profile ([#459](https://github.com/MorpheApp/morphe-desktop/issues/459)) ([5950617](https://github.com/MorpheApp/morphe-desktop/commit/5950617dfff3f286821c068c9d9d416612291b42))

# [2.4.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0-dev.2...v2.4.0-dev.3) (2026-11-25)


### Bug Fixes

* Update Patcher and ARSCLib dependency ([683899a](https://github.com/MorpheApp/morphe-desktop/commit/683899a9f2bcb531a3998de8ee3396dd6237f720))

# [2.4.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.4.0-dev.1...v2.4.0-dev.2) (2026-11-23)


### Bug Fixes

* Correct Strip libs and output naming ([7a59d00](https://github.com/MorpheApp/morphe-desktop/commit/7a59d0060050a2e1fdc816046544b73ce036354c))
* Hide language subtext when it matches the title ([b5c5ae8](https://github.com/MorpheApp/morphe-desktop/commit/b5c5ae89f657ceed8ad6ad620f0f5383621a2d32))
* Prevent concurrent writes from corrupting config ([6e0fb6c](https://github.com/MorpheApp/morphe-desktop/commit/6e0fb6c6afb7a0098132e97b41b479c9b4831ce4))
* Show update badge only when relevant patches are available ([#455](https://github.com/MorpheApp/morphe-desktop/issues/455)) ([4c9a3b8](https://github.com/MorpheApp/morphe-desktop/commit/4c9a3b8f972bf7ac22418258776b25e6f3146508))

# [2.4.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.3.0...v2.4.0-dev.1) (2026-11-22)


### Bug Fixes

* Stop root mount from keeping the old patched APK ([97be3df](https://github.com/MorpheApp/morphe-desktop/commit/97be3df70f3d90ea6304d09f6494024fbe58e419))
* Support fractional scaling on X11 and XWayland ([#446](https://github.com/MorpheApp/morphe-desktop/issues/446)) ([edfe717](https://github.com/MorpheApp/morphe-desktop/commit/edfe717d39456e26ffb6e2cd0a18fca2b2b73e8c))


### Features

* Add option to keep original APKs for repatching ([#445](https://github.com/MorpheApp/morphe-desktop/issues/445)) ([4c8659b](https://github.com/MorpheApp/morphe-desktop/commit/4c8659b25f9320993c4a405a20dda49399c76cc6))


### Performance Improvements

* Speed up startup and loading of apps and patch options ([#454](https://github.com/MorpheApp/morphe-desktop/issues/454)) ([9683a7d](https://github.com/MorpheApp/morphe-desktop/commit/9683a7d82fb5b1c9dc010d2228f213bddf7b1481))

# [2.3.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0...v2.3.0) (2026-11-21)


### Bug Fixes

* Show real app name without a patch bundle ([#436](https://github.com/MorpheApp/morphe-desktop/issues/436)) ([dc09eb9](https://github.com/MorpheApp/morphe-desktop/commit/dc09eb9e0f71dfa156ada236d00d1a4d60ad29c9))
* Show the Play Store icon for uninstalled apps ([#444](https://github.com/MorpheApp/morphe-desktop/issues/444)) ([84e80d2](https://github.com/MorpheApp/morphe-desktop/commit/84e80d242aa64db20cacd6852b5d75273209e0da))
* Update morphe-patcher dependency ([8c6faa2](https://github.com/MorpheApp/morphe-desktop/commit/8c6faa2db358778277c60024134c4d2f351a245d))
* Update Patcher dependency ([3e7fd0e](https://github.com/MorpheApp/morphe-desktop/commit/3e7fd0e46a0226338273afc528765b0e70a77f1d))


### Features

* Rework About into Settings subpage ([#441](https://github.com/MorpheApp/morphe-desktop/issues/441)) ([8450c6f](https://github.com/MorpheApp/morphe-desktop/commit/8450c6f76b62ad8b0483289098518a36825f1fd9))
* Rework patch sources and versions screen + Dialog Consolidation ([#433](https://github.com/MorpheApp/morphe-desktop/issues/433)) ([70be7ca](https://github.com/MorpheApp/morphe-desktop/commit/70be7ca458df9999c2b60b5982697e716604fba4))
* Rework status banners and add source update banner ([#440](https://github.com/MorpheApp/morphe-desktop/issues/440)) ([e4d111a](https://github.com/MorpheApp/morphe-desktop/commit/e4d111a89514bdcbd5e42aff32a9f2c25b777b30))
* Show app form factors in GUI and CLI ([#435](https://github.com/MorpheApp/morphe-desktop/issues/435)) ([3a41067](https://github.com/MorpheApp/morphe-desktop/commit/3a41067a67f9d30946075302cfdde5db2eb69be9))
* Show contributors and supporters in settings about screen ([#442](https://github.com/MorpheApp/morphe-desktop/issues/442)) ([7b42de6](https://github.com/MorpheApp/morphe-desktop/commit/7b42de63c5054450bc2dd771a2ed31eb3b489fbf))

# [2.3.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.3.0-dev.3...v2.3.0-dev.4) (2026-11-21)


### Bug Fixes

* Show the Play Store icon for uninstalled apps ([#444](https://github.com/MorpheApp/morphe-desktop/issues/444)) ([84e80d2](https://github.com/MorpheApp/morphe-desktop/commit/84e80d242aa64db20cacd6852b5d75273209e0da))


### Features

* Rework About into Settings subpage ([#441](https://github.com/MorpheApp/morphe-desktop/issues/441)) ([8450c6f](https://github.com/MorpheApp/morphe-desktop/commit/8450c6f76b62ad8b0483289098518a36825f1fd9))
* Rework status banners and add source update banner ([#440](https://github.com/MorpheApp/morphe-desktop/issues/440)) ([e4d111a](https://github.com/MorpheApp/morphe-desktop/commit/e4d111a89514bdcbd5e42aff32a9f2c25b777b30))
* Show contributors and supporters in settings about screen ([#442](https://github.com/MorpheApp/morphe-desktop/issues/442)) ([7b42de6](https://github.com/MorpheApp/morphe-desktop/commit/7b42de63c5054450bc2dd771a2ed31eb3b489fbf))

# [2.3.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.3.0-dev.2...v2.3.0-dev.3) (2026-11-18)


### Bug Fixes

* Update Patcher dependency ([3e7fd0e](https://github.com/MorpheApp/morphe-desktop/commit/3e7fd0e46a0226338273afc528765b0e70a77f1d))


### Features

* Rework patch sources and versions screen + Dialog Consolidation ([#433](https://github.com/MorpheApp/morphe-desktop/issues/433)) ([70be7ca](https://github.com/MorpheApp/morphe-desktop/commit/70be7ca458df9999c2b60b5982697e716604fba4))

# [2.3.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.3.0-dev.1...v2.3.0-dev.2) (2026-11-16)


### Bug Fixes

* Show real app name without a patch bundle ([#436](https://github.com/MorpheApp/morphe-desktop/issues/436)) ([dc09eb9](https://github.com/MorpheApp/morphe-desktop/commit/dc09eb9e0f71dfa156ada236d00d1a4d60ad29c9))
* Update morphe-patcher dependency ([8c6faa2](https://github.com/MorpheApp/morphe-desktop/commit/8c6faa2db358778277c60024134c4d2f351a245d))

# [2.3.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0...v2.3.0-dev.1) (2026-11-15)


### Features

* Show app form factors in GUI and CLI ([#435](https://github.com/MorpheApp/morphe-desktop/issues/435)) ([3a41067](https://github.com/MorpheApp/morphe-desktop/commit/3a41067a67f9d30946075302cfdde5db2eb69be9))

# [2.2.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.1...v2.2.0) (2026-11-15)


### Bug Fixes

* Apply options when patch name capitalization differs ([#425](https://github.com/MorpheApp/morphe-desktop/issues/425)) ([f77a10f](https://github.com/MorpheApp/morphe-desktop/commit/f77a10f99d6e5489961225bee8d5e205d9748260))
* Handle app names that aren't valid in file names ([eaa3e1d](https://github.com/MorpheApp/morphe-desktop/commit/eaa3e1ddd2138d3da0a086172542386959c7d8cc))
* Native root mount implementation and pre-mount checks ([#423](https://github.com/MorpheApp/morphe-desktop/issues/423)) ([03ed5b5](https://github.com/MorpheApp/morphe-desktop/commit/03ed5b58519bd916055587d174e1336c9db8fb40))
* Send the build code and form factor to apk web-search ([6084ecf](https://github.com/MorpheApp/morphe-desktop/commit/6084ecf763638bec9d2651c22de6c39a5fa2f447))
* Show device status on phones with Secure Folder ([#429](https://github.com/MorpheApp/morphe-desktop/issues/429)) ([36dec7a](https://github.com/MorpheApp/morphe-desktop/commit/36dec7affdb67394e40cef5a7e95e434e77fa679))
* Update morphe-patcher dependency ([1c50c41](https://github.com/MorpheApp/morphe-desktop/commit/1c50c41f04165c1fcc16078ca87a430d8a89770f))
* Update multi-bundle options outside the bundle directory ([#427](https://github.com/MorpheApp/morphe-desktop/issues/427)) ([e2971b1](https://github.com/MorpheApp/morphe-desktop/commit/e2971b1b4f4d43c06c8c8372da84e4dc7a42cf03))
* Update Patcher dependency ([3485898](https://github.com/MorpheApp/morphe-desktop/commit/34858987bc1971d5aef4650e096121a6fc402429))
* Update Patcher dependency ([d0dded5](https://github.com/MorpheApp/morphe-desktop/commit/d0dded51e89cfe1b14083b8f3ccc0dad97a5640a))
* Update Patcher dependency ([9116676](https://github.com/MorpheApp/morphe-desktop/commit/9116676d54d308d69f4c1081e27ca720e347ecfe))
* Update to latest Patcher ([19d9483](https://github.com/MorpheApp/morphe-desktop/commit/19d948358d6f2b3785ffb860fafaf85a51bf2038))
* Update to latest Patcher and ARSCLib ([2800436](https://github.com/MorpheApp/morphe-desktop/commit/2800436d1d2ca249c8a3a9a3988bc700014dc0d7))


### Features

* Add "More apps" app card ([760abbc](https://github.com/MorpheApp/morphe-desktop/commit/760abbcb0f2ba83937b9316654d33cad74d314ca))
* Add `Outlines` toggle ([#434](https://github.com/MorpheApp/morphe-desktop/issues/434)) ([9fbf79a](https://github.com/MorpheApp/morphe-desktop/commit/9fbf79a4a2695e43682ae4303a8c1058577a2d38))
* Display required build number on version chips ([#412](https://github.com/MorpheApp/morphe-desktop/issues/412)) ([aa572ff](https://github.com/MorpheApp/morphe-desktop/commit/aa572ff6cec46b8a90c8131e4ab7c79de1c32988))
* Expand cache management and granular clearing ([#411](https://github.com/MorpheApp/morphe-desktop/issues/411)) ([01295c9](https://github.com/MorpheApp/morphe-desktop/commit/01295c939f80cb68448f8014613908d0ba9339ae))
* Pass the OBB files of a bundle to patches ([#422](https://github.com/MorpheApp/morphe-desktop/issues/422)) ([e8b92d9](https://github.com/MorpheApp/morphe-desktop/commit/e8b92d9a9793f2731eff63886fa048c587ce88f2))
* Redesign settings as integrated page ([#430](https://github.com/MorpheApp/morphe-desktop/issues/430)) ([2de3ed9](https://github.com/MorpheApp/morphe-desktop/commit/2de3ed91515ffa48150c9ee9365cda878888f00c))
* Show app icons on application cards ([#428](https://github.com/MorpheApp/morphe-desktop/issues/428)) ([31df643](https://github.com/MorpheApp/morphe-desktop/commit/31df643b0b6123d0b8859c91ea05a5e50755242d))

# [2.2.0-dev.19](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.18...v2.2.0-dev.19) (2026-11-15)


### Bug Fixes

* Update Patcher dependency ([3485898](https://github.com/MorpheApp/morphe-desktop/commit/34858987bc1971d5aef4650e096121a6fc402429))

# [2.2.0-dev.18](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.17...v2.2.0-dev.18) (2026-11-14)


### Features

* Add `Outlines` toggle ([#434](https://github.com/MorpheApp/morphe-desktop/issues/434)) ([9fbf79a](https://github.com/MorpheApp/morphe-desktop/commit/9fbf79a4a2695e43682ae4303a8c1058577a2d38))

# [2.2.0-dev.17](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.16...v2.2.0-dev.17) (2026-11-14)


### Bug Fixes

* Update Patcher dependency ([d0dded5](https://github.com/MorpheApp/morphe-desktop/commit/d0dded51e89cfe1b14083b8f3ccc0dad97a5640a))

# [2.2.0-dev.16](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.15...v2.2.0-dev.16) (2026-11-14)


### Features

* Redesign settings as integrated page ([#430](https://github.com/MorpheApp/morphe-desktop/issues/430)) ([2de3ed9](https://github.com/MorpheApp/morphe-desktop/commit/2de3ed91515ffa48150c9ee9365cda878888f00c))

# [2.2.0-dev.15](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.14...v2.2.0-dev.15) (2026-11-14)


### Bug Fixes

* Update Patcher dependency ([9116676](https://github.com/MorpheApp/morphe-desktop/commit/9116676d54d308d69f4c1081e27ca720e347ecfe))

# [2.2.0-dev.14](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.13...v2.2.0-dev.14) (2026-11-13)


### Bug Fixes

* Send the build code and form factor to apk web-search ([6084ecf](https://github.com/MorpheApp/morphe-desktop/commit/6084ecf763638bec9d2651c22de6c39a5fa2f447))

# [2.2.0-dev.13](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.12...v2.2.0-dev.13) (2026-11-13)


### Bug Fixes

* Update morphe-patcher dependency ([1c50c41](https://github.com/MorpheApp/morphe-desktop/commit/1c50c41f04165c1fcc16078ca87a430d8a89770f))

# [2.2.0-dev.12](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.11...v2.2.0-dev.12) (2026-11-10)


### Bug Fixes

* Show device status on phones with Secure Folder ([#429](https://github.com/MorpheApp/morphe-desktop/issues/429)) ([36dec7a](https://github.com/MorpheApp/morphe-desktop/commit/36dec7affdb67394e40cef5a7e95e434e77fa679))

# [2.2.0-dev.11](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.10...v2.2.0-dev.11) (2026-11-09)


### Features

* Add "More apps" app card ([760abbc](https://github.com/MorpheApp/morphe-desktop/commit/760abbcb0f2ba83937b9316654d33cad74d314ca))

# [2.2.0-dev.10](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.9...v2.2.0-dev.10) (2026-11-09)


### Bug Fixes

* Update to latest Patcher and ARSCLib ([2800436](https://github.com/MorpheApp/morphe-desktop/commit/2800436d1d2ca249c8a3a9a3988bc700014dc0d7))

# [2.2.0-dev.9](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.8...v2.2.0-dev.9) (2026-11-09)


### Bug Fixes

* Handle app names that aren't valid in file names ([eaa3e1d](https://github.com/MorpheApp/morphe-desktop/commit/eaa3e1ddd2138d3da0a086172542386959c7d8cc))

# [2.2.0-dev.8](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.7...v2.2.0-dev.8) (2026-11-09)


### Features

* Show app icons on application cards ([#428](https://github.com/MorpheApp/morphe-desktop/issues/428)) ([31df643](https://github.com/MorpheApp/morphe-desktop/commit/31df643b0b6123d0b8859c91ea05a5e50755242d))

# [2.2.0-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.6...v2.2.0-dev.7) (2026-11-09)


### Bug Fixes

* Update multi-bundle options outside the bundle directory ([#427](https://github.com/MorpheApp/morphe-desktop/issues/427)) ([e2971b1](https://github.com/MorpheApp/morphe-desktop/commit/e2971b1b4f4d43c06c8c8372da84e4dc7a42cf03))

# [2.2.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.5...v2.2.0-dev.6) (2026-11-08)


### Bug Fixes

* Apply options when patch name capitalization differs ([#425](https://github.com/MorpheApp/morphe-desktop/issues/425)) ([f77a10f](https://github.com/MorpheApp/morphe-desktop/commit/f77a10f99d6e5489961225bee8d5e205d9748260))

# [2.2.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.4...v2.2.0-dev.5) (2026-11-08)


### Bug Fixes

* Native root mount implementation and pre-mount checks ([#423](https://github.com/MorpheApp/morphe-desktop/issues/423)) ([03ed5b5](https://github.com/MorpheApp/morphe-desktop/commit/03ed5b58519bd916055587d174e1336c9db8fb40))

# [2.2.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.3...v2.2.0-dev.4) (2026-11-08)


### Features

* Pass the OBB files of a bundle to patches ([#422](https://github.com/MorpheApp/morphe-desktop/issues/422)) ([e8b92d9](https://github.com/MorpheApp/morphe-desktop/commit/e8b92d9a9793f2731eff63886fa048c587ce88f2))

# [2.2.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.2...v2.2.0-dev.3) (2026-11-07)


### Bug Fixes

* Update to latest Patcher ([19d9483](https://github.com/MorpheApp/morphe-desktop/commit/19d948358d6f2b3785ffb860fafaf85a51bf2038))

# [2.2.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.2.0-dev.1...v2.2.0-dev.2) (2026-11-07)


### Features

* Display required build number on version chips ([#412](https://github.com/MorpheApp/morphe-desktop/issues/412)) ([aa572ff](https://github.com/MorpheApp/morphe-desktop/commit/aa572ff6cec46b8a90c8131e4ab7c79de1c32988))

# [2.2.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.1...v2.2.0-dev.1) (2026-11-06)


### Features

* Expand cache management and granular clearing ([#411](https://github.com/MorpheApp/morphe-desktop/issues/411)) ([01295c9](https://github.com/MorpheApp/morphe-desktop/commit/01295c939f80cb68448f8014613908d0ba9339ae))

## [2.1.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0...v2.1.1) (2026-11-06)


### Bug Fixes

* Resolve relative input path when staging split bundles ([edcdccb](https://github.com/MorpheApp/morphe-desktop/commit/edcdccb00efafeb906be4bb70c106ef708775786))

## [2.1.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0...v2.1.1-dev.1) (2026-11-06)


### Bug Fixes

* Resolve relative input path when staging split bundles ([edcdccb](https://github.com/MorpheApp/morphe-desktop/commit/edcdccb00efafeb906be4bb70c106ef708775786))

# [2.1.0](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0...v2.1.0) (2026-11-06)


### Bug Fixes

* Update to latest Patcher ([faf97a5](https://github.com/MorpheApp/morphe-desktop/commit/faf97a50f754745cc53eba8c491becbf50eb7d65))


### Features

* Add root mounting support to GUI ([#404](https://github.com/MorpheApp/morphe-desktop/issues/404)) ([5280710](https://github.com/MorpheApp/morphe-desktop/commit/52807105b090c1e07eb6b9dfe5bba1b027d333cb))
* Expose developer options in GUI settings ([#408](https://github.com/MorpheApp/morphe-desktop/issues/408)) ([48fb66f](https://github.com/MorpheApp/morphe-desktop/commit/48fb66f7851b3e8f7ac40b7f224f5ca71f6b074b))
* Move `Tools` into `Settings` dialog ([#407](https://github.com/MorpheApp/morphe-desktop/issues/407)) ([36f3f2d](https://github.com/MorpheApp/morphe-desktop/commit/36f3f2de660726e99826617a67941865f241c335))
* Show patching progress as the patcher reports it ([b3aa432](https://github.com/MorpheApp/morphe-desktop/commit/b3aa43247e3d3c238308f4dfe04954b45cae8bc7))

# [2.1.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0-dev.4...v2.1.0-dev.5) (2026-11-06)


### Features

* Expose developer options in GUI settings ([#408](https://github.com/MorpheApp/morphe-desktop/issues/408)) ([48fb66f](https://github.com/MorpheApp/morphe-desktop/commit/48fb66f7851b3e8f7ac40b7f224f5ca71f6b074b))

# [2.1.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0-dev.3...v2.1.0-dev.4) (2026-11-05)


### Bug Fixes

* Update to latest Patcher ([faf97a5](https://github.com/MorpheApp/morphe-desktop/commit/faf97a50f754745cc53eba8c491becbf50eb7d65))

# [2.1.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0-dev.2...v2.1.0-dev.3) (2026-11-05)


### Features

* Show patching progress as the patcher reports it ([b3aa432](https://github.com/MorpheApp/morphe-desktop/commit/b3aa43247e3d3c238308f4dfe04954b45cae8bc7))

# [2.1.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.1.0-dev.1...v2.1.0-dev.2) (2026-11-04)


### Features

* Move `Tools` into `Settings` dialog ([#407](https://github.com/MorpheApp/morphe-desktop/issues/407)) ([36f3f2d](https://github.com/MorpheApp/morphe-desktop/commit/36f3f2de660726e99826617a67941865f241c335))

# [2.1.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0...v2.1.0-dev.1) (2026-11-04)


### Features

* Add root mounting support to GUI ([#404](https://github.com/MorpheApp/morphe-desktop/issues/404)) ([5280710](https://github.com/MorpheApp/morphe-desktop/commit/52807105b090c1e07eb6b9dfe5bba1b027d333cb))

# [2.0.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0...v2.0.0) (2026-11-04)


### Bug Fixes

* Report patching steps and log levels as events ([daaf936](https://github.com/MorpheApp/morphe-desktop/commit/daaf9361fb5bcf79374cd3a5a0425396c1de33cd))
* Resolve card text contrast in Monochrome Light Mode ([4ebc790](https://github.com/MorpheApp/morphe-desktop/commit/4ebc7908b25aef280858112b55451de5b78ff405))


### Features

* Add support for Windows on ARM ([#399](https://github.com/MorpheApp/morphe-desktop/issues/399)) ([a573962](https://github.com/MorpheApp/morphe-desktop/commit/a573962804a690ff3e75a27c01bdac4813519165))
* GUI 2.0 overhaul ([#393](https://github.com/MorpheApp/morphe-desktop/issues/393)) ([6d2bf56](https://github.com/MorpheApp/morphe-desktop/commit/6d2bf566dc41c89b42069f9419e1238d50eae4b5))
* Sign with PKCS12, BKS and JKS keystores as they are ([8425c01](https://github.com/MorpheApp/morphe-desktop/commit/8425c019d5653285398625195159a3918158c02b))


### Performance Improvements

* Write the patched APK in one pass and sign it in place ([#403](https://github.com/MorpheApp/morphe-desktop/issues/403)) ([e9ac86e](https://github.com/MorpheApp/morphe-desktop/commit/e9ac86e8e95153706c0b8ff64e12e411477fe3f4))


### BREAKING CHANGES

* Migrated Desktop to use GUI 2.0.

# [2.0.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0-dev.5...v2.0.0-dev.6) (2026-11-03)


### Bug Fixes

* Report patching steps and log levels as events ([daaf936](https://github.com/MorpheApp/morphe-desktop/commit/daaf9361fb5bcf79374cd3a5a0425396c1de33cd))

# [2.0.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0-dev.4...v2.0.0-dev.5) (2026-11-02)


### Performance Improvements

* Write the patched APK in one pass and sign it in place ([#403](https://github.com/MorpheApp/morphe-desktop/issues/403)) ([e9ac86e](https://github.com/MorpheApp/morphe-desktop/commit/e9ac86e8e95153706c0b8ff64e12e411477fe3f4))

# [2.0.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0-dev.3...v2.0.0-dev.4) (2026-11-01)


### Features

* Sign with PKCS12, BKS and JKS keystores as they are ([8425c01](https://github.com/MorpheApp/morphe-desktop/commit/8425c019d5653285398625195159a3918158c02b))

# [2.0.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0-dev.2...v2.0.0-dev.3) (2026-11-01)


### Bug Fixes

* Resolve card text contrast in Monochrome Light Mode ([4ebc790](https://github.com/MorpheApp/morphe-desktop/commit/4ebc7908b25aef280858112b55451de5b78ff405))

# [2.0.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v2.0.0-dev.1...v2.0.0-dev.2) (2026-11-01)


### Features

* Add support for Windows on ARM ([#399](https://github.com/MorpheApp/morphe-desktop/issues/399)) ([a573962](https://github.com/MorpheApp/morphe-desktop/commit/a573962804a690ff3e75a27c01bdac4813519165))

# [2.0.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0...v2.0.0-dev.1) (2026-11-01)


### Features

* GUI 2.0 overhaul ([#393](https://github.com/MorpheApp/morphe-desktop/issues/393)) ([6d2bf56](https://github.com/MorpheApp/morphe-desktop/commit/6d2bf566dc41c89b42069f9419e1238d50eae4b5))


### BREAKING CHANGES

* Migrated Desktop to use GUI 2.0.

# [1.20.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.1...v1.20.0) (2026-10-30)


### Bug Fixes

* Update to latest Patcher ([86594e7](https://github.com/MorpheApp/morphe-desktop/commit/86594e7d02ca0978858163fe378a330e9574c91f))
* Update to latest Patcher ([b470dc2](https://github.com/MorpheApp/morphe-desktop/commit/b470dc21324906a462ffbe6e0a38830b5ba5459f))
* Update to latest Patcher ([cf997cd](https://github.com/MorpheApp/morphe-desktop/commit/cf997cde94fbeb30bb6dc29da5c08869bb066a0f))
* Update to latest Patcher ([730d41b](https://github.com/MorpheApp/morphe-desktop/commit/730d41b3778a2c4c2993de982ad521c3610783bf))
* Update to latest Patcher ([2a0f901](https://github.com/MorpheApp/morphe-desktop/commit/2a0f901d9041b4d5ab4dd49743f3864ebe81daab))
* Update to latest Patcher ([4f580f0](https://github.com/MorpheApp/morphe-desktop/commit/4f580f0cf7eeaf9943c13d685765916a16199c1e))


### Features

* Verify patch bundle signatures and pin the signing key ([67dcf06](https://github.com/MorpheApp/morphe-desktop/commit/67dcf060f3231570dae3903d237768a372a2146c))

# [1.20.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0-dev.5...v1.20.0-dev.6) (2026-10-29)


### Bug Fixes

* Update to latest Patcher ([b470dc2](https://github.com/MorpheApp/morphe-desktop/commit/b470dc21324906a462ffbe6e0a38830b5ba5459f))

# [1.20.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0-dev.4...v1.20.0-dev.5) (2026-10-28)


### Bug Fixes

* Update to latest Patcher ([cf997cd](https://github.com/MorpheApp/morphe-desktop/commit/cf997cde94fbeb30bb6dc29da5c08869bb066a0f))

# [1.20.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0-dev.3...v1.20.0-dev.4) (2026-10-28)


### Bug Fixes

* Update to latest Patcher ([730d41b](https://github.com/MorpheApp/morphe-desktop/commit/730d41b3778a2c4c2993de982ad521c3610783bf))

# [1.20.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0-dev.2...v1.20.0-dev.3) (2026-10-27)


### Bug Fixes

* Update to latest Patcher ([2a0f901](https://github.com/MorpheApp/morphe-desktop/commit/2a0f901d9041b4d5ab4dd49743f3864ebe81daab))

# [1.20.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.20.0-dev.1...v1.20.0-dev.2) (2026-10-26)


### Bug Fixes

* Update to latest Patcher ([4f580f0](https://github.com/MorpheApp/morphe-desktop/commit/4f580f0cf7eeaf9943c13d685765916a16199c1e))

# [1.20.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.1...v1.20.0-dev.1) (2026-10-26)


### Features

* Verify patch bundle signatures and pin the signing key ([67dcf06](https://github.com/MorpheApp/morphe-desktop/commit/67dcf060f3231570dae3903d237768a372a2146c))

## [1.19.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0...v1.19.1) (2026-10-25)


### Bug Fixes

* Allow APK bundles in app details file picker ([#383](https://github.com/MorpheApp/morphe-desktop/issues/383)) ([5891099](https://github.com/MorpheApp/morphe-desktop/commit/5891099928208aad44a800fa63c66b3edfe73fc5))
* Sort supported app versions by version number ([#390](https://github.com/MorpheApp/morphe-desktop/issues/390)) ([bc918a3](https://github.com/MorpheApp/morphe-desktop/commit/bc918a395b29aa35d3bf5acfcf18b4101b70a635))
* Update to latest Patcher ([19c9176](https://github.com/MorpheApp/morphe-desktop/commit/19c9176fff9dcc268ae4979890ffcd177cdea122))

## [1.19.1-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.1-dev.2...v1.19.1-dev.3) (2026-10-25)


### Bug Fixes

* Sort supported app versions by version number ([#390](https://github.com/MorpheApp/morphe-desktop/issues/390)) ([bc918a3](https://github.com/MorpheApp/morphe-desktop/commit/bc918a395b29aa35d3bf5acfcf18b4101b70a635))

## [1.19.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.1-dev.1...v1.19.1-dev.2) (2026-10-25)


### Bug Fixes

* Update to latest Patcher ([19c9176](https://github.com/MorpheApp/morphe-desktop/commit/19c9176fff9dcc268ae4979890ffcd177cdea122))

## [1.19.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0...v1.19.1-dev.1) (2026-10-23)


### Bug Fixes

* Allow APK bundles in app details file picker ([#383](https://github.com/MorpheApp/morphe-desktop/issues/383)) ([5891099](https://github.com/MorpheApp/morphe-desktop/commit/5891099928208aad44a800fa63c66b3edfe73fc5))

# [1.19.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1...v1.19.0) (2026-10-22)


### Bug Fixes

* Clean up temporary directories when cancelling patching ([12d30a5](https://github.com/MorpheApp/morphe-desktop/commit/12d30a5d8ce98e556b980378bd7eb331394e8be1))
* Create the default keystore on the first signed run ([#373](https://github.com/MorpheApp/morphe-desktop/issues/373)) ([15ef3d0](https://github.com/MorpheApp/morphe-desktop/commit/15ef3d00c92d520604db3d0423261d6c660df944))
* Eliminate UI freezes across screens, dialogs, and keystore actions ([#354](https://github.com/MorpheApp/morphe-desktop/issues/354)) ([2bbce0c](https://github.com/MorpheApp/morphe-desktop/commit/2bbce0cb4de192c32c8c7896524350a0f8cd89ea))
* Keep files in the -t directory after patching ([#368](https://github.com/MorpheApp/morphe-desktop/issues/368)) ([c1d3182](https://github.com/MorpheApp/morphe-desktop/commit/c1d318275d7327070d77bd3c546e4d6761a58211))
* Log total patching time ([508e110](https://github.com/MorpheApp/morphe-desktop/commit/508e11091c42dadeb9d74a9e6a1015dcca81b160))
* Resolve IDE code inspections ([#366](https://github.com/MorpheApp/morphe-desktop/issues/366)) ([c4d13af](https://github.com/MorpheApp/morphe-desktop/commit/c4d13af90fe773ae02ac0def77dcea665fc2faa8))
* Restore SLF4J service provider in fat JAR ([#376](https://github.com/MorpheApp/morphe-desktop/issues/376)) ([ed07db7](https://github.com/MorpheApp/morphe-desktop/commit/ed07db7a1d20bd05d1dd62de74b4c53d59c97105))
* Revert skiko dependency update ([d17e3ad](https://github.com/MorpheApp/morphe-desktop/commit/d17e3ad929e0d53854ca75fa0dd2021b3a42313c))
* Unify CLI & GUI logic into engine ([#343](https://github.com/MorpheApp/morphe-desktop/issues/343)) ([5390323](https://github.com/MorpheApp/morphe-desktop/commit/5390323465cb1b8aae87498c34c0c02fdd9d3b1c))
* Unify design system components ([#358](https://github.com/MorpheApp/morphe-desktop/issues/358)) ([4695c01](https://github.com/MorpheApp/morphe-desktop/commit/4695c0164223b79c9ea0eadd30538d5e1990ad47))
* Update ARSCLib dependency ([d3e17ab](https://github.com/MorpheApp/morphe-desktop/commit/d3e17ab72bfd1834c6dd432a477bec98bfb2a8c1))
* Update patcher dependency ([9686343](https://github.com/MorpheApp/morphe-desktop/commit/9686343123ab8e6135614cab104e583de0f59219))
* Update patcher dependency ([4c8cbd0](https://github.com/MorpheApp/morphe-desktop/commit/4c8cbd001f87277ab451c328e5a329782518076a))
* Update patcher dependency ([aa33e15](https://github.com/MorpheApp/morphe-desktop/commit/aa33e15c97eb90f723ea2b459fe64a658114afe0))
* Update patcher dependency ([1b7d236](https://github.com/MorpheApp/morphe-desktop/commit/1b7d236a5f408966d81b88adef329d0e0d529aa3))
* Update patcher dependency ([ccc9fbd](https://github.com/MorpheApp/morphe-desktop/commit/ccc9fbd3e081fad6ae724518e11f77c07ab017eb))
* Update patcher dependency ([b02ca08](https://github.com/MorpheApp/morphe-desktop/commit/b02ca08c0f9de7a8f80dd31089e401a6790cdf53))
* Update to latest patcher ([a1bc2ce](https://github.com/MorpheApp/morphe-desktop/commit/a1bc2ced7abcc555d37c78d87b5b94024d3d5c57))
* Update to latest Patcher ([e15cf74](https://github.com/MorpheApp/morphe-desktop/commit/e15cf74ef4774b352393cf89615970d57278a5ae))
* Update to latest Patcher ([31c6eee](https://github.com/MorpheApp/morphe-desktop/commit/31c6eee2dfd8037c7ba29b0d4fe68c181b2ce720))
* Update to latest Patcher ([adacc9d](https://github.com/MorpheApp/morphe-desktop/commit/adacc9d1a393041d38fe5f637425b4e849d4fdca))


### Features

* Add `--validate` CLI argument ([62579bb](https://github.com/MorpheApp/morphe-desktop/commit/62579bbdcb03e287ee947a346e591576d3c530be))
* Port `Lava lamp` background animation ([#369](https://github.com/MorpheApp/morphe-desktop/issues/369)) ([6f631e4](https://github.com/MorpheApp/morphe-desktop/commit/6f631e4e3b2a9c0d681746e210fbd794092e754e))
* Update to Patcher 2.0.0 ([#357](https://github.com/MorpheApp/morphe-desktop/issues/357)) ([273f5b4](https://github.com/MorpheApp/morphe-desktop/commit/273f5b48ce94d39726b02a499b80520d7c2093cd))

# [1.19.0-dev.20](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.19...v1.19.0-dev.20) (2026-10-22)


### Bug Fixes

* Clean up temporary directories when cancelling patching ([12d30a5](https://github.com/MorpheApp/morphe-desktop/commit/12d30a5d8ce98e556b980378bd7eb331394e8be1))

# [1.19.0-dev.19](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.18...v1.19.0-dev.19) (2026-10-21)


### Bug Fixes

* Update ARSCLib dependency ([d3e17ab](https://github.com/MorpheApp/morphe-desktop/commit/d3e17ab72bfd1834c6dd432a477bec98bfb2a8c1))

# [1.19.0-dev.18](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.17...v1.19.0-dev.18) (2026-10-21)


### Bug Fixes

* Update patcher dependency ([9686343](https://github.com/MorpheApp/morphe-desktop/commit/9686343123ab8e6135614cab104e583de0f59219))

# [1.19.0-dev.17](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.16...v1.19.0-dev.17) (2026-10-20)


### Bug Fixes

* Create the default keystore on the first signed run ([#373](https://github.com/MorpheApp/morphe-desktop/issues/373)) ([15ef3d0](https://github.com/MorpheApp/morphe-desktop/commit/15ef3d00c92d520604db3d0423261d6c660df944))

# [1.19.0-dev.16](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.15...v1.19.0-dev.16) (2026-10-20)


### Bug Fixes

* Update patcher dependency ([4c8cbd0](https://github.com/MorpheApp/morphe-desktop/commit/4c8cbd001f87277ab451c328e5a329782518076a))

# [1.19.0-dev.15](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.14...v1.19.0-dev.15) (2026-10-19)


### Bug Fixes

* Restore SLF4J service provider in fat JAR ([#376](https://github.com/MorpheApp/morphe-desktop/issues/376)) ([ed07db7](https://github.com/MorpheApp/morphe-desktop/commit/ed07db7a1d20bd05d1dd62de74b4c53d59c97105))

# [1.19.0-dev.14](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.13...v1.19.0-dev.14) (2026-10-19)


### Bug Fixes

* Update patcher dependency ([aa33e15](https://github.com/MorpheApp/morphe-desktop/commit/aa33e15c97eb90f723ea2b459fe64a658114afe0))

# [1.19.0-dev.13](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.12...v1.19.0-dev.13) (2026-10-19)


### Bug Fixes

* Update patcher dependency ([1b7d236](https://github.com/MorpheApp/morphe-desktop/commit/1b7d236a5f408966d81b88adef329d0e0d529aa3))

# [1.19.0-dev.12](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.11...v1.19.0-dev.12) (2026-10-19)


### Bug Fixes

* Update patcher dependency ([ccc9fbd](https://github.com/MorpheApp/morphe-desktop/commit/ccc9fbd3e081fad6ae724518e11f77c07ab017eb))

# [1.19.0-dev.11](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.10...v1.19.0-dev.11) (2026-10-19)


### Bug Fixes

* Update patcher dependency ([b02ca08](https://github.com/MorpheApp/morphe-desktop/commit/b02ca08c0f9de7a8f80dd31089e401a6790cdf53))

# [1.19.0-dev.10](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.9...v1.19.0-dev.10) (2026-10-19)


### Bug Fixes

* Update to latest Patcher ([e15cf74](https://github.com/MorpheApp/morphe-desktop/commit/e15cf74ef4774b352393cf89615970d57278a5ae))

# [1.19.0-dev.9](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.8...v1.19.0-dev.9) (2026-10-19)


### Bug Fixes

* Update to latest Patcher ([31c6eee](https://github.com/MorpheApp/morphe-desktop/commit/31c6eee2dfd8037c7ba29b0d4fe68c181b2ce720))

# [1.19.0-dev.8](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.7...v1.19.0-dev.8) (2026-10-19)


### Features

* Port `Lava lamp` background animation ([#369](https://github.com/MorpheApp/morphe-desktop/issues/369)) ([6f631e4](https://github.com/MorpheApp/morphe-desktop/commit/6f631e4e3b2a9c0d681746e210fbd794092e754e))

# [1.19.0-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.6...v1.19.0-dev.7) (2026-10-18)


### Bug Fixes

* Keep files in the -t directory after patching ([#368](https://github.com/MorpheApp/morphe-desktop/issues/368)) ([c1d3182](https://github.com/MorpheApp/morphe-desktop/commit/c1d318275d7327070d77bd3c546e4d6761a58211))

# [1.19.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.5...v1.19.0-dev.6) (2026-10-18)


### Bug Fixes

* Resolve IDE code inspections ([#366](https://github.com/MorpheApp/morphe-desktop/issues/366)) ([c4d13af](https://github.com/MorpheApp/morphe-desktop/commit/c4d13af90fe773ae02ac0def77dcea665fc2faa8))

# [1.19.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.4...v1.19.0-dev.5) (2026-10-18)


### Bug Fixes

* Unify design system components ([#358](https://github.com/MorpheApp/morphe-desktop/issues/358)) ([4695c01](https://github.com/MorpheApp/morphe-desktop/commit/4695c0164223b79c9ea0eadd30538d5e1990ad47))

# [1.19.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.3...v1.19.0-dev.4) (2026-10-17)


### Features

* Add `--validate` CLI argument ([62579bb](https://github.com/MorpheApp/morphe-desktop/commit/62579bbdcb03e287ee947a346e591576d3c530be))

# [1.19.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.2...v1.19.0-dev.3) (2026-10-17)


### Bug Fixes

* Log total patching time ([508e110](https://github.com/MorpheApp/morphe-desktop/commit/508e11091c42dadeb9d74a9e6a1015dcca81b160))

# [1.19.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.19.0-dev.1...v1.19.0-dev.2) (2026-10-16)


### Bug Fixes

* Update to latest patcher ([a1bc2ce](https://github.com/MorpheApp/morphe-desktop/commit/a1bc2ced7abcc555d37c78d87b5b94024d3d5c57))

# [1.19.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.2-dev.4...v1.19.0-dev.1) (2026-10-16)


### Features

* Update to Patcher 2.0.0 ([#357](https://github.com/MorpheApp/morphe-desktop/issues/357)) ([273f5b4](https://github.com/MorpheApp/morphe-desktop/commit/273f5b48ce94d39726b02a499b80520d7c2093cd))

## [1.18.2-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.2-dev.3...v1.18.2-dev.4) (2026-10-11)


### Bug Fixes

* Eliminate UI freezes across screens, dialogs, and keystore actions ([#354](https://github.com/MorpheApp/morphe-desktop/issues/354)) ([2bbce0c](https://github.com/MorpheApp/morphe-desktop/commit/2bbce0cb4de192c32c8c7896524350a0f8cd89ea))

## [1.18.2-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.2-dev.2...v1.18.2-dev.3) (2026-10-11)


### Bug Fixes

* Update to latest Patcher ([adacc9d](https://github.com/MorpheApp/morphe-desktop/commit/adacc9d1a393041d38fe5f637425b4e849d4fdca))

## [1.18.2-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.2-dev.1...v1.18.2-dev.2) (2026-10-10)


### Bug Fixes

* Revert skiko dependency update ([d17e3ad](https://github.com/MorpheApp/morphe-desktop/commit/d17e3ad929e0d53854ca75fa0dd2021b3a42313c))

## [1.18.2-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1...v1.18.2-dev.1) (2026-10-10)


### Bug Fixes

* Unify CLI & GUI logic into engine ([#343](https://github.com/MorpheApp/morphe-desktop/issues/343)) ([5390323](https://github.com/MorpheApp/morphe-desktop/commit/5390323465cb1b8aae87498c34c0c02fdd9d3b1c))

## [1.18.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0...v1.18.1) (2026-10-05)


### Bug Fixes

* Update to latest Patcher ([c7b8a0d](https://github.com/MorpheApp/morphe-desktop/commit/c7b8a0de49c604bf33ba2f2f8c13b91863dc824e))
* Update to latest Patcher ([40e7444](https://github.com/MorpheApp/morphe-desktop/commit/40e744442ef43054649ddec6b27c6953d12bfa5a))
* Update to latest Patcher ([ce033f8](https://github.com/MorpheApp/morphe-desktop/commit/ce033f871761dae283237b4b616c34b695c1ce8a))
* Update to latest Patcher ([dfc1d55](https://github.com/MorpheApp/morphe-desktop/commit/dfc1d553921609b4ebd5ece420e3293c9c406cdf))


### Performance Improvements

* Use multi-threaded file cleanup ([6976ee6](https://github.com/MorpheApp/morphe-desktop/commit/6976ee6795d316b93a9a9ab3b6e4e7637b4999a2))

## [1.18.1-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1-dev.4...v1.18.1-dev.5) (2026-10-04)


### Bug Fixes

* Update to latest Patcher ([c7b8a0d](https://github.com/MorpheApp/morphe-desktop/commit/c7b8a0de49c604bf33ba2f2f8c13b91863dc824e))

## [1.18.1-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1-dev.3...v1.18.1-dev.4) (2026-10-03)


### Bug Fixes

* Update to latest Patcher ([40e7444](https://github.com/MorpheApp/morphe-desktop/commit/40e744442ef43054649ddec6b27c6953d12bfa5a))

## [1.18.1-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1-dev.2...v1.18.1-dev.3) (2026-10-03)


### Performance Improvements

* Use multi-threaded file cleanup ([6976ee6](https://github.com/MorpheApp/morphe-desktop/commit/6976ee6795d316b93a9a9ab3b6e4e7637b4999a2))

## [1.18.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.1-dev.1...v1.18.1-dev.2) (2026-10-03)


### Bug Fixes

* Update to latest Patcher ([ce033f8](https://github.com/MorpheApp/morphe-desktop/commit/ce033f871761dae283237b4b616c34b695c1ce8a))

## [1.18.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0...v1.18.1-dev.1) (2026-10-03)


### Bug Fixes

* Update to latest Patcher ([dfc1d55](https://github.com/MorpheApp/morphe-desktop/commit/dfc1d553921609b4ebd5ece420e3293c9c406cdf))

# [1.18.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0...v1.18.0) (2026-09-30)


### Bug Fixes

* Update to latest Patcher ([65211dc](https://github.com/MorpheApp/morphe-desktop/commit/65211dc601ed82cee16ec438ca2f0f7a6577bf32))
* Update to latest Patcher ([39d0b37](https://github.com/MorpheApp/morphe-desktop/commit/39d0b37fd829450c5c9296e88c42a60cee97eb75))
* Update to latest Patcher ([4c957b6](https://github.com/MorpheApp/morphe-desktop/commit/4c957b62d0935c1259a8d6830a8dad8d9ca3b885))
* Update to latest Patcher ([3e6b231](https://github.com/MorpheApp/morphe-desktop/commit/3e6b231f77856391584328520fd37513a31a27e3))
* Update to latest Patcher ([f7b53d4](https://github.com/MorpheApp/morphe-desktop/commit/f7b53d4fb653521bcc39819bc3295932e98dc689))
* Update to latest Patcher ([6f9e4da](https://github.com/MorpheApp/morphe-desktop/commit/6f9e4da026e75055551b677d3dea487f397f8a7b))


### Features

* Add support for new patch option types ([#331](https://github.com/MorpheApp/morphe-desktop/issues/331)) ([66b42df](https://github.com/MorpheApp/morphe-desktop/commit/66b42df7dd5e8927e8d9c207724fcca479ab4314))
* Migrate to Compose Navigation and port Manager screen transitions ([#337](https://github.com/MorpheApp/morphe-desktop/issues/337)) ([9ae9214](https://github.com/MorpheApp/morphe-desktop/commit/9ae921485db292411e6632931292406d0ea31dcb))
* Modernize patching progress header layout and system usage graphs ([#339](https://github.com/MorpheApp/morphe-desktop/issues/339)) ([f48969a](https://github.com/MorpheApp/morphe-desktop/commit/f48969a984f26577d8eff96d13bd3d2d15487c3a))
* Use vector `MorpheLogo` with dynamic accent tint ([#338](https://github.com/MorpheApp/morphe-desktop/issues/338)) ([33799f5](https://github.com/MorpheApp/morphe-desktop/commit/33799f504a83efb4c2fc94f30ae995c57a98a500))

# [1.18.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0-dev.5...v1.18.0-dev.6) (2026-09-30)


### Features

* Modernize patching progress header layout and system usage graphs ([#339](https://github.com/MorpheApp/morphe-desktop/issues/339)) ([f48969a](https://github.com/MorpheApp/morphe-desktop/commit/f48969a984f26577d8eff96d13bd3d2d15487c3a))

# [1.18.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0-dev.4...v1.18.0-dev.5) (2026-09-30)


### Bug Fixes

* Update to latest Patcher ([65211dc](https://github.com/MorpheApp/morphe-desktop/commit/65211dc601ed82cee16ec438ca2f0f7a6577bf32))

# [1.18.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0-dev.3...v1.18.0-dev.4) (2026-09-29)


### Bug Fixes

* Update to latest Patcher ([39d0b37](https://github.com/MorpheApp/morphe-desktop/commit/39d0b37fd829450c5c9296e88c42a60cee97eb75))

# [1.18.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0-dev.2...v1.18.0-dev.3) (2026-09-29)


### Bug Fixes

* Update to latest Patcher ([4c957b6](https://github.com/MorpheApp/morphe-desktop/commit/4c957b62d0935c1259a8d6830a8dad8d9ca3b885))

# [1.18.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.18.0-dev.1...v1.18.0-dev.2) (2026-09-29)


### Features

* Use vector `MorpheLogo` with dynamic accent tint ([#338](https://github.com/MorpheApp/morphe-desktop/issues/338)) ([33799f5](https://github.com/MorpheApp/morphe-desktop/commit/33799f504a83efb4c2fc94f30ae995c57a98a500))

# [1.18.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.1-dev.3...v1.18.0-dev.1) (2026-09-29)


### Features

* Add support for new patch option types ([#331](https://github.com/MorpheApp/morphe-desktop/issues/331)) ([66b42df](https://github.com/MorpheApp/morphe-desktop/commit/66b42df7dd5e8927e8d9c207724fcca479ab4314))
* Migrate to Compose Navigation and port Manager screen transitions ([#337](https://github.com/MorpheApp/morphe-desktop/issues/337)) ([9ae9214](https://github.com/MorpheApp/morphe-desktop/commit/9ae921485db292411e6632931292406d0ea31dcb))

## [1.17.1-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.1-dev.2...v1.17.1-dev.3) (2026-09-28)


### Bug Fixes

* Update to latest Patcher ([3e6b231](https://github.com/MorpheApp/morphe-desktop/commit/3e6b231f77856391584328520fd37513a31a27e3))

## [1.17.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.1-dev.1...v1.17.1-dev.2) (2026-09-25)


### Bug Fixes

* Update to latest Patcher ([f7b53d4](https://github.com/MorpheApp/morphe-desktop/commit/f7b53d4fb653521bcc39819bc3295932e98dc689))

## [1.17.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0...v1.17.1-dev.1) (2026-09-24)


### Bug Fixes

* Update to latest Patcher ([6f9e4da](https://github.com/MorpheApp/morphe-desktop/commit/6f9e4da026e75055551b677d3dea487f397f8a7b))

# [1.17.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.16.0...v1.17.0) (2026-09-24)


### Bug Fixes

* Decouple UI localization from console logging and exceptions ([#318](https://github.com/MorpheApp/morphe-desktop/issues/318)) ([5ff50ee](https://github.com/MorpheApp/morphe-desktop/commit/5ff50eed110e0df7be8af660e22a8bd73a47a068))
* GUI improvements ([#319](https://github.com/MorpheApp/morphe-desktop/issues/319)) ([ee78d88](https://github.com/MorpheApp/morphe-desktop/commit/ee78d88aa281b074bca34005c0ce0883c6323bce))
* Strip escaped apostrophes from Crowdin translations ([#320](https://github.com/MorpheApp/morphe-desktop/issues/320)) ([ffffe57](https://github.com/MorpheApp/morphe-desktop/commit/ffffe575b2f90db9f8b500bb6fd50d736b5991d2))
* Trigger background completion effect on Expert Mode ([#323](https://github.com/MorpheApp/morphe-desktop/issues/323)) ([3f06f3e](https://github.com/MorpheApp/morphe-desktop/commit/3f06f3e7605985585ce3ac8d9e626a24c9e64607))
* Update to latest Patcher ([b63abb5](https://github.com/MorpheApp/morphe-desktop/commit/b63abb5c6c6f15b3ac9424461850457af0cd4014))
* Update to latest Patcher ([1f3c796](https://github.com/MorpheApp/morphe-desktop/commit/1f3c7962ccc832579042c942c945c1a2dd02282b))
* Update to latest Patcher ([6cc9b28](https://github.com/MorpheApp/morphe-desktop/commit/6cc9b28295d1b7cd65fd77271bb709e030cf28d2))


### Features

* Add Crowdin support ([#273](https://github.com/MorpheApp/morphe-desktop/issues/273)) ([b5b0243](https://github.com/MorpheApp/morphe-desktop/commit/b5b0243104620450da0097f8d0b7affa54f0afde))
* Add GitHub Pull Request patch sources and PAT configuration ([#322](https://github.com/MorpheApp/morphe-desktop/issues/322)) ([47a70db](https://github.com/MorpheApp/morphe-desktop/commit/47a70db674325eba0bf7dac3c605da54596220fe))
* Modernize patch selection layout and add category grouping ([#315](https://github.com/MorpheApp/morphe-desktop/issues/315)) ([1c60dc0](https://github.com/MorpheApp/morphe-desktop/commit/1c60dc014766adc879e6692d9d3d30a512243df6))

# [1.17.0-dev.9](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.8...v1.17.0-dev.9) (2026-09-23)


### Bug Fixes

* Update to latest Patcher ([b63abb5](https://github.com/MorpheApp/morphe-desktop/commit/b63abb5c6c6f15b3ac9424461850457af0cd4014))

# [1.17.0-dev.8](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.7...v1.17.0-dev.8) (2026-09-22)


### Features

* Add GitHub Pull Request patch sources and PAT configuration ([#322](https://github.com/MorpheApp/morphe-desktop/issues/322)) ([47a70db](https://github.com/MorpheApp/morphe-desktop/commit/47a70db674325eba0bf7dac3c605da54596220fe))

# [1.17.0-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.6...v1.17.0-dev.7) (2026-09-21)


### Bug Fixes

* Trigger background completion effect on Expert Mode ([#323](https://github.com/MorpheApp/morphe-desktop/issues/323)) ([3f06f3e](https://github.com/MorpheApp/morphe-desktop/commit/3f06f3e7605985585ce3ac8d9e626a24c9e64607))

# [1.17.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.5...v1.17.0-dev.6) (2026-09-20)


### Bug Fixes

* GUI improvements ([#319](https://github.com/MorpheApp/morphe-desktop/issues/319)) ([ee78d88](https://github.com/MorpheApp/morphe-desktop/commit/ee78d88aa281b074bca34005c0ce0883c6323bce))

# [1.17.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.4...v1.17.0-dev.5) (2026-09-20)


### Bug Fixes

* Update to latest Patcher ([1f3c796](https://github.com/MorpheApp/morphe-desktop/commit/1f3c7962ccc832579042c942c945c1a2dd02282b))

# [1.17.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.3...v1.17.0-dev.4) (2026-09-20)


### Bug Fixes

* Strip escaped apostrophes from Crowdin translations ([#320](https://github.com/MorpheApp/morphe-desktop/issues/320)) ([ffffe57](https://github.com/MorpheApp/morphe-desktop/commit/ffffe575b2f90db9f8b500bb6fd50d736b5991d2))

# [1.17.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.2...v1.17.0-dev.3) (2026-09-20)


### Bug Fixes

* Decouple UI localization from console logging and exceptions ([#318](https://github.com/MorpheApp/morphe-desktop/issues/318)) ([5ff50ee](https://github.com/MorpheApp/morphe-desktop/commit/5ff50eed110e0df7be8af660e22a8bd73a47a068))

# [1.17.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.17.0-dev.1...v1.17.0-dev.2) (2026-09-18)


### Features

* Add Crowdin support ([#273](https://github.com/MorpheApp/morphe-desktop/issues/273)) ([b5b0243](https://github.com/MorpheApp/morphe-desktop/commit/b5b0243104620450da0097f8d0b7affa54f0afde))

# [1.17.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.16.1-dev.1...v1.17.0-dev.1) (2026-09-17)


### Features

* Modernize patch selection layout and add category grouping ([#315](https://github.com/MorpheApp/morphe-desktop/issues/315)) ([1c60dc0](https://github.com/MorpheApp/morphe-desktop/commit/1c60dc014766adc879e6692d9d3d30a512243df6))

## [1.16.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.16.0...v1.16.1-dev.1) (2026-09-17)


### Bug Fixes

* Update to latest Patcher ([6cc9b28](https://github.com/MorpheApp/morphe-desktop/commit/6cc9b28295d1b7cd65fd77271bb709e030cf28d2))

# [1.16.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1...v1.16.0) (2026-09-14)


### Bug Fixes

* Resolve `Boolean/String` type mismatch when applying patch options from GUI ([#308](https://github.com/MorpheApp/morphe-desktop/issues/308)) ([c7c4a11](https://github.com/MorpheApp/morphe-desktop/commit/c7c4a110c285fe445b859effc6da98f92aa3a441))
* Update to latest Patcher ([89e3868](https://github.com/MorpheApp/morphe-desktop/commit/89e3868d941651c6cd4a528a048cde7a454ca3fa))
* Update to latest Patcher ([4f878dd](https://github.com/MorpheApp/morphe-desktop/commit/4f878dd3ff474551b11299b56ab0104e260f0c19))


### Features

* Prerelease aware updates + Changelog scoped badges + Overhauled "Your Apps" sheet + UI fixes ([#272](https://github.com/MorpheApp/morphe-desktop/issues/272)) ([5cdf1a0](https://github.com/MorpheApp/morphe-desktop/commit/5cdf1a00e6119afcf27ad8393c2b33873c5cd917)), closes [#259](https://github.com/MorpheApp/morphe-desktop/issues/259)

# [1.16.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.2-dev.3...v1.16.0-dev.1) (2026-09-14)


### Features

* Prerelease aware updates + Changelog scoped badges + Overhauled "Your Apps" sheet + UI fixes ([#272](https://github.com/MorpheApp/morphe-desktop/issues/272)) ([5cdf1a0](https://github.com/MorpheApp/morphe-desktop/commit/5cdf1a00e6119afcf27ad8393c2b33873c5cd917)), closes [#259](https://github.com/MorpheApp/morphe-desktop/issues/259)

## [1.15.2-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.2-dev.2...v1.15.2-dev.3) (2026-09-13)


### Bug Fixes

* Resolve `Boolean/String` type mismatch when applying patch options from GUI ([#308](https://github.com/MorpheApp/morphe-desktop/issues/308)) ([c7c4a11](https://github.com/MorpheApp/morphe-desktop/commit/c7c4a110c285fe445b859effc6da98f92aa3a441))

## [1.15.2-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.2-dev.1...v1.15.2-dev.2) (2026-09-12)


### Bug Fixes

* Update to latest Patcher ([89e3868](https://github.com/MorpheApp/morphe-desktop/commit/89e3868d941651c6cd4a528a048cde7a454ca3fa))

## [1.15.2-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1...v1.15.2-dev.1) (2026-09-11)


### Bug Fixes

* Update to latest Patcher ([4f878dd](https://github.com/MorpheApp/morphe-desktop/commit/4f878dd3ff474551b11299b56ab0104e260f0c19))

## [1.15.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0...v1.15.1) (2026-09-10)


### Bug Fixes

* Harden `IoUsageSampler` against corrupted Windows performance counters ([#298](https://github.com/MorpheApp/morphe-desktop/issues/298)) ([ea1380d](https://github.com/MorpheApp/morphe-desktop/commit/ea1380d28040166950397657dda01368d812eff8))
* Resolve `IoUsageSampler` NPE regression ([#297](https://github.com/MorpheApp/morphe-desktop/issues/297)) ([082849c](https://github.com/MorpheApp/morphe-desktop/commit/082849c99e8523b02f92286125f77344566e89ea))
* Trigger background completion effect when patching finishes ([#295](https://github.com/MorpheApp/morphe-desktop/issues/295)) ([f45091d](https://github.com/MorpheApp/morphe-desktop/commit/f45091d3bde63eab38a0d02e7fe5e73ec22aee8a))
* Update to latest Patcher ([9083e8a](https://github.com/MorpheApp/morphe-desktop/commit/9083e8a2ff1a3de963508a88070847b472608c17))
* Update to latest Patcher ([c99fa98](https://github.com/MorpheApp/morphe-desktop/commit/c99fa98616690583db6d806bfb82a774109b8e93))
* Update to latest Patcher ([c973dc7](https://github.com/MorpheApp/morphe-desktop/commit/c973dc7b3cd243cfb4188668e764d41a7d6dfd76))
* Update to latest Patcher ([b152ebb](https://github.com/MorpheApp/morphe-desktop/commit/b152ebb3a370c883d410cec18493d222846d11f3))

## [1.15.1-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.6...v1.15.1-dev.7) (2026-09-10)


### Bug Fixes

* Update to latest Patcher ([9083e8a](https://github.com/MorpheApp/morphe-desktop/commit/9083e8a2ff1a3de963508a88070847b472608c17))

## [1.15.1-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.5...v1.15.1-dev.6) (2026-09-09)


### Bug Fixes

* Update to latest Patcher ([c99fa98](https://github.com/MorpheApp/morphe-desktop/commit/c99fa98616690583db6d806bfb82a774109b8e93))

## [1.15.1-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.4...v1.15.1-dev.5) (2026-09-09)


### Bug Fixes

* Harden `IoUsageSampler` against corrupted Windows performance counters ([#298](https://github.com/MorpheApp/morphe-desktop/issues/298)) ([ea1380d](https://github.com/MorpheApp/morphe-desktop/commit/ea1380d28040166950397657dda01368d812eff8))

## [1.15.1-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.3...v1.15.1-dev.4) (2026-09-06)


### Bug Fixes

* Resolve `IoUsageSampler` NPE regression ([#297](https://github.com/MorpheApp/morphe-desktop/issues/297)) ([082849c](https://github.com/MorpheApp/morphe-desktop/commit/082849c99e8523b02f92286125f77344566e89ea))

## [1.15.1-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.2...v1.15.1-dev.3) (2026-09-06)


### Bug Fixes

* Trigger background completion effect when patching finishes ([#295](https://github.com/MorpheApp/morphe-desktop/issues/295)) ([f45091d](https://github.com/MorpheApp/morphe-desktop/commit/f45091d3bde63eab38a0d02e7fe5e73ec22aee8a))

## [1.15.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.1-dev.1...v1.15.1-dev.2) (2026-09-05)


### Bug Fixes

* Update to latest Patcher ([c973dc7](https://github.com/MorpheApp/morphe-desktop/commit/c973dc7b3cd243cfb4188668e764d41a7d6dfd76))

## [1.15.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0...v1.15.1-dev.1) (2026-09-04)


### Bug Fixes

* Update to latest Patcher ([b152ebb](https://github.com/MorpheApp/morphe-desktop/commit/b152ebb3a370c883d410cec18493d222846d11f3))

# [1.15.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.14.0...v1.15.0) (2026-09-03)


### Bug Fixes

* Prevent NPE crash in `IoUsageSampler` on Windows ([#284](https://github.com/MorpheApp/morphe-desktop/issues/284)) ([539d96f](https://github.com/MorpheApp/morphe-desktop/commit/539d96f07722ec9b7fde28659b3c2c436ba146b2))
* Recognize repository URLs passed to `--patches` on Windows ([#266](https://github.com/MorpheApp/morphe-desktop/issues/266)) ([5ed40a2](https://github.com/MorpheApp/morphe-desktop/commit/5ed40a2ee3895c4763d239aaea44b7cab97bf63e))
* Update to latest Patcher ([d5610fc](https://github.com/MorpheApp/morphe-desktop/commit/d5610fca795cd6adbc39c773cb98bdd3553d06f6))
* Update to latest Patcher ([b371aad](https://github.com/MorpheApp/morphe-desktop/commit/b371aad658d7d9f4bd4f23ad58405aa0f236e494))
* Update to latest Patcher ([3b696e5](https://github.com/MorpheApp/morphe-desktop/commit/3b696e572d59d1b5416cda75404916fa7e02e9aa))
* Update to latest Patcher ([f4870a5](https://github.com/MorpheApp/morphe-desktop/commit/f4870a5b7b0f39249ca673c0d509c0988ed87175))


### Features

* Port Manager typography and overhaul UI to Material 3 ([#259](https://github.com/MorpheApp/morphe-desktop/issues/259)) ([b4f994b](https://github.com/MorpheApp/morphe-desktop/commit/b4f994bd5b1e7a060f800c05a09be4d097f064bb)), closes [#190](https://github.com/MorpheApp/morphe-desktop/issues/190)
* Port Matrix animated background from Manager ([#285](https://github.com/MorpheApp/morphe-desktop/issues/285)) ([1aa42c2](https://github.com/MorpheApp/morphe-desktop/commit/1aa42c26f48fe49b6529057d60d906898a302885))

# [1.15.0-dev.8](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.7...v1.15.0-dev.8) (2026-09-02)


### Bug Fixes

* Update to latest Patcher ([d5610fc](https://github.com/MorpheApp/morphe-desktop/commit/d5610fca795cd6adbc39c773cb98bdd3553d06f6))

# [1.15.0-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.6...v1.15.0-dev.7) (2026-09-02)


### Features

* Port Matrix animated background from Manager ([#285](https://github.com/MorpheApp/morphe-desktop/issues/285)) ([1aa42c2](https://github.com/MorpheApp/morphe-desktop/commit/1aa42c26f48fe49b6529057d60d906898a302885))

# [1.15.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.5...v1.15.0-dev.6) (2026-09-01)


### Bug Fixes

* Update to latest Patcher ([b371aad](https://github.com/MorpheApp/morphe-desktop/commit/b371aad658d7d9f4bd4f23ad58405aa0f236e494))

# [1.15.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.4...v1.15.0-dev.5) (2026-09-01)


### Bug Fixes

* Prevent NPE crash in `IoUsageSampler` on Windows ([#284](https://github.com/MorpheApp/morphe-desktop/issues/284)) ([539d96f](https://github.com/MorpheApp/morphe-desktop/commit/539d96f07722ec9b7fde28659b3c2c436ba146b2))

# [1.15.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.3...v1.15.0-dev.4) (2026-08-29)


### Bug Fixes

* Update to latest Patcher ([3b696e5](https://github.com/MorpheApp/morphe-desktop/commit/3b696e572d59d1b5416cda75404916fa7e02e9aa))

# [1.15.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.2...v1.15.0-dev.3) (2026-08-29)


### Bug Fixes

* Update to latest Patcher ([f4870a5](https://github.com/MorpheApp/morphe-desktop/commit/f4870a5b7b0f39249ca673c0d509c0988ed87175))

# [1.15.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.15.0-dev.1...v1.15.0-dev.2) (2026-08-26)


### Bug Fixes

* Recognize repository URLs passed to `--patches` on Windows ([#266](https://github.com/MorpheApp/morphe-desktop/issues/266)) ([5ed40a2](https://github.com/MorpheApp/morphe-desktop/commit/5ed40a2ee3895c4763d239aaea44b7cab97bf63e))

# [1.15.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.14.0...v1.15.0-dev.1) (2026-08-26)


### Features

* Port Manager typography and overhaul UI to Material 3 ([#259](https://github.com/MorpheApp/morphe-desktop/issues/259)) ([b4f994b](https://github.com/MorpheApp/morphe-desktop/commit/b4f994bd5b1e7a060f800c05a09be4d097f064bb)), closes [#190](https://github.com/MorpheApp/morphe-desktop/issues/190)

# [1.14.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.2...v1.14.0) (2026-08-25)


### Bug Fixes

* Update to latest Patcher ([491535c](https://github.com/MorpheApp/morphe-desktop/commit/491535c40d130a216a49f4a89262b0f94dd46616))
* Update to latest Patcher ([b1bfa5c](https://github.com/MorpheApp/morphe-desktop/commit/b1bfa5ce690837154c5d81be5dd1bb033b19e971))


### Features

* Add patch context `fileWorkspace` ([#264](https://github.com/MorpheApp/morphe-desktop/issues/264)) ([1766a64](https://github.com/MorpheApp/morphe-desktop/commit/1766a640620304f85474798f8db32693115b617a))
* Show version codes in `list-versions` and `list-patches` ([#262](https://github.com/MorpheApp/morphe-desktop/issues/262)) ([f19352a](https://github.com/MorpheApp/morphe-desktop/commit/f19352a982ae6287b99085835cc1772e36cee164))

# [1.14.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.14.0-dev.2...v1.14.0-dev.3) (2026-08-25)


### Features

* Add patch context `fileWorkspace` ([#264](https://github.com/MorpheApp/morphe-desktop/issues/264)) ([1766a64](https://github.com/MorpheApp/morphe-desktop/commit/1766a640620304f85474798f8db32693115b617a))

# [1.14.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.14.0-dev.1...v1.14.0-dev.2) (2026-08-24)


### Bug Fixes

* Update to latest Patcher ([491535c](https://github.com/MorpheApp/morphe-desktop/commit/491535c40d130a216a49f4a89262b0f94dd46616))

# [1.14.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.3-dev.1...v1.14.0-dev.1) (2026-08-24)


### Features

* Show version codes in `list-versions` and `list-patches` ([#262](https://github.com/MorpheApp/morphe-desktop/issues/262)) ([f19352a](https://github.com/MorpheApp/morphe-desktop/commit/f19352a982ae6287b99085835cc1772e36cee164))

## [1.13.3-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.2...v1.13.3-dev.1) (2026-08-23)


### Bug Fixes

* Update to latest Patcher ([b1bfa5c](https://github.com/MorpheApp/morphe-desktop/commit/b1bfa5ce690837154c5d81be5dd1bb033b19e971))

## [1.13.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.1...v1.13.2) (2026-08-22)


### Bug Fixes

* Update to latest Patcher ([fa1aa30](https://github.com/MorpheApp/morphe-desktop/commit/fa1aa308c35fe752810b8123d1a0e2b917d1cf11))

## [1.13.2-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.1...v1.13.2-dev.1) (2026-08-21)


### Bug Fixes

* Update to latest Patcher ([fa1aa30](https://github.com/MorpheApp/morphe-desktop/commit/fa1aa308c35fe752810b8123d1a0e2b917d1cf11))

## [1.13.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0...v1.13.1) (2026-08-18)


### Bug Fixes

* Preserve manifest attributes in minimized jar ([#255](https://github.com/MorpheApp/morphe-desktop/issues/255)) ([e5684d9](https://github.com/MorpheApp/morphe-desktop/commit/e5684d99abf36b0b651708b81919ac2b0571b31c))
* Update patcher dependency ([7ba5e1c](https://github.com/MorpheApp/morphe-desktop/commit/7ba5e1ca6fbda3e0a78cca978bff0c464bdd6256))

## [1.13.1-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.1-dev.1...v1.13.1-dev.2) (2026-08-18)


### Bug Fixes

* Update patcher dependency ([7ba5e1c](https://github.com/MorpheApp/morphe-desktop/commit/7ba5e1ca6fbda3e0a78cca978bff0c464bdd6256))

## [1.13.1-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0...v1.13.1-dev.1) (2026-08-07)


### Bug Fixes

* Preserve manifest attributes in minimized jar ([#255](https://github.com/MorpheApp/morphe-desktop/issues/255)) ([e5684d9](https://github.com/MorpheApp/morphe-desktop/commit/e5684d99abf36b0b651708b81919ac2b0571b31c))

# [1.13.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.12.0...v1.13.0) (2026-08-06)


### Bug Fixes

* Add Enable-Native-Access attribute to jar manifest ([#249](https://github.com/MorpheApp/morphe-desktop/issues/249)) ([d70a4c2](https://github.com/MorpheApp/morphe-desktop/commit/d70a4c2d0de96088c0cb9c7d3a2d341c78e8247a))
* Added progress bar to first time GUI download + Switched from materials icon to materials symbol + Cleaned up home screen code ([#234](https://github.com/MorpheApp/morphe-desktop/issues/234)) ([39e948e](https://github.com/MorpheApp/morphe-desktop/commit/39e948e750814707ac2a378f0c40f3751e373520))
* Clean up obsolete GUI dependencies ([#233](https://github.com/MorpheApp/morphe-desktop/issues/233)) ([0d6816c](https://github.com/MorpheApp/morphe-desktop/commit/0d6816c6a031afd20a225444776fbc075118aa3b))
* move both HTTP clients to OkHttp for parity with manager ([#254](https://github.com/MorpheApp/morphe-desktop/issues/254)) ([e8379be](https://github.com/MorpheApp/morphe-desktop/commit/e8379beee35350ad261282118d76ecb9201f2c9a))
* Resilient patch bundle loading + quieter ADB logging + unique version output naming ([#224](https://github.com/MorpheApp/morphe-desktop/issues/224)) ([8cb5250](https://github.com/MorpheApp/morphe-desktop/commit/8cb5250ed1562b9882cef47497b7edd4c0f64d2d))
* resolve deprecation warnings and fix `list-versions` accuracy ([#225](https://github.com/MorpheApp/morphe-desktop/issues/225)) ([9b79d69](https://github.com/MorpheApp/morphe-desktop/commit/9b79d69895f89760e465b63d0b9d9d23c8ba738f))


### Features

* Add ProGuard jar shrinking ([#227](https://github.com/MorpheApp/morphe-desktop/issues/227)) ([0e6ae05](https://github.com/MorpheApp/morphe-desktop/commit/0e6ae05523126132449488e80c5f7fcf920948fb))
* developer mode +  configurable data directory ([#220](https://github.com/MorpheApp/morphe-desktop/issues/220)) ([a1ba3a2](https://github.com/MorpheApp/morphe-desktop/commit/a1ba3a2f7e4d2793c0371fc77df2241bc8c828da))
* dynamically download GUI dependencies to reduce jar size ([#232](https://github.com/MorpheApp/morphe-desktop/issues/232)) ([d74a3c2](https://github.com/MorpheApp/morphe-desktop/commit/d74a3c2eec569c620d98d3c1a28693a03f5c76f8))

# [1.13.0-dev.9](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.8...v1.13.0-dev.9) (2026-08-05)


### Bug Fixes

* move both HTTP clients to OkHttp for parity with manager ([#254](https://github.com/MorpheApp/morphe-desktop/issues/254)) ([e8379be](https://github.com/MorpheApp/morphe-desktop/commit/e8379beee35350ad261282118d76ecb9201f2c9a))

# [1.13.0-dev.8](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.7...v1.13.0-dev.8) (2026-08-04)


### Bug Fixes

* Added progress bar to first time GUI download + Switched from materials icon to materials symbol + Cleaned up home screen code ([#234](https://github.com/MorpheApp/morphe-desktop/issues/234)) ([39e948e](https://github.com/MorpheApp/morphe-desktop/commit/39e948e750814707ac2a378f0c40f3751e373520))

# [1.13.0-dev.7](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.6...v1.13.0-dev.7) (2026-08-02)


### Bug Fixes

* Resilient patch bundle loading + quieter ADB logging + unique version output naming ([#224](https://github.com/MorpheApp/morphe-desktop/issues/224)) ([8cb5250](https://github.com/MorpheApp/morphe-desktop/commit/8cb5250ed1562b9882cef47497b7edd4c0f64d2d))

# [1.13.0-dev.6](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.5...v1.13.0-dev.6) (2026-08-02)


### Features

* developer mode +  configurable data directory ([#220](https://github.com/MorpheApp/morphe-desktop/issues/220)) ([a1ba3a2](https://github.com/MorpheApp/morphe-desktop/commit/a1ba3a2f7e4d2793c0371fc77df2241bc8c828da))

# [1.13.0-dev.5](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.4...v1.13.0-dev.5) (2026-08-02)


### Bug Fixes

* Add Enable-Native-Access attribute to jar manifest ([#249](https://github.com/MorpheApp/morphe-desktop/issues/249)) ([d70a4c2](https://github.com/MorpheApp/morphe-desktop/commit/d70a4c2d0de96088c0cb9c7d3a2d341c78e8247a))

# [1.13.0-dev.4](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.3...v1.13.0-dev.4) (2026-07-29)


### Bug Fixes

* Clean up obsolete GUI dependencies ([#233](https://github.com/MorpheApp/morphe-desktop/issues/233)) ([0d6816c](https://github.com/MorpheApp/morphe-desktop/commit/0d6816c6a031afd20a225444776fbc075118aa3b))

# [1.13.0-dev.3](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.2...v1.13.0-dev.3) (2026-07-29)


### Features

* dynamically download GUI dependencies to reduce jar size ([#232](https://github.com/MorpheApp/morphe-desktop/issues/232)) ([d74a3c2](https://github.com/MorpheApp/morphe-desktop/commit/d74a3c2eec569c620d98d3c1a28693a03f5c76f8))

# [1.13.0-dev.2](https://github.com/MorpheApp/morphe-desktop/compare/v1.13.0-dev.1...v1.13.0-dev.2) (2026-07-29)


### Bug Fixes

* resolve deprecation warnings and fix `list-versions` accuracy ([#225](https://github.com/MorpheApp/morphe-desktop/issues/225)) ([9b79d69](https://github.com/MorpheApp/morphe-desktop/commit/9b79d69895f89760e465b63d0b9d9d23c8ba738f))

# [1.13.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.12.0...v1.13.0-dev.1) (2026-07-27)


### Features

* Add ProGuard jar shrinking ([#227](https://github.com/MorpheApp/morphe-desktop/issues/227)) ([0e6ae05](https://github.com/MorpheApp/morphe-desktop/commit/0e6ae05523126132449488e80c5f7fcf920948fb))

# [1.12.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.11.0...v1.12.0) (2026-07-23)


### Features

* Add icon studio ([#211](https://github.com/MorpheApp/morphe-desktop/issues/211)) ([16e5cb3](https://github.com/MorpheApp/morphe-desktop/commit/16e5cb397e31b663a8f184f028e6c7cb7b57c580))

# [1.12.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.11.0...v1.12.0-dev.1) (2026-07-18)


### Features

* Add icon studio ([#211](https://github.com/MorpheApp/morphe-desktop/issues/211)) ([16e5cb3](https://github.com/MorpheApp/morphe-desktop/commit/16e5cb397e31b663a8f184f028e6c7cb7b57c580))

# [1.11.0](https://github.com/MorpheApp/morphe-desktop/compare/v1.10.0...v1.11.0) (2026-07-14)


### Features

* Rename project to "Morphe Desktop" ([#181](https://github.com/MorpheApp/morphe-desktop/issues/181)) ([66a6de7](https://github.com/MorpheApp/morphe-desktop/commit/66a6de7bb2d3cbc27c32de16b0ec138aaacc960e))

# [1.11.0-dev.1](https://github.com/MorpheApp/morphe-desktop/compare/v1.10.0...v1.11.0-dev.1) (2026-07-14)


### Features

* Rename project to "Morphe Desktop" ([#181](https://github.com/MorpheApp/morphe-desktop/issues/181)) ([66a6de7](https://github.com/MorpheApp/morphe-desktop/commit/66a6de7bb2d3cbc27c32de16b0ec138aaacc960e))

# [1.10.0](https://github.com/MorpheApp/morphe-cli/compare/v1.9.1...v1.10.0) (2026-07-14)


### Bug Fixes

* Allow patches with empty targets to apply automatically ([#207](https://github.com/MorpheApp/morphe-cli/issues/207)) ([5a07bf7](https://github.com/MorpheApp/morphe-cli/commit/5a07bf7d6fe34d42e2dd1b95e601386e6e214f83))
* CLI --purge command does not cleanup temp APK ([#169](https://github.com/MorpheApp/morphe-cli/issues/169)) ([6163e9c](https://github.com/MorpheApp/morphe-cli/commit/6163e9c29070e5013274792437d05f8ed2c20853))
* fix patch repo rate limiting by switching to raw links + stream downloads to disk ([#214](https://github.com/MorpheApp/morphe-cli/issues/214)) ([e21646c](https://github.com/MorpheApp/morphe-cli/commit/e21646cb4e184ca8a5efb9ecc3ea2b280f2a1cc7))
* Handle GUI patching xapk / apks, add distinct patch-source channel colors, improve patch loading errors ([#180](https://github.com/MorpheApp/morphe-cli/issues/180)) ([d8245f0](https://github.com/MorpheApp/morphe-cli/commit/d8245f081b507cac74b06e16120e4271ce0e1f96))
* Update to latest patcher ([2c89128](https://github.com/MorpheApp/morphe-cli/commit/2c891284460762e15115f21c83036ac544549372))
* use latest patcher ([d7e9b62](https://github.com/MorpheApp/morphe-cli/commit/d7e9b625ae0571f2bafa082a3716138a2d7e2e8e))


### Features

* "your apps" section + settings and tools split + re-orderable patch sources + block play store updates for patched apps ([#176](https://github.com/MorpheApp/morphe-cli/issues/176)) ([d865abd](https://github.com/MorpheApp/morphe-cli/commit/d865abdbbe2258cf24476add02a361b05f3fdf7e))
* Add `--include-experimental` flag to `list-patches` and `list-versions` ([#189](https://github.com/MorpheApp/morphe-cli/issues/189)) ([8ef916c](https://github.com/MorpheApp/morphe-cli/commit/8ef916cdaab28e51c244906341a32d9434126ccf))
* Array GUI patches alphabetically, improve error logging, use separate class loader for multiple patch bundles ([#187](https://github.com/MorpheApp/morphe-cli/issues/187)) ([755909c](https://github.com/MorpheApp/morphe-cli/commit/755909ca2ab8735ffe99b3ad200a80316e6ec0c9))
* cli ignores unknown keys (fix) + unify CLI/GUI patch cache + add clear-cache + make purge opt-out ([#192](https://github.com/MorpheApp/morphe-cli/issues/192)) ([70d16f0](https://github.com/MorpheApp/morphe-cli/commit/70d16f0e105f6362ee45e5e600c9ded01ab6c09e))
* Patch sources follows latest (stable/dev) instead of to last used version ([#185](https://github.com/MorpheApp/morphe-cli/issues/185)) ([5d34993](https://github.com/MorpheApp/morphe-cli/commit/5d349931b283f62f617e7a1ceb10009cf2639a8e))
* route links through patched app + uninstall from "Your Apps" section's cards ([#179](https://github.com/MorpheApp/morphe-cli/issues/179)) ([1626ce5](https://github.com/MorpheApp/morphe-cli/commit/1626ce5ffe3300de2299443ed9b7587ebd1cdcb6))

# [1.10.0-dev.11](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.10...v1.10.0-dev.11) (2026-07-13)


### Bug Fixes

* fix patch repo rate limiting by switching to raw links + stream downloads to disk ([#214](https://github.com/MorpheApp/morphe-cli/issues/214)) ([e21646c](https://github.com/MorpheApp/morphe-cli/commit/e21646cb4e184ca8a5efb9ecc3ea2b280f2a1cc7))

# [1.10.0-dev.10](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.9...v1.10.0-dev.10) (2026-07-09)


### Bug Fixes

* use latest patcher ([d7e9b62](https://github.com/MorpheApp/morphe-cli/commit/d7e9b625ae0571f2bafa082a3716138a2d7e2e8e))

# [1.10.0-dev.9](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.8...v1.10.0-dev.9) (2026-07-02)


### Features

* cli ignores unknown keys (fix) + unify CLI/GUI patch cache + add clear-cache + make purge opt-out ([#192](https://github.com/MorpheApp/morphe-cli/issues/192)) ([70d16f0](https://github.com/MorpheApp/morphe-cli/commit/70d16f0e105f6362ee45e5e600c9ded01ab6c09e))

# [1.10.0-dev.8](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.7...v1.10.0-dev.8) (2026-07-02)


### Bug Fixes

* Allow patches with empty targets to apply automatically ([#207](https://github.com/MorpheApp/morphe-cli/issues/207)) ([5a07bf7](https://github.com/MorpheApp/morphe-cli/commit/5a07bf7d6fe34d42e2dd1b95e601386e6e214f83))

# [1.10.0-dev.7](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.6...v1.10.0-dev.7) (2026-06-29)


### Features

* Add `--include-experimental` flag to `list-patches` and `list-versions` ([#189](https://github.com/MorpheApp/morphe-cli/issues/189)) ([8ef916c](https://github.com/MorpheApp/morphe-cli/commit/8ef916cdaab28e51c244906341a32d9434126ccf))

# [1.10.0-dev.6](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.5...v1.10.0-dev.6) (2026-06-29)


### Bug Fixes

* Update to latest patcher ([2c89128](https://github.com/MorpheApp/morphe-cli/commit/2c891284460762e15115f21c83036ac544549372))

# [1.10.0-dev.5](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.4...v1.10.0-dev.5) (2026-06-28)


### Features

* Patch sources follows latest (stable/dev) instead of to last used version ([#185](https://github.com/MorpheApp/morphe-cli/issues/185)) ([5d34993](https://github.com/MorpheApp/morphe-cli/commit/5d349931b283f62f617e7a1ceb10009cf2639a8e))

# [1.10.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.3...v1.10.0-dev.4) (2026-06-27)


### Features

* Array GUI patches alphabetically, improve error logging, use separate class loader for multiple patch bundles ([#187](https://github.com/MorpheApp/morphe-cli/issues/187)) ([755909c](https://github.com/MorpheApp/morphe-cli/commit/755909ca2ab8735ffe99b3ad200a80316e6ec0c9))

# [1.10.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.2...v1.10.0-dev.3) (2026-06-23)


### Bug Fixes

* Handle GUI patching xapk / apks, add distinct patch-source channel colors, improve patch loading errors ([#180](https://github.com/MorpheApp/morphe-cli/issues/180)) ([d8245f0](https://github.com/MorpheApp/morphe-cli/commit/d8245f081b507cac74b06e16120e4271ce0e1f96))

# [1.10.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.10.0-dev.1...v1.10.0-dev.2) (2026-06-23)


### Features

* route links through patched app + uninstall from "Your Apps" section's cards ([#179](https://github.com/MorpheApp/morphe-cli/issues/179)) ([1626ce5](https://github.com/MorpheApp/morphe-cli/commit/1626ce5ffe3300de2299443ed9b7587ebd1cdcb6))

# [1.10.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.9.2-dev.1...v1.10.0-dev.1) (2026-06-15)


### Features

* "your apps" section + settings and tools split + re-orderable patch sources + block play store updates for patched apps ([#176](https://github.com/MorpheApp/morphe-cli/issues/176)) ([d865abd](https://github.com/MorpheApp/morphe-cli/commit/d865abdbbe2258cf24476add02a361b05f3fdf7e))

## [1.9.2-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.9.1...v1.9.2-dev.1) (2026-06-15)


### Bug Fixes

* CLI --purge command does not cleanup temp APK ([#169](https://github.com/MorpheApp/morphe-cli/issues/169)) ([6163e9c](https://github.com/MorpheApp/morphe-cli/commit/6163e9c29070e5013274792437d05f8ed2c20853))

## [1.9.1](https://github.com/MorpheApp/morphe-cli/compare/v1.9.0...v1.9.1) (2026-06-08)


### Bug Fixes

* signing improvements ([#160](https://github.com/MorpheApp/morphe-cli/issues/160)) ([166f940](https://github.com/MorpheApp/morphe-cli/commit/166f9409b1cbe00af7663545c41548ead2c189c5))
* Update dependencies ([83d3969](https://github.com/MorpheApp/morphe-cli/commit/83d39692541ca81b7bb555dfd60a001fbb97b3f1))
* Update to latest ARSCLib ([f62a179](https://github.com/MorpheApp/morphe-cli/commit/f62a1793601fcfc489f54c558265115530ab6b8d))

## [1.9.1-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.9.1-dev.2...v1.9.1-dev.3) (2026-06-02)


### Bug Fixes

* signing improvements ([#160](https://github.com/MorpheApp/morphe-cli/issues/160)) ([166f940](https://github.com/MorpheApp/morphe-cli/commit/166f9409b1cbe00af7663545c41548ead2c189c5))

## [1.9.1-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.9.1-dev.1...v1.9.1-dev.2) (2026-05-31)


### Bug Fixes

* Update dependencies ([83d3969](https://github.com/MorpheApp/morphe-cli/commit/83d39692541ca81b7bb555dfd60a001fbb97b3f1))

## [1.9.1-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.9.0...v1.9.1-dev.1) (2026-05-31)


### Bug Fixes

* Update to latest ARSCLib ([f62a179](https://github.com/MorpheApp/morphe-cli/commit/f62a1793601fcfc489f54c558265115530ab6b8d))

# [1.9.0](https://github.com/MorpheApp/morphe-cli/compare/v1.8.1...v1.9.0) (2026-05-29)


### Bug Fixes

* Close adb when app closes ([#153](https://github.com/MorpheApp/morphe-cli/issues/153)) ([a43de5a](https://github.com/MorpheApp/morphe-cli/commit/a43de5a61ee30b7484b534cb6cc74e03bb297fa1))
* Multi patch source minor network times out ([#155](https://github.com/MorpheApp/morphe-cli/issues/155)) ([06e5788](https://github.com/MorpheApp/morphe-cli/commit/06e57889c460cfa334af67c2910dbcb8633191f8))


### Features

* Add setting menu to save patched app crash logs to file ([#143](https://github.com/MorpheApp/morphe-cli/issues/143)) ([90836b5](https://github.com/MorpheApp/morphe-cli/commit/90836b5cedbd6d0642a819abde7c33901a7e81a1))
* Apply patches from multiple patch bundles, add GUI patch source selector  ([#145](https://github.com/MorpheApp/morphe-cli/issues/145)) ([44ed6c6](https://github.com/MorpheApp/morphe-cli/commit/44ed6c6efe5d7f97624557056b2caca23278eebf))

# [1.9.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.9.0-dev.3...v1.9.0-dev.4) (2026-05-26)


### Bug Fixes

* Multi patch source minor network times out ([#155](https://github.com/MorpheApp/morphe-cli/issues/155)) ([06e5788](https://github.com/MorpheApp/morphe-cli/commit/06e57889c460cfa334af67c2910dbcb8633191f8))

# [1.9.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.9.0-dev.2...v1.9.0-dev.3) (2026-05-25)


### Bug Fixes

* Close adb when app closes ([#153](https://github.com/MorpheApp/morphe-cli/issues/153)) ([a43de5a](https://github.com/MorpheApp/morphe-cli/commit/a43de5a61ee30b7484b534cb6cc74e03bb297fa1))

# [1.9.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.9.0-dev.1...v1.9.0-dev.2) (2026-05-20)


### Features

* Apply patches from multiple patch bundles, add GUI patch source selector  ([#145](https://github.com/MorpheApp/morphe-cli/issues/145)) ([44ed6c6](https://github.com/MorpheApp/morphe-cli/commit/44ed6c6efe5d7f97624557056b2caca23278eebf))

# [1.9.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.8.1...v1.9.0-dev.1) (2026-05-11)


### Features

* Add setting menu to save patched app crash logs to file ([#143](https://github.com/MorpheApp/morphe-cli/issues/143)) ([90836b5](https://github.com/MorpheApp/morphe-cli/commit/90836b5cedbd6d0642a819abde7c33901a7e81a1))

## [1.8.1](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0...v1.8.1) (2026-05-11)


### Bug Fixes

* Update to latest patcher ([a0bea3d](https://github.com/MorpheApp/morphe-cli/commit/a0bea3d7d308d992a637fb13d1f7c62b20340f9d))

## [1.8.1-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0...v1.8.1-dev.1) (2026-05-09)


### Bug Fixes

* Update to latest patcher ([a0bea3d](https://github.com/MorpheApp/morphe-cli/commit/a0bea3d7d308d992a637fb13d1f7c62b20340f9d))

# [1.8.0](https://github.com/MorpheApp/morphe-cli/compare/v1.7.0...v1.8.0) (2026-05-04)


### Bug Fixes

* ARSCLib libraries are excluded during minimization ([2714ab5](https://github.com/MorpheApp/morphe-cli/commit/2714ab52d934380b665c396b02b079bc6e3d89be))
* ARSCLib libraries are not included in minimized fat jar ([5dce038](https://github.com/MorpheApp/morphe-cli/commit/5dce03815fea09525a992ce2cc1df30b421a818f))
* continue-on-error fix + force windows to `FULL` ([#120](https://github.com/MorpheApp/morphe-cli/issues/120)) ([036faba](https://github.com/MorpheApp/morphe-cli/commit/036faba68f8f0c1f683f3c6222f08d0377217266))
* Include Notice and License files in shadow jar release ([#113](https://github.com/MorpheApp/morphe-cli/issues/113)) ([a9a2402](https://github.com/MorpheApp/morphe-cli/commit/a9a2402209bd0ddd273c0aa5185888b74c69d118))
* Re-enable strip libs feature ([#117](https://github.com/MorpheApp/morphe-cli/issues/117)) ([6d2bb94](https://github.com/MorpheApp/morphe-cli/commit/6d2bb94425e3fa040cc0d00261b77559d69e4470))
* Update to latest patcher ([efd0cf1](https://github.com/MorpheApp/morphe-cli/commit/efd0cf16dbac6625a54e2f82881bbe16c9e8acce))
* Update to patcher 1.5.1 ([d7c5036](https://github.com/MorpheApp/morphe-cli/commit/d7c5036398867cd037a4d116d71b5162fc17d65a))


### Features

* Add in-app dependency license viewer ([#114](https://github.com/MorpheApp/morphe-cli/issues/114)) ([77a1dde](https://github.com/MorpheApp/morphe-cli/commit/77a1ddea595dd83331c9d0ce246620ebd64bcd22))
* Add search function to license viewer ([#124](https://github.com/MorpheApp/morphe-cli/issues/124)) ([d3d9feb](https://github.com/MorpheApp/morphe-cli/commit/d3d9feb477d5b5c3281e066efc7a935573a47090))
* Custom output path + better GUI scrollbars ([#127](https://github.com/MorpheApp/morphe-cli/issues/127)) ([70e2721](https://github.com/MorpheApp/morphe-cli/commit/70e27218a87a09c26edc96fd7cb7c38dcba9c79c))
* Faster dex rebuilding + reduced memory requirements  ([#108](https://github.com/MorpheApp/morphe-cli/issues/108)) ([ed8918e](https://github.com/MorpheApp/morphe-cli/commit/ed8918eb8d26634f717e09b58aa174c1d1353a07))
* Support GitHub repo urls with `--patches` argument ([#71](https://github.com/MorpheApp/morphe-cli/issues/71)) ([2cc09a9](https://github.com/MorpheApp/morphe-cli/commit/2cc09a9fc6c61ddb210a023941b7cf528705d8cb))
* UI improvements and fixes ([#128](https://github.com/MorpheApp/morphe-cli/issues/128)) ([980ebac](https://github.com/MorpheApp/morphe-cli/commit/980ebacceb073a00ea4b6b011550b73c94f9cc30))

# [1.8.0-dev.13](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.12...v1.8.0-dev.13) (2026-05-04)


### Bug Fixes

* ARSCLib libraries are excluded during minimization ([2714ab5](https://github.com/MorpheApp/morphe-cli/commit/2714ab52d934380b665c396b02b079bc6e3d89be))

# [1.8.0-dev.12](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.11...v1.8.0-dev.12) (2026-05-04)


### Bug Fixes

* ARSCLib libraries are not included in minimized fat jar ([5dce038](https://github.com/MorpheApp/morphe-cli/commit/5dce03815fea09525a992ce2cc1df30b421a818f))

# [1.8.0-dev.11](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.10...v1.8.0-dev.11) (2026-05-03)


### Bug Fixes

* Update to patcher 1.5.1 ([d7c5036](https://github.com/MorpheApp/morphe-cli/commit/d7c5036398867cd037a4d116d71b5162fc17d65a))

# [1.8.0-dev.10](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.9...v1.8.0-dev.10) (2026-05-02)


### Features

* UI improvements and fixes ([#128](https://github.com/MorpheApp/morphe-cli/issues/128)) ([980ebac](https://github.com/MorpheApp/morphe-cli/commit/980ebacceb073a00ea4b6b011550b73c94f9cc30))

# [1.8.0-dev.9](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.8...v1.8.0-dev.9) (2026-04-29)


### Features

* Custom output path + better GUI scrollbars ([#127](https://github.com/MorpheApp/morphe-cli/issues/127)) ([70e2721](https://github.com/MorpheApp/morphe-cli/commit/70e27218a87a09c26edc96fd7cb7c38dcba9c79c))

# [1.8.0-dev.8](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.7...v1.8.0-dev.8) (2026-04-25)


### Features

* Support GitHub repo urls with `--patches` argument ([#71](https://github.com/MorpheApp/morphe-cli/issues/71)) ([2cc09a9](https://github.com/MorpheApp/morphe-cli/commit/2cc09a9fc6c61ddb210a023941b7cf528705d8cb))

# [1.8.0-dev.7](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.6...v1.8.0-dev.7) (2026-04-24)


### Features

* Add search function to license viewer ([#124](https://github.com/MorpheApp/morphe-cli/issues/124)) ([d3d9feb](https://github.com/MorpheApp/morphe-cli/commit/d3d9feb477d5b5c3281e066efc7a935573a47090))

# [1.8.0-dev.6](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.5...v1.8.0-dev.6) (2026-04-21)


### Bug Fixes

* continue-on-error fix + force windows to `FULL` ([#120](https://github.com/MorpheApp/morphe-cli/issues/120)) ([036faba](https://github.com/MorpheApp/morphe-cli/commit/036faba68f8f0c1f683f3c6222f08d0377217266))

# [1.8.0-dev.5](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.4...v1.8.0-dev.5) (2026-04-20)


### Bug Fixes

* Re-enable strip libs feature ([#117](https://github.com/MorpheApp/morphe-cli/issues/117)) ([6d2bb94](https://github.com/MorpheApp/morphe-cli/commit/6d2bb94425e3fa040cc0d00261b77559d69e4470))

# [1.8.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.3...v1.8.0-dev.4) (2026-04-19)


### Bug Fixes

* Update to latest patcher ([efd0cf1](https://github.com/MorpheApp/morphe-cli/commit/efd0cf16dbac6625a54e2f82881bbe16c9e8acce))

# [1.8.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.2...v1.8.0-dev.3) (2026-04-18)


### Features

* Add in-app dependency license viewer ([#114](https://github.com/MorpheApp/morphe-cli/issues/114)) ([77a1dde](https://github.com/MorpheApp/morphe-cli/commit/77a1ddea595dd83331c9d0ce246620ebd64bcd22))

# [1.8.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.8.0-dev.1...v1.8.0-dev.2) (2026-04-18)


### Bug Fixes

* Include Notice and License files in shadow jar release ([#113](https://github.com/MorpheApp/morphe-cli/issues/113)) ([a9a2402](https://github.com/MorpheApp/morphe-cli/commit/a9a2402209bd0ddd273c0aa5185888b74c69d118))

# [1.8.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.7.0...v1.8.0-dev.1) (2026-04-18)


### Features

* Faster dex rebuilding + reduced memory requirements  ([#108](https://github.com/MorpheApp/morphe-cli/issues/108)) ([ed8918e](https://github.com/MorpheApp/morphe-cli/commit/ed8918eb8d26634f717e09b58aa174c1d1353a07))

# [1.7.0](https://github.com/MorpheApp/morphe-cli/compare/v1.6.3...v1.7.0) (2026-04-16)


### Bug Fixes

* Use patcher implementation of strip libs ([#83](https://github.com/MorpheApp/morphe-cli/issues/83)) ([43f50ea](https://github.com/MorpheApp/morphe-cli/commit/43f50ea133088090648fa318047626f3166b8639)), closes [#80](https://github.com/MorpheApp/morphe-cli/issues/80) [#82](https://github.com/MorpheApp/morphe-cli/issues/82)
* Use same default keystore values as Morphe Manager ([#96](https://github.com/MorpheApp/morphe-cli/issues/96)) ([2d70c01](https://github.com/MorpheApp/morphe-cli/commit/2d70c016f293ba382266fb5c800073f763d633d8))


### Features

* Add GUI third party patch sources, add experimental app patching ([#98](https://github.com/MorpheApp/morphe-cli/issues/98)) ([da5ec1c](https://github.com/MorpheApp/morphe-cli/commit/da5ec1c7e2165a35f8d42b88401a19a958ee25d4))

# [1.7.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.4-dev.2...v1.7.0-dev.1) (2026-04-15)


### Features

* Add GUI third party patch sources, add experimental app patching ([#98](https://github.com/MorpheApp/morphe-cli/issues/98)) ([da5ec1c](https://github.com/MorpheApp/morphe-cli/commit/da5ec1c7e2165a35f8d42b88401a19a958ee25d4))

## [1.6.4-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.6.4-dev.1...v1.6.4-dev.2) (2026-03-31)


### Bug Fixes

* Use same default keystore values as Morphe Manager ([#96](https://github.com/MorpheApp/morphe-cli/issues/96)) ([2d70c01](https://github.com/MorpheApp/morphe-cli/commit/2d70c016f293ba382266fb5c800073f763d633d8))

## [1.6.4-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.3...v1.6.4-dev.1) (2026-03-30)


### Bug Fixes

* Use patcher implementation of strip libs ([#83](https://github.com/MorpheApp/morphe-cli/issues/83)) ([43f50ea](https://github.com/MorpheApp/morphe-cli/commit/43f50ea133088090648fa318047626f3166b8639)), closes [#80](https://github.com/MorpheApp/morphe-cli/issues/80) [#82](https://github.com/MorpheApp/morphe-cli/issues/82)

## [1.6.3](https://github.com/MorpheApp/morphe-cli/compare/v1.6.2...v1.6.3) (2026-03-28)


### Bug Fixes

* Handle patching XAPK files ([#93](https://github.com/MorpheApp/morphe-cli/issues/93)) ([5d18490](https://github.com/MorpheApp/morphe-cli/commit/5d18490305f10949bf5407bc7167549e3a1cc8f4))
* Handle running CLI in headless environment ([#95](https://github.com/MorpheApp/morphe-cli/issues/95)) ([70f2952](https://github.com/MorpheApp/morphe-cli/commit/70f2952b09de57ad7c06bd92365025d38164ed26))
* Update to latest Patcher ([fbc6c9e](https://github.com/MorpheApp/morphe-cli/commit/fbc6c9e2dbab2db9b46f442feeec1a2df565114e))
* Update to Patcher 1.3.3 ([ca579fb](https://github.com/MorpheApp/morphe-cli/commit/ca579fbc8afa32b98a77475ae4db0792d1165a3d))

## [1.6.3-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.6.3-dev.3...v1.6.3-dev.4) (2026-03-28)


### Bug Fixes

* Handle patching XAPK files ([#93](https://github.com/MorpheApp/morphe-cli/issues/93)) ([5d18490](https://github.com/MorpheApp/morphe-cli/commit/5d18490305f10949bf5407bc7167549e3a1cc8f4))

## [1.6.3-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.6.3-dev.2...v1.6.3-dev.3) (2026-03-28)


### Bug Fixes

* Handle running CLI in headless environment ([#95](https://github.com/MorpheApp/morphe-cli/issues/95)) ([70f2952](https://github.com/MorpheApp/morphe-cli/commit/70f2952b09de57ad7c06bd92365025d38164ed26))

## [1.6.3-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.6.3-dev.1...v1.6.3-dev.2) (2026-03-24)


### Bug Fixes

* Update to latest Patcher ([fbc6c9e](https://github.com/MorpheApp/morphe-cli/commit/fbc6c9e2dbab2db9b46f442feeec1a2df565114e))

## [1.6.3-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.2...v1.6.3-dev.1) (2026-03-23)


### Bug Fixes

* Update to Patcher 1.3.3 ([ca579fb](https://github.com/MorpheApp/morphe-cli/commit/ca579fbc8afa32b98a77475ae4db0792d1165a3d))

## [1.6.2](https://github.com/MorpheApp/morphe-cli/compare/v1.6.1...v1.6.2) (2026-03-22)


### Bug Fixes

* Update to Patcher 1.3.2 ([f4c00bb](https://github.com/MorpheApp/morphe-cli/commit/f4c00bbea80997c816f40f5dcf0a17f771d80b43))

## [1.6.2-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.1...v1.6.2-dev.1) (2026-03-22)


### Bug Fixes

* Update to Patcher 1.3.2 ([f4c00bb](https://github.com/MorpheApp/morphe-cli/commit/f4c00bbea80997c816f40f5dcf0a17f771d80b43))

## [1.6.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0...v1.6.1) (2026-03-22)


### Bug Fixes

* Update to Patcher 1.3.1 ([39bdd44](https://github.com/MorpheApp/morphe-cli/commit/39bdd44d13cf99b855d4e8501a47283f0681cbe7))

## [1.6.1-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0...v1.6.1-dev.1) (2026-03-22)


### Bug Fixes

* Update to Patcher 1.3.1 ([39bdd44](https://github.com/MorpheApp/morphe-cli/commit/39bdd44d13cf99b855d4e8501a47283f0681cbe7))

# [1.6.0](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0...v1.6.0) (2026-03-22)


### Bug Fixes

* Bump arsclib version, remove APKEditor ([412847e](https://github.com/MorpheApp/morphe-cli/commit/412847e5a0b990321b7443fe774f7420189035d6))
* Dispatch error when launching app ([#79](https://github.com/MorpheApp/morphe-cli/issues/79)) ([989e72a](https://github.com/MorpheApp/morphe-cli/commit/989e72a04c9ea1b512d556ff8db48b99a4817d98))
* Update to latest patcher dev ([496d8e9](https://github.com/MorpheApp/morphe-cli/commit/496d8e9d2d1e402f7246b6f3adb85c4c6c1865ca))
* Update to latest patcher dev ([1356259](https://github.com/MorpheApp/morphe-cli/commit/135625917a54eb5e0a9464c40d0ce504619b4845))
* Update to latest patcher dev ([fb8a4ff](https://github.com/MorpheApp/morphe-cli/commit/fb8a4ffe70ae24c74c497608b9eb9aa2d76f2a8a))
* Update to latest patcher dev ([1551c8e](https://github.com/MorpheApp/morphe-cli/commit/1551c8ef81bd4d267833c1dc543d13c1d1def29f))
* Update to Patcher 1.3.0 ([19c0846](https://github.com/MorpheApp/morphe-cli/commit/19c084612310cb590c90b809403450abf6a81560))
* Use GitHub raw links for CLI update check ([#87](https://github.com/MorpheApp/morphe-cli/issues/87)) ([2aa6263](https://github.com/MorpheApp/morphe-cli/commit/2aa62637098fa52dcc79422116b91487aed5600a))
* Use more logging verbosity when updating options.json ([#72](https://github.com/MorpheApp/morphe-cli/issues/72)) ([4d223f2](https://github.com/MorpheApp/morphe-cli/commit/4d223f299b690c100ff74ece7e4415f562c6ac96))


### Features

* Add desktop GUI ([#42](https://github.com/MorpheApp/morphe-cli/issues/42)) ([cd627e6](https://github.com/MorpheApp/morphe-cli/commit/cd627e6a4320084403beacd414278b3b75f469da))
* Inform user if cli is outdated ([#81](https://github.com/MorpheApp/morphe-cli/issues/81)) ([5bcd4f7](https://github.com/MorpheApp/morphe-cli/commit/5bcd4f7c612ec3aad732e83ea131a019424b3bb8))

# [1.6.0-dev.8](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.7...v1.6.0-dev.8) (2026-03-21)


### Bug Fixes

* Use GitHub raw links for CLI update check ([#87](https://github.com/MorpheApp/morphe-cli/issues/87)) ([2aa6263](https://github.com/MorpheApp/morphe-cli/commit/2aa62637098fa52dcc79422116b91487aed5600a))

# [1.6.0-dev.7](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.6...v1.6.0-dev.7) (2026-03-20)


### Bug Fixes

* Update to latest patcher dev ([496d8e9](https://github.com/MorpheApp/morphe-cli/commit/496d8e9d2d1e402f7246b6f3adb85c4c6c1865ca))

# [1.6.0-dev.6](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.5...v1.6.0-dev.6) (2026-03-20)


### Features

* Inform user if cli is outdated ([#81](https://github.com/MorpheApp/morphe-cli/issues/81)) ([5bcd4f7](https://github.com/MorpheApp/morphe-cli/commit/5bcd4f7c612ec3aad732e83ea131a019424b3bb8))

# [1.6.0-dev.5](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.4...v1.6.0-dev.5) (2026-03-16)


### Bug Fixes

* Update to latest patcher dev ([1356259](https://github.com/MorpheApp/morphe-cli/commit/135625917a54eb5e0a9464c40d0ce504619b4845))

# [1.6.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.3...v1.6.0-dev.4) (2026-03-15)


### Bug Fixes

* Update to latest patcher dev ([fb8a4ff](https://github.com/MorpheApp/morphe-cli/commit/fb8a4ffe70ae24c74c497608b9eb9aa2d76f2a8a))

# [1.6.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.2...v1.6.0-dev.3) (2026-03-15)


### Bug Fixes

* Update to latest patcher dev ([1551c8e](https://github.com/MorpheApp/morphe-cli/commit/1551c8ef81bd4d267833c1dc543d13c1d1def29f))

# [1.6.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.6.0-dev.1...v1.6.0-dev.2) (2026-03-15)


### Bug Fixes

* Dispatch error when launching app ([#79](https://github.com/MorpheApp/morphe-cli/issues/79)) ([989e72a](https://github.com/MorpheApp/morphe-cli/commit/989e72a04c9ea1b512d556ff8db48b99a4817d98))

# [1.6.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.5.1-dev.3...v1.6.0-dev.1) (2026-03-14)


### Features

* Add desktop GUI ([#42](https://github.com/MorpheApp/morphe-cli/issues/42)) ([cd627e6](https://github.com/MorpheApp/morphe-cli/commit/cd627e6a4320084403beacd414278b3b75f469da))

## [1.5.1-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.5.1-dev.2...v1.5.1-dev.3) (2026-03-13)


### Bug Fixes

* Use more logging verbosity when updating options.json ([#72](https://github.com/MorpheApp/morphe-cli/issues/72)) ([4d223f2](https://github.com/MorpheApp/morphe-cli/commit/4d223f299b690c100ff74ece7e4415f562c6ac96))

## [1.5.1-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.5.1-dev.1...v1.5.1-dev.2) (2026-03-13)


### Bug Fixes

* Bump arsclib version, remove APKEditor ([412847e](https://github.com/MorpheApp/morphe-cli/commit/412847e5a0b990321b7443fe774f7420189035d6))

## [1.5.1-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0...v1.5.1-dev.1) (2026-03-13)


### Bug Fixes

* Update to Patcher 1.3.0 ([19c0846](https://github.com/MorpheApp/morphe-cli/commit/19c084612310cb590c90b809403450abf6a81560))

# [1.5.0](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0...v1.5.0) (2026-03-07)


### Bug Fixes

* Use latest library dev release ([b60ea86](https://github.com/MorpheApp/morphe-cli/commit/b60ea86c72b8a62e2220b3a76dba01d47c494750))
* Use latest patcher and library dev release ([2f21880](https://github.com/MorpheApp/morphe-cli/commit/2f21880c49705b3e5153b7e636f01cf578d7b1c0))
* Use latest patcher dev release ([ea6e231](https://github.com/MorpheApp/morphe-cli/commit/ea6e2313268a8111c8a21faf425bda1eda534f35))
* Use latest patcher dev release ([2b33a6c](https://github.com/MorpheApp/morphe-cli/commit/2b33a6cc0523be29cb7dcd86990de7e0e08c0c87))
* Use latest patcher dev release ([baf34de](https://github.com/MorpheApp/morphe-cli/commit/baf34de0857f1c94b044aedbac33485b51ab3f2c))
* Use latest patcher dev release ([9cf07f9](https://github.com/MorpheApp/morphe-cli/commit/9cf07f922fb5129aeeee2de0a3e990fecadae4fb))
* Use latest patcher dev release ([791257c](https://github.com/MorpheApp/morphe-cli/commit/791257c48983c1a006eca87abd458331141252f1))
* Use latest patcher dev release ([7cc195a](https://github.com/MorpheApp/morphe-cli/commit/7cc195a59d37521751fcbe5f15d267b3efbeeb0a))
* Use latest patcher dev release ([f8bd235](https://github.com/MorpheApp/morphe-cli/commit/f8bd2354438dd3a1e969610d43dca224e9d3ef63))


### Features

* Add `--out` and `--patches` arguments to `list-patches` command ([#60](https://github.com/MorpheApp/morphe-cli/issues/60)) ([ef9fc48](https://github.com/MorpheApp/morphe-cli/commit/ef9fc482fcc6de2e51741b23ce12729991d6b36d))
* Add ARSCLib support ([#55](https://github.com/MorpheApp/morphe-cli/issues/55)) ([07c3f7e](https://github.com/MorpheApp/morphe-cli/commit/07c3f7ec50d52739ee2695f52c3c7182f2287ecf))

# [1.5.0-dev.11](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.10...v1.5.0-dev.11) (2026-03-05)


### Bug Fixes

* Use latest patcher dev release ([ea6e231](https://github.com/MorpheApp/morphe-cli/commit/ea6e2313268a8111c8a21faf425bda1eda534f35))

# [1.5.0-dev.10](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.9...v1.5.0-dev.10) (2026-03-05)


### Bug Fixes

* Use latest patcher dev release ([2b33a6c](https://github.com/MorpheApp/morphe-cli/commit/2b33a6cc0523be29cb7dcd86990de7e0e08c0c87))

# [1.5.0-dev.9](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.8...v1.5.0-dev.9) (2026-03-02)


### Bug Fixes

* Use latest patcher dev release ([baf34de](https://github.com/MorpheApp/morphe-cli/commit/baf34de0857f1c94b044aedbac33485b51ab3f2c))

# [1.5.0-dev.8](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.7...v1.5.0-dev.8) (2026-03-02)


### Bug Fixes

* Use latest patcher dev release ([9cf07f9](https://github.com/MorpheApp/morphe-cli/commit/9cf07f922fb5129aeeee2de0a3e990fecadae4fb))

# [1.5.0-dev.7](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.6...v1.5.0-dev.7) (2026-02-28)


### Bug Fixes

* Use latest patcher and library dev release ([2f21880](https://github.com/MorpheApp/morphe-cli/commit/2f21880c49705b3e5153b7e636f01cf578d7b1c0))

# [1.5.0-dev.6](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.5...v1.5.0-dev.6) (2026-02-27)


### Bug Fixes

* Use latest library dev release ([b60ea86](https://github.com/MorpheApp/morphe-cli/commit/b60ea86c72b8a62e2220b3a76dba01d47c494750))

# [1.5.0-dev.5](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.4...v1.5.0-dev.5) (2026-02-26)


### Features

* Add `--out` and `--patches` arguments to `list-patches` command ([#60](https://github.com/MorpheApp/morphe-cli/issues/60)) ([ef9fc48](https://github.com/MorpheApp/morphe-cli/commit/ef9fc482fcc6de2e51741b23ce12729991d6b36d))

# [1.5.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.3...v1.5.0-dev.4) (2026-02-26)


### Bug Fixes

* Use latest patcher dev release ([791257c](https://github.com/MorpheApp/morphe-cli/commit/791257c48983c1a006eca87abd458331141252f1))

# [1.5.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.2...v1.5.0-dev.3) (2026-02-25)


### Bug Fixes

* Use latest patcher dev release ([7cc195a](https://github.com/MorpheApp/morphe-cli/commit/7cc195a59d37521751fcbe5f15d267b3efbeeb0a))

# [1.5.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.5.0-dev.1...v1.5.0-dev.2) (2026-02-24)


### Bug Fixes

* Use latest patcher dev release ([f8bd235](https://github.com/MorpheApp/morphe-cli/commit/f8bd2354438dd3a1e969610d43dca224e9d3ef63))

# [1.5.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0...v1.5.0-dev.1) (2026-02-21)


### Features

* Add ARSCLib support ([#55](https://github.com/MorpheApp/morphe-cli/issues/55)) ([07c3f7e](https://github.com/MorpheApp/morphe-cli/commit/07c3f7ec50d52739ee2695f52c3c7182f2287ecf))

# [1.4.0](https://github.com/MorpheApp/morphe-cli/compare/v1.3.0...v1.4.0) (2026-02-21)


### Bug Fixes

* Allow enabling/disabling patches using case insensitive patch names ([#48](https://github.com/MorpheApp/morphe-cli/issues/48)) ([03a280a](https://github.com/MorpheApp/morphe-cli/commit/03a280abea6c9187eec22548707eb889b0252c3f))
* Do not log patch name more than once if disabled ([#49](https://github.com/MorpheApp/morphe-cli/issues/49)) ([b980bb8](https://github.com/MorpheApp/morphe-cli/commit/b980bb8e0b3bf8eb4c7af1fe289ff1b63c437fa3))


### Features

* Add `--continue-on-error` argument, return non zero exit code if patching fails ([#47](https://github.com/MorpheApp/morphe-cli/issues/47)) ([255646b](https://github.com/MorpheApp/morphe-cli/commit/255646b250237087ab7d7f9733daa6751b7e4016))
* Add `--options-file` json patch/option configuration ([#53](https://github.com/MorpheApp/morphe-cli/issues/53)) ([44943da](https://github.com/MorpheApp/morphe-cli/commit/44943da5f40f8ec37364d4f67b9d2e82d2b5e98f))
* Add `--striplibs` argument to strip unwanted architectures ([#46](https://github.com/MorpheApp/morphe-cli/issues/46)) ([7442d94](https://github.com/MorpheApp/morphe-cli/commit/7442d942d392b3e1e9ce959c30db8460bffee8d6))
* Support patching APKM bundles ([#40](https://github.com/MorpheApp/morphe-cli/issues/40)) ([bfe43d0](https://github.com/MorpheApp/morphe-cli/commit/bfe43d0b747d0e336a3f36f048e85907a140f1fc))

# [1.4.0-dev.6](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0-dev.5...v1.4.0-dev.6) (2026-02-19)


### Features

* Add `--options-file` json patch/option configuration ([#53](https://github.com/MorpheApp/morphe-cli/issues/53)) ([44943da](https://github.com/MorpheApp/morphe-cli/commit/44943da5f40f8ec37364d4f67b9d2e82d2b5e98f))

# [1.4.0-dev.5](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0-dev.4...v1.4.0-dev.5) (2026-02-14)


### Bug Fixes

* Do not log patch name more than once if disabled ([#49](https://github.com/MorpheApp/morphe-cli/issues/49)) ([b980bb8](https://github.com/MorpheApp/morphe-cli/commit/b980bb8e0b3bf8eb4c7af1fe289ff1b63c437fa3))

# [1.4.0-dev.4](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0-dev.3...v1.4.0-dev.4) (2026-02-14)


### Bug Fixes

* Allow enabling/disabling patches using case insensitive patch names ([#48](https://github.com/MorpheApp/morphe-cli/issues/48)) ([03a280a](https://github.com/MorpheApp/morphe-cli/commit/03a280abea6c9187eec22548707eb889b0252c3f))

# [1.4.0-dev.3](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0-dev.2...v1.4.0-dev.3) (2026-02-12)


### Features

* Add `--continue-on-error` argument, return non zero exit code if patching fails ([#47](https://github.com/MorpheApp/morphe-cli/issues/47)) ([255646b](https://github.com/MorpheApp/morphe-cli/commit/255646b250237087ab7d7f9733daa6751b7e4016))

# [1.4.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.4.0-dev.1...v1.4.0-dev.2) (2026-02-10)


### Features

* Add `--striplibs` argument to strip unwanted architectures ([#46](https://github.com/MorpheApp/morphe-cli/issues/46)) ([7442d94](https://github.com/MorpheApp/morphe-cli/commit/7442d942d392b3e1e9ce959c30db8460bffee8d6))

# [1.4.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.3.0...v1.4.0-dev.1) (2026-02-07)


### Features

* Support patching APKM bundles ([#40](https://github.com/MorpheApp/morphe-cli/issues/40)) ([bfe43d0](https://github.com/MorpheApp/morphe-cli/commit/bfe43d0b747d0e336a3f36f048e85907a140f1fc))

# [1.3.0](https://github.com/MorpheApp/morphe-cli/compare/v1.2.0...v1.3.0) (2026-02-04)


### Features

* Update to Morphe patcher 1.1.1 ([6162983](https://github.com/MorpheApp/morphe-cli/commit/616298302dfa922226acf1135c0583a094dac5ea))

# [1.3.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.2.0...v1.3.0-dev.1) (2026-02-04)


### Features

* Update to Morphe patcher 1.1.1 ([6162983](https://github.com/MorpheApp/morphe-cli/commit/616298302dfa922226acf1135c0583a094dac5ea))

# [1.2.0](https://github.com/MorpheApp/morphe-cli/compare/v1.1.0...v1.2.0) (2026-02-02)


### Features

* Add ability to write patching results to JSON file ([#25](https://github.com/MorpheApp/morphe-cli/issues/25)) ([304b3ea](https://github.com/MorpheApp/morphe-cli/commit/304b3ea4a9ed266d4a02f290dfda24218f3b098a))
* Update to Morphe patcher / library 1.1.0 ([ef8e95d](https://github.com/MorpheApp/morphe-cli/commit/ef8e95debbcd29ecfed76b4a740d7c05ffa01709))

# [1.2.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.2.0-dev.1...v1.2.0-dev.2) (2026-02-02)


### Features

* Update to Morphe patcher / library 1.1.0 ([ef8e95d](https://github.com/MorpheApp/morphe-cli/commit/ef8e95debbcd29ecfed76b4a740d7c05ffa01709))

# [1.2.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.1.0...v1.2.0-dev.1) (2026-01-11)


### Features

* Add ability to write patching results to JSON file ([#25](https://github.com/MorpheApp/morphe-cli/issues/25)) ([304b3ea](https://github.com/MorpheApp/morphe-cli/commit/304b3ea4a9ed266d4a02f290dfda24218f3b098a))

# [1.1.0](https://github.com/MorpheApp/morphe-cli/compare/v1.0.0...v1.1.0) (2026-01-10)


### Bug Fixes

* Use patcher / library 1.0.1 release ([0ca02e9](https://github.com/MorpheApp/morphe-cli/commit/0ca02e920b9e3189ac2b3a18587f0fb9efd0de4e))


### Features

* add command option `unsigned` ([#20](https://github.com/MorpheApp/morphe-cli/issues/20)) ([4505091](https://github.com/MorpheApp/morphe-cli/commit/4505091624b854706b39656bae642e5dc1132dcd))

# [1.1.0-dev.2](https://github.com/MorpheApp/morphe-cli/compare/v1.1.0-dev.1...v1.1.0-dev.2) (2026-01-10)


### Bug Fixes

* Use patcher / library 1.0.1 release ([0ca02e9](https://github.com/MorpheApp/morphe-cli/commit/0ca02e920b9e3189ac2b3a18587f0fb9efd0de4e))

# [1.1.0-dev.1](https://github.com/MorpheApp/morphe-cli/compare/v1.0.0...v1.1.0-dev.1) (2026-01-02)


### Features

* add command option `unsigned` ([#20](https://github.com/MorpheApp/morphe-cli/issues/20)) ([4505091](https://github.com/MorpheApp/morphe-cli/commit/4505091624b854706b39656bae642e5dc1132dcd))

# 1.0.0 (2025-12-08)


### Bug Fixes

* Migrate to new package, use maven patcher dependency ([0b50811](https://github.com/MorpheApp/morphe-cli/commit/0b50811a5a2a0a574538b2fbffe027c04613db6c))
* Use repo library release ([0e4fae1](https://github.com/MorpheApp/morphe-cli/commit/0e4fae1b24bb21baa5004126df364b736d84270b))


### Features

* Initial release ([874ecbc](https://github.com/MorpheApp/morphe-cli/commit/874ecbce34d6499882f7a5cf648bd828c823935a))
