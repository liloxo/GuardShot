import 'dart:io';

import 'package:flutter/material.dart';
import 'package:intl/intl.dart';
import 'package:url_launcher/url_launcher.dart';

import '../models/intruder_event.dart';
import '../services/guardshot_bridge.dart';
import '../theme/app_theme.dart';

class EventsScreen extends StatefulWidget {
  const EventsScreen({super.key});

  @override
  State<EventsScreen> createState() => _EventsScreenState();
}

class _EventsScreenState extends State<EventsScreen> {
  final _bridge = GuardShotBridge.instance;
  List<IntruderEvent> _events = const [];
  bool _loading = true;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final events = await _bridge.getEvents();
    if (!mounted) return;
    setState(() {
      _events = events;
      _loading = false;
    });
  }

  Future<void> _clearAll() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Clear all evidence?'),
        content: const Text('This permanently deletes saved photos and events.'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancel')),
          FilledButton(onPressed: () => Navigator.pop(context, true), child: const Text('Delete')),
        ],
      ),
    );
    if (ok != true) return;
    await _bridge.clearEvents();
    await _load();
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    return Scaffold(
      appBar: AppBar(
        title: const Text('Timeline'),
        actions: [
          if (_events.isNotEmpty)
            IconButton(
              tooltip: 'Clear all',
              onPressed: _clearAll,
              icon: const Icon(Icons.delete_outline_rounded),
            ),
        ],
      ),
      body: _loading
          ? const Center(child: CircularProgressIndicator())
          : _events.isEmpty
              ? Center(
                  child: Padding(
                    padding: const EdgeInsets.all(32),
                    child: Text(
                      'No intruder captures yet.\nUse Test capture on the home screen, or enter a wrong PIN after arming protection.',
                      textAlign: TextAlign.center,
                      style: Theme.of(context).textTheme.bodyLarge?.copyWith(
                            color: colors.muted,
                            height: 1.45,
                          ),
                    ),
                  ),
                )
              : RefreshIndicator(
                  onRefresh: _load,
                  child: ListView.separated(
                    padding: const EdgeInsets.fromLTRB(16, 8, 16, 32),
                    itemCount: _events.length,
                    separatorBuilder: (_, _) => const SizedBox(height: 12),
                    itemBuilder: (context, index) {
                      final event = _events[index];
                      return _EventCard(
                        event: event,
                        onOpen: () => Navigator.of(context).push(
                          MaterialPageRoute(
                            builder: (_) => EventDetailScreen(event: event),
                          ),
                        ),
                        onDeleted: () async {
                          await _bridge.deleteEvent(event.id);
                          await _load();
                        },
                      );
                    },
                  ),
                ),
    );
  }
}

class _EventCard extends StatelessWidget {
  const _EventCard({
    required this.event,
    required this.onOpen,
    required this.onDeleted,
  });

  final IntruderEvent event;
  final VoidCallback onOpen;
  final VoidCallback onDeleted;

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    final when = DateFormat('MMM d · HH:mm:ss').format(event.timestamp);
    final file = File(event.photoPath);

    return Material(
      color: colors.panel,
      borderRadius: BorderRadius.circular(18),
      child: InkWell(
        onTap: onOpen,
        borderRadius: BorderRadius.circular(18),
        child: Container(
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(18),
            border: Border.all(color: colors.ink.withValues(alpha: 0.08)),
          ),
          child: Row(
            children: [
              ClipRRect(
                borderRadius: const BorderRadius.horizontal(left: Radius.circular(18)),
                child: SizedBox(
                  width: 96,
                  height: 96,
                  child: file.existsSync()
                      ? Image.file(file, fit: BoxFit.cover)
                      : ColoredBox(
                          color: colors.paper,
                          child: Icon(Icons.broken_image_outlined, color: colors.muted),
                        ),
                ),
              ),
              Expanded(
                child: Padding(
                  padding: const EdgeInsets.fromLTRB(14, 12, 8, 12),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(when, style: Theme.of(context).textTheme.titleMedium),
                      const SizedBox(height: 4),
                      Text(
                        event.address ??
                            (event.hasLocation
                                ? '${event.latitude!.toStringAsFixed(4)}, ${event.longitude!.toStringAsFixed(4)}'
                                : 'No location'),
                        maxLines: 2,
                        overflow: TextOverflow.ellipsis,
                        style: Theme.of(context).textTheme.bodySmall?.copyWith(
                              color: colors.muted,
                            ),
                      ),
                      const SizedBox(height: 6),
                      Text(
                        event.trigger == 'manual_test' ? 'Test capture' : 'Failed unlock',
                        style: Theme.of(context).textTheme.labelMedium?.copyWith(
                              color: colors.accent,
                            ),
                      ),
                    ],
                  ),
                ),
              ),
              IconButton(
                onPressed: onDeleted,
                icon: Icon(Icons.close_rounded, color: colors.muted),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

class EventDetailScreen extends StatelessWidget {
  const EventDetailScreen({super.key, required this.event});

  final IntruderEvent event;

  Future<void> _openMaps(IntruderEvent event) async {
    if (!event.hasLocation) return;
    final uri = Uri.parse(
      'https://maps.google.com/?q=${event.latitude},${event.longitude}',
    );
    await launchUrl(uri, mode: LaunchMode.externalApplication);
  }

  @override
  Widget build(BuildContext context) {
    final colors = context.guardColors;
    final file = File(event.photoPath);
    final when = DateFormat('EEEE, MMM d yyyy · HH:mm:ss').format(event.timestamp);

    return Scaffold(
      appBar: AppBar(title: const Text('Evidence')),
      body: ListView(
        children: [
          AspectRatio(
            aspectRatio: 3 / 4,
            child: file.existsSync()
                ? Image.file(file, fit: BoxFit.cover)
                : ColoredBox(
                    color: colors.paper,
                    child: Icon(Icons.broken_image_outlined, size: 48, color: colors.muted),
                  ),
          ),
          Padding(
            padding: const EdgeInsets.all(20),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(when, style: Theme.of(context).textTheme.titleLarge),
                const SizedBox(height: 12),
                Text(
                  event.address ?? 'Address unavailable',
                  style: Theme.of(context).textTheme.bodyLarge?.copyWith(
                        color: colors.muted,
                      ),
                ),
                if (event.hasLocation) ...[
                  const SizedBox(height: 8),
                  Text(
                    '${event.latitude}, ${event.longitude}',
                    style: Theme.of(context).textTheme.bodySmall?.copyWith(
                          color: colors.muted,
                        ),
                  ),
                  const SizedBox(height: 16),
                  OutlinedButton.icon(
                    onPressed: () => _openMaps(event),
                    icon: const Icon(Icons.map_outlined),
                    label: const Text('Open in Maps'),
                  ),
                ],
              ],
            ),
          ),
        ],
      ),
    );
  }
}
