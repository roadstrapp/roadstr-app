# Archive

Code that Roadstr no longer builds or ships, kept to be read. Nothing in the build may refer to this directory; a few contract tests
in `test/` read it to compare the Kotlin app with the original.

- `flutter/`: the Flutter app, as it was in 1.6.0 beside the Kotlin one: screens, services, widget and protocol tests, the generators
  of the protocol fixtures (the fixtures in `android/app/src/test/resources/parity` are now fixed), its plugins' forks and, in
  `android/`, the activity that hosted it.
- `flutter-linux/`: an empty Flutter desktop project that was in `linux/`.

It does not build from here. To run it, check out tag `v1.6.0` and build with `-Pnative_launcher=false`. The maintained 0.5.x line is the
branch [`flutter-maintenance`](https://github.com/roadstrapp/roadstr-app/tree/flutter-maintenance).
