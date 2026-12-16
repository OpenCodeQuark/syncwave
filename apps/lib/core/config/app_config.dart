import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';

class AppConfig {
  const AppConfig({
    required this.appName,
    required this.appVersion,
    required this.appBuildNumber,
    required this.protocolVersion,
    required this.environment,
    required this.apiBaseUrl,
    required this.signalingServerUrl,
  });

  static const defaultAppVersion = '1.1.0';
  static const defaultBuildNumber = '10';

  factory AppConfig.fromEnvironment() {
    return const AppConfig(
      appName: 'SyncWave',
      appVersion: String.fromEnvironment(
        'APP_VERSION',
        defaultValue: defaultAppVersion,
      ),
      appBuildNumber: String.fromEnvironment(
        'APP_BUILD_NUMBER',
        defaultValue: defaultBuildNumber,
      ),
      protocolVersion: String.fromEnvironment(
        'APP_PROTOCOL_VERSION',
        defaultValue: '1',
      ),
      environment: String.fromEnvironment(
        'APP_ENV',
        defaultValue: 'development',
      ),
      apiBaseUrl: String.fromEnvironment(
        'API_BASE_URL',
        defaultValue: 'http://localhost:8000',
      ),
      signalingServerUrl: String.fromEnvironment(
        'SIGNALING_SERVER_URL',
        defaultValue: '',
      ),
    );
  }

  final String appName;
  final String appVersion;
  final String appBuildNumber;
  final String protocolVersion;
  final String environment;
  final String apiBaseUrl;
  final String signalingServerUrl;

  String get displayVersion => '$appVersion+$appBuildNumber';
}

final appConfigProvider = Provider<AppConfig>(
  (ref) => AppConfig.fromEnvironment(),
);

/// Read the actual installed Android package version instead of a build-time label.
/// The environment value remains a fallback on non-Android platforms and tests.
final installedAppVersionProvider = FutureProvider<String>((ref) async {
  final fallback = ref.read(appConfigProvider).displayVersion;
  if (defaultTargetPlatform != TargetPlatform.android) return fallback;
  try {
    const channel = MethodChannel('org.opencodequark.syncwave/package_info');
    final info = await channel.invokeMapMethod<String, dynamic>(
      'getInstalledVersion',
    );
    final name = info?['versionName']?.toString();
    final code = info?['versionCode']?.toString();
    if (name == null || name.isEmpty || code == null || code.isEmpty) {
      return fallback;
    }
    return '$name+$code';
  } catch (_) {
    return fallback;
  }
});
