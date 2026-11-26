import 'package:flutter/material.dart';
import 'package:permission_handler/permission_handler.dart';

import '../services/guardshot_bridge.dart';
import '../theme/app_theme.dart';

class SetupScreen extends StatefulWidget {
  const SetupScreen({super.key});

  @override
  State<SetupScreen> createState() => _SetupScreenState();
}

class _SetupScreenState extends State<SetupScreen> with WidgetsBindingObserver {
  final _bridge = GuardShotBridge.instance;
  GuardShotSettings? _settings;
  bool _cameraOk = false;
  bool _locationOk = false;
  bool _notifOk = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _refresh();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    super.dispose();
  }

  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state == AppLifecycleState.resumed) _refresh();
  }

  Future<void> _refresh() async {
    final settings = await _bridge.getSettings();
    final camera = await Permission.camera.status;
    final location = await Permission.locationWhenInUse.status;
    final notif = await Permission.notification.status;
    if (!mounted) return;
    setState(() {
      _settings = settings;
      _cameraOk = camera.isGranted;
      _locationOk = location.isGranted;
      _notifOk = notif.isGranted || notif.isLimited;
    });
  }

  Future<void> _requestPerms() async {
    await [
      Permission.camera,
      Permission.locationWhenInUse,
      Permission.notification,
    ].request();
    await _refresh();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    final admin = _settings?.deviceAdminActive ?? false;
    final batteryOk = !(_settings?.batteryOptimized ?? true);

    return Scaffold(
      appBar: AppBar(title: const Text('Setup')),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 8, 20, 32),
        children: [
          Text(
            'One-time setup on this phone',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 8),
          Text(
            'GuardShot only works for you on this device. Grant these so failed unlocks can be detected in the background.',
            style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                  color: colors.muted,
                  height: 1.4,
                ),
          ),
          const SizedBox(height: 24),
          _StepTile(
            done: _cameraOk && _locationOk && _notifOk,
            title: '1. Permissions',
            subtitle: 'Camera, location, notifications',
            actionLabel: 'Allow',
            onAction: _requestPerms,
          ),
          _StepTile(
            done: admin,
            title: '2. Device admin',
            subtitle: 'Lets Android report wrong PIN / pattern attempts',
            actionLabel: admin ? 'Enabled' : 'Enable',
            onAction: admin
                ? null
                : () async {
                    await _bridge.requestDeviceAdmin();
                    await _refresh();
                  },
          ),
          _StepTile(
            done: batteryOk,
            title: '3. Ignore battery optimizations',
            subtitle: 'Stops OEMs from killing the capture service',
            actionLabel: batteryOk ? 'Done' : 'Open',
            onAction: batteryOk
                ? null
                : () async {
                    await _bridge.openBatteryOptimizationSettings();
                    await _refresh();
                  },
          ),
          const SizedBox(height: 8),
          Container(
            padding: const EdgeInsets.all(16),
            decoration: BoxDecoration(
              color: colors.accent.withValues(alpha: 0.08),
              borderRadius: BorderRadius.circular(16),
            ),
            child: Text(
              'Important after unplugging USB:\n'
              '1) Arm protection and confirm the persistent notification '
              '“GuardShot is protecting” stays visible.\n'
              '2) Wrong fingerprint/face never fires — Android only reports '
              'wrong PIN / password / pattern (enter ≥4 digits).\n\n'
              'Honor / Huawei: Settings → Apps → GuardShot → App launch → '
              'turn OFF “Manage automatically” → enable Auto-launch, '
              'Secondary launch, and Run in background. Battery → Unrestricted.\n\n'
              'Stopping `flutter run` force-stops the app — open GuardShot once '
              'after unplugging so protection can restart.',
              style: Theme.of(context).textTheme.bodySmall?.copyWith(
                    color: colors.ink,
                    height: 1.4,
                  ),
            ),
          ),
          const SizedBox(height: 20),
          FilledButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Back to GuardShot'),
          ),
          const SizedBox(height: 12),
          TextButton(
            onPressed: () => _bridge.openAppSettings(),
            child: const Text('Open system app settings'),
          ),
        ],
      ),
    );
  }
}

class _StepTile extends StatelessWidget {
  const _StepTile({
    required this.done,
    required this.title,
    required this.subtitle,
    required this.actionLabel,
    this.onAction,
  });

  final bool done;
  final String title;
  final String subtitle;
  final String actionLabel;
  final VoidCallback? onAction;

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    return Container(
      margin: const EdgeInsets.only(bottom: 12),
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        color: colors.panel,
        borderRadius: BorderRadius.circular(18),
        border: Border.all(color: colors.ink.withValues(alpha: 0.08)),
      ),
      child: Row(
        children: [
          Icon(
            done ? Icons.check_circle_rounded : Icons.radio_button_unchecked,
            color: done ? colors.ok : colors.muted,
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(title, style: Theme.of(context).textTheme.titleMedium),
                const SizedBox(height: 2),
                Text(
                  subtitle,
                  style: Theme.of(context).textTheme.bodySmall?.copyWith(
                        color: colors.muted,
                      ),
                ),
              ],
            ),
          ),
          if (onAction != null)
            OutlinedButton(onPressed: onAction, child: Text(actionLabel)),
        ],
      ),
    );
  }
}
