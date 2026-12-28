# Contributing

Bug reports, fixes and documentation are all welcome. This repository is the Android app. The program for
Windows and Linux is in [plusboard_server](https://github.com/noelnovo/plusboard_server).

Logs and screenshots can show what you copied. Check them before you post them. Report security problems
[in private](SECURITY.md).

## How a change gets in

1. **Find or open an issue.** Look through the [open issues](https://github.com/noelnovo/plusboard_android/issues) first,
   then [open one](https://github.com/noelnovo/plusboard_android/issues/new/choose) if yours is not there. New issues get
   the label `needs triage`.
2. **Wait until it is accepted.** The maintainer reproduces the bug, or agrees on the idea with you in the
   issue. An accepted issue loses `needs triage` and gets
   [`help wanted`](https://github.com/noelnovo/plusboard_android/labels/help%20wanted), or
   [`good first issue`](https://github.com/noelnovo/plusboard_android/labels/good%20first%20issue) if it is small. Code
   for an issue that is not accepted yet may have to be declined.
3. **Say that you are taking it.** Leave a comment, and the issue is assigned to you, so that two people do
   not do the same work.
4. **Fork the repository and make a branch from `dev`**, with the number of the issue in its name:

   ```sh
   git clone https://github.com/YOUR-USERNAME/plusboard_android.git
   cd plusboard_android
   git remote add upstream https://github.com/noelnovo/plusboard_android.git
   git fetch upstream
   git switch -c 12-short-description upstream/dev
   ```

5. **Make the change**, with a test when you fix a bug or change behaviour, and run the checks below.
6. **Push the branch to your fork** with `git push -u origin HEAD`, and **open a pull request against `dev`**,
   not `main`. Write `Fixes #12` in it: GitHub links the two, and closes the issue after the merge.

Typos, documentation and small, obvious fixes do not need an issue. Start at step 4.

## After you open the pull request

- CI on a pull request from a fork waits until the maintainer approves the run.
- The maintainer reviews every change, and is the only one who can merge and publish releases. Answer
  review comments with new commits on the same branch.
- Keep one pull request to one subject. It is easier to review, and it gets merged sooner.
- You can use AI tools. You must understand and test what you send, and answer the review yourself.

## Build and check

Open the folder in [Android Studio](https://developer.android.com/studio), or use the command line with JDK 21
and the Android SDK (platform 36):

```sh
./gradlew assembleDebug             # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest         # unit tests
./gradlew connectedDebugAndroidTest # interface tests, on a phone or an emulator
```

CI runs all three. The debug APK that it builds is attached to the run, so you can try a pull request without
building it.

You do not need any key. Debug builds are signed with your own debug key, so Android does not install them
over the published app: uninstall that one first. This also deletes its history and settings.

An emulator does not find devices by itself, because it is on its own network. Enter `10.0.2.2` as the server
address to reach a Plusboard that runs on the same computer. Discovery and Wi-Fi Direct need a real phone.

## What fits

- Everything stays on the local network. No accounts, no ads, no tracking.
- A new permission needs a reason in the pull request, and the app must still work when it is refused.
- The app and the desktop program share one [protocol](README.md#protocol). A change to it needs a pull request
  in both repositories, and must keep working with the versions already installed.
- Do not update dependencies or build tools together with something else.

Contributions are published under the [MIT licence](LICENSE) of the project.
