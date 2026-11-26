import 'dart:io';

import 'package:flutter/services.dart';

import '../models/intruder_event.dart';

class GuardShotSettings {
  const GuardShotSettings({
    required this.failThreshold,
    required this.alertEmail,
    required this.emailEnabled,
    required this.hasSmtpPassword,
    required this.protectionEnabled,
    required this.deviceAdminActive,
    required this.batteryOptimized,
  });

  final int failThreshold;
  final String alertEmail;
  final bool emailEnabled;
  final bool hasSmtpPassword;
  final bool protectionEnabled;
  final bool deviceAdminActive;
  final bool batteryOptimized;

  factory GuardShotSettings.fromMap(Map<dynamic, dynamic> map) {
    return GuardShotSettings(
      failThreshold: (map['failThreshold'] as num?)?.toInt() ?? 1,
      alertEmail: (map['alertEmail'] as String?) ?? '',
      emailEnabled: map['emailEnabled'] as bool? ?? false,
      hasSmtpPassword: map['hasSmtpPassword'] as bool? ?? false,
      protectionEnabled: map['protectionEnabled'] as bool? ?? false,
      deviceAdminActive: map['deviceAdminActive'] as bool? ?? false,
      batteryOptimized: map['batteryOptimized'] as bool? ?? true,
    );
  }
}

class GuardShotBridge {
  GuardShotBridge._();
  static final GuardShotBridge instance = GuardShotBridge._();

  static const _channel = MethodChannel('com.antitheft.antitheft/guardshot');

  bool get isAndroid => Platform.isAndroid;

  Future<T?> _invoke<T>(String method, [Map<String, dynamic>? args]) async {
    if (!isAndroid) return null;
    return _channel.invokeMethod<T>(method, args);
  }

  Future<bool> isDeviceAdminActive() async =>
      await _invoke<bool>('isDeviceAdminActive') ?? false;

  Future<void> requestDeviceAdmin() => _invoke('requestDeviceAdmin');

  Future<void> removeDeviceAdmin() => _invoke('removeDeviceAdmin');

  Future<bool> isProtectionEnabled() async =>
      await _invoke<bool>('isProtectionEnabled') ?? false;

  Future<bool> setProtectionEnabled(bool enabled) async =>
      await _invoke<bool>('setProtectionEnabled', {'enabled': enabled}) ??
      false;

  Future<GuardShotSettings> getSettings() async {
    final map = await _invoke<Map<dynamic, dynamic>>('getSettings');
    if (map == null) {
      return const GuardShotSettings(
        failThreshold: 1,
        alertEmail: '',
        emailEnabled: false,
        hasSmtpPassword: false,
        protectionEnabled: false,
        deviceAdminActive: false,
        batteryOptimized: false,
      );
    }
    return GuardShotSettings.fromMap(map);
  }

  Future<void> saveSettings({
    int? failThreshold,
    String? alertEmail,
    bool? emailEnabled,
    String? smtpPassword,
  }) {
    return _invoke('saveSettings', <String, dynamic>{
      if (failThreshold != null) 'failThreshold': failThreshold,
      if (alertEmail != null) 'alertEmail': alertEmail,
      if (emailEnabled != null) 'emailEnabled': emailEnabled,
      if (smtpPassword != null) 'smtpPassword': smtpPassword,
    });
  }

  Future<List<IntruderEvent>> getEvents() async {
    final raw = await _invoke<List<dynamic>>('getEvents') ?? const [];
    return raw
        .whereType<Map<dynamic, dynamic>>()
        .map(IntruderEvent.fromMap)
        .toList();
  }

  Future<bool> deleteEvent(String id) async =>
      await _invoke<bool>('deleteEvent', {'id': id}) ?? false;

  Future<void> clearEvents() => _invoke('clearEvents');

  Future<void> testCapture() => _invoke('testCapture');

  Future<void> openBatteryOptimizationSettings() =>
      _invoke('openBatteryOptimizationSettings');

  Future<void> openAppSettings() => _invoke('openAppSettings');
}
