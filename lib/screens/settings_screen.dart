import 'package:flutter/material.dart';

import '../services/guardshot_bridge.dart';
import '../theme/app_theme.dart';

class SettingsScreen extends StatefulWidget {
  const SettingsScreen({super.key});

  @override
  State<SettingsScreen> createState() => _SettingsScreenState();
}

class _SettingsScreenState extends State<SettingsScreen> {
  final _bridge = GuardShotBridge.instance;
  final _emailCtrl = TextEditingController();
  final _passwordCtrl = TextEditingController();

  int _threshold = 1;
  bool _emailEnabled = false;
  bool _loading = true;
  bool _saving = false;
  bool _hasSmtpPassword = false;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _emailCtrl.dispose();
    _passwordCtrl.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    final settings = await _bridge.getSettings();
    if (!mounted) return;
    setState(() {
      _threshold = settings.failThreshold;
      _emailEnabled = settings.emailEnabled;
      _emailCtrl.text = settings.alertEmail;
      _hasSmtpPassword = settings.hasSmtpPassword;
      _loading = false;
    });
  }

  Future<void> _save() async {
    setState(() => _saving = true);
    await _bridge.saveSettings(
      failThreshold: _threshold,
      alertEmail: _emailCtrl.text.trim(),
      emailEnabled: _emailEnabled,
      smtpPassword: _passwordCtrl.text.trim().isEmpty
          ? null
          : _passwordCtrl.text.trim(),
    );
    if (!mounted) return;
    setState(() {
      _saving = false;
      if (_passwordCtrl.text.trim().isNotEmpty) {
        _hasSmtpPassword = true;
        _passwordCtrl.clear();
      }
    });
    ScaffoldMessenger.of(context).showSnackBar(
      const SnackBar(content: Text('Settings saved')),
    );
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;

    return Scaffold(
      appBar: AppBar(title: const Text('Settings')),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : ListView(
              padding: const EdgeInsets.fromLTRB(20, 8, 20, 32),
              children: [
                Text('Capture', style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 8),
                Text(
                  'Trigger after this many failed unlocks',
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: colors.muted,
                      ),
                ),
                Slider(
                  value: _threshold.toDouble(),
                  min: 1,
                  max: 5,
                  divisions: 4,
                  label: '$_threshold',
                  onChanged: (v) => setState(() => _threshold = v.round()),
                ),
                const SizedBox(height: 20),
                Text('Email alerts (optional)', style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 8),
                Text(
                  'Sends the photo from your Gmail to yourself using an App Password. '
                  'Leave this off if you only want the local timeline.',
                  style: Theme.of(context).textTheme.bodyMedium?.copyWith(
                        color: colors.muted,
                        height: 1.4,
                      ),
                ),
                const SizedBox(height: 12),
                SwitchListTile(
                  contentPadding: EdgeInsets.zero,
                  title: const Text('Send email on capture'),
                  value: _emailEnabled,
                  onChanged: (v) => setState(() => _emailEnabled = v),
                ),
                TextField(
                  controller: _emailCtrl,
                  keyboardType: TextInputType.emailAddress,
                  decoration: const InputDecoration(
                    labelText: 'Gmail address',
                    border: OutlineInputBorder(),
                  ),
                ),
                const SizedBox(height: 12),
                TextField(
                  controller: _passwordCtrl,
                  obscureText: true,
                  decoration: InputDecoration(
                    labelText: _hasSmtpPassword
                        ? 'App password (leave blank to keep current)'
                        : 'Gmail App Password',
                    border: const OutlineInputBorder(),
                    helperText:
                        'Google Account → Security → App passwords',
                  ),
                ),
                const SizedBox(height: 28),
                FilledButton(
                  onPressed: _saving ? null : _save,
                  child: Text(_saving ? 'Saving…' : 'Save settings'),
                ),
                const SizedBox(height: 24),
                OutlinedButton(
                  onPressed: () async {
                    final ok = await showDialog<bool>(
                      context: context,
                      builder: (context) => AlertDialog(
                        title: const Text('Remove device admin?'),
                        content: const Text(
                          'This turns off failed-unlock detection until you enable it again.',
                        ),
                        actions: [
                          TextButton(
                            onPressed: () => Navigator.pop(context, false),
                            child: const Text('Cancel'),
                          ),
                          FilledButton(
                            onPressed: () => Navigator.pop(context, true),
                            child: const Text('Remove'),
                          ),
                        ],
                      ),
                    );
                    if (ok == true) {
                      await _bridge.removeDeviceAdmin();
                      if (context.mounted) Navigator.pop(context);
                    }
                  },
                  child: const Text('Remove device admin'),
                ),
              ],
            ),
    );
  }
}
