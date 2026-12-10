# Publishing YACW Clock on F-Droid

F-Droid builds the app itself from the source code of a git tag and signs it with its own key.
Everything it shows in the client comes from this repository:

| What | Where |
|---|---|
| Name, short and full description (English, German) | `fastlane/metadata/android/<locale>/` |
| Icon, feature graphic, screenshots | `fastlane/metadata/android/en-US/images/` |
| What's new | `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` |
| Build recipe | `fdroid/ch.gerhardt.yacw.yml` |

## First submission

1. Make sure the release tag exists on GitHub (`v1.0.0`).
2. Create an account on <https://gitlab.com> and fork <https://gitlab.com/fdroid/fdroiddata>.
3. In your fork, add `fdroid/ch.gerhardt.yacw.yml` from this repository as `metadata/ch.gerhardt.yacw.yml`
   (delete the comment lines at the top if you like).
4. Optional, but it speeds up the review: build it locally with
   [fdroidserver](https://f-droid.org/docs/Installing_the_Server_and_Repo_Tools/):
   `fdroid readmeta && fdroid rewritemeta ch.gerhardt.yacw && fdroid lint ch.gerhardt.yacw && fdroid build -v -l ch.gerhardt.yacw`.
5. Open a merge request against `fdroiddata` (template "App inclusion"). The reviewers may ask for changes
   (for example the anti-feature or the categories); after the merge the app appears in the F-Droid client within a few days.

## Later releases

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (and `de-DE`).
3. Commit, tag `vX.Y.Z`, push the tag.

F-Droid's checkupdates bot finds the new tag (`UpdateCheckMode: Tags`) and adds the build by itself.

## Signing

F-Droid signs with its own key, the GitHub releases are signed with the developer's key. An APK from one source cannot be
updated with an APK from the other one; to switch, uninstall first (the settings are lost).
