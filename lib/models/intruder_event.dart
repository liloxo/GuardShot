class IntruderEvent {
  const IntruderEvent({
    required this.id,
    required this.timestampMs,
    required this.photoPath,
    required this.trigger,
    this.latitude,
    this.longitude,
    this.address,
  });

  final String id;
  final int timestampMs;
  final String photoPath;
  final String trigger;
  final double? latitude;
  final double? longitude;
  final String? address;

  DateTime get timestamp =>
      DateTime.fromMillisecondsSinceEpoch(timestampMs);

  bool get hasLocation => latitude != null && longitude != null;

  factory IntruderEvent.fromMap(Map<dynamic, dynamic> map) {
    return IntruderEvent(
      id: map['id'] as String,
      timestampMs: (map['timestampMs'] as num).toInt(),
      photoPath: map['photoPath'] as String,
      trigger: (map['trigger'] as String?) ?? 'failed_unlock',
      latitude: (map['latitude'] as num?)?.toDouble(),
      longitude: (map['longitude'] as num?)?.toDouble(),
      address: map['address'] as String?,
    );
  }
}
