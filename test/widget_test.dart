import 'package:flutter_test/flutter_test.dart';

import 'package:antitheft/main.dart';

void main() {
  testWidgets('GuardShot app builds', (tester) async {
    await tester.pumpWidget(const GuardShotApp());
    expect(find.textContaining('GuardShot'), findsWidgets);
  });
}
