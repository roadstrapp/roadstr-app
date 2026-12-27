import 'dart:io';

import 'package:flutter_test/flutter_test.dart';

void main() {
  final manifest = File('android/app/src/main/AndroidManifest.xml');
  final appGradle = File('android/app/build.gradle.kts');
  final settingsGradle = File('android/settings.gradle.kts');
  final gradleProperties = File('android/gradle.properties');
  final pubspec = File('pubspec.yaml');

  test('Compose shell keeps the existing package and SDK baseline', () {
    final appBuild = appGradle.readAsStringSync();
    final settings = settingsGradle.readAsStringSync();

    expect(appBuild, contains('applicationId = "app.roadstr"'));
    expect(appBuild, contains('namespace = "app.roadstr"'));
    expect(appBuild, contains('compileSdk = 36'));
    expect(appBuild, contains('compose = true'));
    expect(appBuild, contains('androidx.compose:compose-bom:2026.06.01'));
    expect(appBuild, contains('androidx.activity:activity-compose:1.13.0'));
    expect(appBuild, contains('androidx.compose.material3:material3'));
    expect(
      settings,
      contains('id("org.jetbrains.kotlin.plugin.compose") version "2.2.20"'),
    );
  });

  test('the only Dart that ships is the reader of the old app data', () {
    final live = Directory('lib')
        .listSync(recursive: true)
        .whereType<File>()
        .map((file) => file.path)
        .where((path) => path.endsWith('.dart'))
        .where((path) => !path.startsWith('lib/migration/'));
    expect(live, ['lib/main.dart']);
    expect(File('lib/main.dart').readAsStringSync(),
        contains("@pragma('vm:entry-point')\nFuture<void> legacyMigrationHeadlessMain()"));

    // The archived app and its plugins must not find their way back into the build.
    final dependencies = pubspec.readAsStringSync();
    expect(dependencies, isNot(matches(RegExp(r'^\s+path:', multiLine: true))));
    for (final plugin in ['geolocator', 'amberflutter', 'maplibre', 'webview']) {
      expect(dependencies, isNot(contains(plugin)));
    }
    for (final build in [appGradle, settingsGradle, File('build_release.sh')]) {
      expect(build.readAsStringSync(), isNot(contains('archive/')));
    }
    expect(gradleProperties.readAsStringSync(), contains('android.builtInKotlin=false'));
  });

  test('the Kotlin activity is the only launcher', () {
    final xml = manifest.readAsStringSync();
    final launcher = RegExp(
      r'<activity\s+android:name="\.startup\.NativeAppActivity"[\s\S]*?</activity>',
    ).firstMatch(xml);
    final canary = RegExp(
      r'<activity\s+android:name="\.feature\.home\.NativeCanaryActivity"'
      r'[\s\S]*?/>',
    ).firstMatch(xml);

    expect(launcher, isNotNull);
    expect(launcher!.group(0), contains('android.intent.action.MAIN'));
    expect(launcher.group(0), contains('android.intent.category.LAUNCHER'));
    expect(launcher.group(0), isNot(contains('android:enabled')));
    expect(RegExp(r'android.intent.action.MAIN').allMatches(xml), hasLength(1));
    expect(xml, isNot(contains('MainActivity')));
    // `flutter build apk` (release script, F-Droid) stops without it.
    expect(xml, matches(RegExp(r'<meta-data\s+android:name="flutterEmbedding"\s+android:value="2"')));
    expect(canary, isNotNull);
    expect(canary!.group(0), contains('android:exported="false"'));
    expect(canary.group(0), contains('android:excludeFromRecents="true"'));
    expect(canary.group(0), isNot(contains('intent-filter')));
    // The geo: links of other apps go through their own activity, which web pages cannot open.
    final location = RegExp(
      r'<activity\s+android:name="\.startup\.OpenLocationActivity"[\s\S]*?</activity>',
    ).firstMatch(xml);
    expect(location, isNotNull);
    expect(location!.group(0), contains('android.intent.action.VIEW'));
    expect(location.group(0), contains('android.intent.category.DEFAULT'));
    expect(location.group(0), contains('android:scheme="geo"'));
    expect(xml, isNot(contains('android.intent.category.BROWSABLE')));
    expect(xml, contains('android:name="\${applicationName}"'));
    expect(xml, contains('android:allowBackup="false"'));
    expect(xml, contains('android:usesCleartextTraffic="false"'));
  });
}
