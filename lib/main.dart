/// The only Dart code of the app: the reader of the data left by the Flutter
/// version (0.5.x), which the Kotlin app runs once, without a screen, on the
/// first start after the update. The Flutter app itself is in archive/flutter.
library;

import 'migration/legacy_migration_headless.dart';

/// Started by name from FlutterLegacyEnvelopeTransport.
@pragma('vm:entry-point')
Future<void> legacyMigrationHeadlessMain() =>
    startLegacyMigrationHeadlessServer();

/// The Flutter build needs one; nothing in the app runs it.
void main() {}
