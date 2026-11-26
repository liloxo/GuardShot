import 'package:flutter/material.dart';
import 'package:google_fonts/google_fonts.dart';

class AppTheme {
  static const _ink = Color(0xFF132033);
  static const _paper = Color(0xFFF3F1EC);
  static const _panel = Color(0xFFFFFFFF);
  static const _accent = Color(0xFFC23B22);
  static const _ok = Color(0xFF1F6B4A);
  static const _muted = Color(0xFF5C6B7A);

  static ThemeData light() {
    final base = ThemeData(
      useMaterial3: true,
      brightness: Brightness.light,
      colorScheme: ColorScheme.fromSeed(
        seedColor: _accent,
        brightness: Brightness.light,
        primary: _accent,
        onPrimary: Colors.white,
        secondary: _ink,
        surface: _paper,
      ),
      scaffoldBackgroundColor: _paper,
    );

    final display = GoogleFonts.frauncesTextTheme(base.textTheme).apply(
      bodyColor: _ink,
      displayColor: _ink,
    );
    final body = GoogleFonts.manropeTextTheme(base.textTheme).apply(
      bodyColor: _ink,
      displayColor: _ink,
    );

    return base.copyWith(
      textTheme: body.copyWith(
        displayLarge: display.displayLarge?.copyWith(fontWeight: FontWeight.w600),
        displayMedium: display.displayMedium?.copyWith(fontWeight: FontWeight.w600),
        headlineLarge: display.headlineLarge?.copyWith(fontWeight: FontWeight.w600),
        headlineMedium: display.headlineMedium?.copyWith(fontWeight: FontWeight.w600),
        headlineSmall: display.headlineSmall?.copyWith(fontWeight: FontWeight.w600),
        titleLarge: display.titleLarge?.copyWith(fontWeight: FontWeight.w600),
      ),
      appBarTheme: AppBarTheme(
        backgroundColor: _paper,
        foregroundColor: _ink,
        elevation: 0,
        centerTitle: false,
        titleTextStyle: GoogleFonts.fraunces(
          fontSize: 22,
          fontWeight: FontWeight.w600,
          color: _ink,
        ),
      ),
      cardTheme: CardThemeData(
        color: _panel,
        elevation: 0,
        shape: RoundedRectangleBorder(
          borderRadius: BorderRadius.circular(18),
          side: BorderSide(color: _ink.withValues(alpha: 0.08)),
        ),
      ),
      filledButtonTheme: FilledButtonThemeData(
        style: FilledButton.styleFrom(
          backgroundColor: _accent,
          foregroundColor: Colors.white,
          padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
          textStyle: GoogleFonts.manrope(fontWeight: FontWeight.w700),
        ),
      ),
      outlinedButtonTheme: OutlinedButtonThemeData(
        style: OutlinedButton.styleFrom(
          foregroundColor: _ink,
          padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 14),
          side: BorderSide(color: _ink.withValues(alpha: 0.2)),
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
        ),
      ),
      switchTheme: SwitchThemeData(
        thumbColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) return _ok;
          return _muted;
        }),
        trackColor: WidgetStateProperty.resolveWith((states) {
          if (states.contains(WidgetState.selected)) {
            return _ok.withValues(alpha: 0.35);
          }
          return _muted.withValues(alpha: 0.25);
        }),
      ),
      dividerColor: _ink.withValues(alpha: 0.08),
      extensions: const [
        GuardColors(ink: _ink, paper: _paper, panel: _panel, accent: _accent, ok: _ok, muted: _muted),
      ],
    );
  }
}

@immutable
class GuardColors extends ThemeExtension<GuardColors> {
  const GuardColors({
    required this.ink,
    required this.paper,
    required this.panel,
    required this.accent,
    required this.ok,
    required this.muted,
  });

  final Color ink;
  final Color paper;
  final Color panel;
  final Color accent;
  final Color ok;
  final Color muted;

  @override
  GuardColors copyWith({
    Color? ink,
    Color? paper,
    Color? panel,
    Color? accent,
    Color? ok,
    Color? muted,
  }) {
    return GuardColors(
      ink: ink ?? this.ink,
      paper: paper ?? this.paper,
      panel: panel ?? this.panel,
      accent: accent ?? this.accent,
      ok: ok ?? this.ok,
      muted: muted ?? this.muted,
    );
  }

  @override
  GuardColors lerp(ThemeExtension<GuardColors>? other, double t) {
    if (other is! GuardColors) return this;
    return GuardColors(
      ink: Color.lerp(ink, other.ink, t)!,
      paper: Color.lerp(paper, other.paper, t)!,
      panel: Color.lerp(panel, other.panel, t)!,
      accent: Color.lerp(accent, other.accent, t)!,
      ok: Color.lerp(ok, other.ok, t)!,
      muted: Color.lerp(muted, other.muted, t)!,
    );
  }
}

extension GuardColorsX on BuildContext {
  GuardColors get guardColors =>
      Theme.of(this).extension<GuardColors>() ??
      const GuardColors(
        ink: Color(0xFF132033),
        paper: Color(0xFFF3F1EC),
        panel: Color(0xFFFFFFFF),
        accent: Color(0xFFC23B22),
        ok: Color(0xFF1F6B4A),
        muted: Color(0xFF5C6B7A),
      );
}
