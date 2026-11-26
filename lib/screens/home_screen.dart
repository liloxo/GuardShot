import 'dart:io';

import 'package:flutter/material.dart';
import 'package:permission_handler/permission_handler.dart';

import '../services/guardshot_bridge.dart';
import '../theme/app_theme.dart';
import 'events_screen.dart';
import 'settings_screen.dart';
import 'setup_screen.dart';

class HomeScreen extends StatefulWidget {
  const HomeScreen({super.key});

  @override
  State<HomeScreen> createState() => _HomeScreenState();
}

class _HomeScreenState extends State<HomeScreen> with WidgetsBindingObserver {
  final _bridge = GuardShotBridge.instance;
  GuardShotSettings? _settings;
  int _eventCount = 0;
  bool _loading = true;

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
    if (!_bridge.isAndroid) {
      setState(() {
        _loading = false;
        _settings = null;
      });
      return;
    }
    final settings = await _bridge.getSettings();
    final events = await _bridge.getEvents();
    if (!mounted) return;
    setState(() {
      _settings = settings;
      _eventCount = events.length;
      _loading = false;
    });
  }

  Future<void> _toggleProtection(bool value) async {
    if (value) {
      final perms = await [
        Permission.camera,
        Permission.locationWhenInUse,
        Permission.notification,
      ].request();
      final denied = perms.values.any((s) => s.isDenied || s.isPermanentlyDenied);
      if (denied && mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Camera, location, and notifications are required.'),
          ),
        );
      }
    }
    await _bridge.setProtectionEnabled(value);
    await _refresh();
  }

  bool get _armed =>
      (_settings?.protectionEnabled ?? false) &&
      (_settings?.deviceAdminActive ?? false);

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;

    if (!Platform.isAndroid) {
      return Scaffold(
        body: Center(
          child: Padding(
            padding: const EdgeInsets.all(32),
            child: Text(
              'GuardShot needs Android.\nFailed-unlock detection is not available on iOS.',
              textAlign: TextAlign.center,
              style: Theme.of(context).textTheme.titleMedium,
            ),
          ),
        ),
      );
    }

    return Scaffold(
      appBar: AppBar(
        title: const Text('GuardShot'),
        actions: [
          IconButton(
            tooltip: 'Settings',
            onPressed: () async {
              await Navigator.of(context).push(
                MaterialPageRoute(builder: (_) => const SettingsScreen()),
              );
              _refresh();
            },
            icon: const Icon(Icons.tune_rounded),
          ),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : RefreshIndicator(
              onRefresh: _refresh,
              child: ListView(
                padding: const EdgeInsets.fromLTRB(20, 8, 20, 32),
                children: [
                  _HeroStatus(
                    armed: _armed,
                    onToggle: _toggleProtection,
                    colors: colors,
                  ),
                  const SizedBox(height: 20),
                  if (!(_settings?.deviceAdminActive ?? false) ||
                      (_settings?.batteryOptimized ?? false))
                    _SetupBanner(
                      onTap: () async {
                        await Navigator.of(context).push(
                          MaterialPageRoute(builder: (_) => const SetupScreen()),
                        );
                        _refresh();
                      },
                    ),
                  const SizedBox(height: 12),
                  _QuickTile(
                    icon: Icons.photo_library_outlined,
                    title: 'Intruder timeline',
                    subtitle: _eventCount == 0
                        ? 'No captures yet'
                        : '$_eventCount saved attempt${_eventCount == 1 ? '' : 's'}',
                    onTap: () async {
                      await Navigator.of(context).push(
                        MaterialPageRoute(builder: (_) => const EventsScreen()),
                      );
                      _refresh();
                    },
                  ),
                  const SizedBox(height: 10),
                  _QuickTile(
                    icon: Icons.camera_front_outlined,
                    title: 'Test capture',
                    subtitle: 'Take a selfie now to verify the camera works',
                    onTap: () async {
                      await _bridge.testCapture();
                      if (!context.mounted) return;
                      ScaffoldMessenger.of(context).showSnackBar(
                        const SnackBar(
                          content: Text(
                            'Capture started — check the timeline in a few seconds.',
                          ),
                        ),
                      );
                      await Future<void>.delayed(const Duration(seconds: 3));
                      _refresh();
                    },
                  ),
                  const SizedBox(height: 28),
                  Text(
                    'How it works',
                    style: Theme.of(context).textTheme.titleLarge,
                  ),
                  const SizedBox(height: 8),
                  Text(
                    'When someone enters the wrong PIN, password, or pattern, '
                    'GuardShot quietly snaps a front-camera photo, stamps GPS if available, '
                    'and saves it here. Email alerts are optional.',
                    style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                          color: colors.muted,
                          height: 1.45,
                        ),
                  ),
                  const SizedBox(height: 16),
                  Text(
                    'Wrong fingerprint/face never triggers capture — Android does not report those. '
                    'Use the PIN/pattern keypad and enter at least 4 wrong digits.',
                    style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          color: colors.muted,
                          height: 1.4,
                        ),
                  ),
                ],
              ),
            ),
    );
  }
}

class _HeroStatus extends StatelessWidget {
  const _HeroStatus({
    required this.armed,
    required this.onToggle,
    required this.colors,
  });

  final bool armed;
  final ValueChanged<bool> onToggle;
  final GuardColors colors;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(22),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(24),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: armed
              ? [const Color(0xFF1F6B4A), const Color(0xFF163A2C)]
              : [const Color(0xFF2A3340), const Color(0xFF132033)],
        ),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            armed ? 'PROTECTED' : 'DISARMED',
            style: Theme.of(context).textTheme.labelLarge?.copyWith(
                  color: Colors.white.withValues(alpha: 0.75),
                  letterSpacing: 1.4,
                ),
          ),
          const SizedBox(height: 8),
          Text(
            armed ? 'Watching for failed unlocks' : 'Protection is off',
            style: Theme.of(context).textTheme.headlineSmall?.copyWith(
                  color: Colors.white,
                  fontWeight: FontWeight.w600,
                ),
          ),
          const SizedBox(height: 18),
          Row(
            children: [
              Expanded(
                child: Text(
                  armed
                      ? 'Wrong PIN/pattern will trigger a selfie + location stamp.'
                      : 'Turn on protection after finishing setup.',
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: Colors.white.withValues(alpha: 0.82),
                        height: 1.35,
                      ),
                ),
              ),
              const SizedBox(width: 12),
              Switch(value: armed, onChanged: onToggle),
            ],
          ),
        ],
      ),
    );
  }
}

class _SetupBanner extends StatelessWidget {
  const _SetupBanner({required this.onTap});

  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    return Material(
      color: colors.accent.withValues(alpha: 0.08),
      borderRadius: BorderRadius.circular(16),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(16),
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Icon(Icons.shield_moon_outlined, color: colors.accent),
              const SizedBox(width: 12),
              Expanded(
                child: Text(
                  'Finish setup — device admin & battery exemption',
                  style: Theme.of(context).textTheme.titleSmall?.copyWith(
                        color: colors.accent,
                      ),
                ),
              ),
              Icon(Icons.chevron_right_rounded, color: colors.accent),
            ],
          ),
        ),
      ),
    );
  }
}

class _QuickTile extends StatelessWidget {
  const _QuickTile({
    required this.icon,
    required this.title,
    required this.subtitle,
    required this.onTap,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    return Material(
      color: colors.panel,
      borderRadius: BorderRadius.circular(18),
      child: InkWell(
        onTap: onTap,
        borderRadius: BorderRadius.circular(18),
        child: Container(
          padding: const EdgeInsets.all(16),
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: colors.ink.withValues(alpha: 0.08)),
          ),
          child: Row(
            children: [
              Container(
                width: 44,
                height: 44,
                decoration: BoxDecoration(
                  color: colors.paper,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Icon(icon, color: colors.ink),
              ),
              const SizedBox(width: 14),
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
              Icon(Icons.chevron_right_rounded, color: colors.muted),
            ],
          ),
        ),
      ),
    );
  }
}
