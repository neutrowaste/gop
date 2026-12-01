import 'package:flutter/material.dart';

const Color navy800 = Color(0xFF0B1F3A);
const Color navy700 = Color(0xFF0F2C4A);
const Color navy600 = Color(0xFF163A61);
const Color navy200 = Color(0xFFB0C7DD);
const Color navy100 = Color(0xFFD6E2F0);
const Color navy50 = Color(0xFFEEF3F8);
const Color slate50 = Color(0xFFF8FAFC);
const Color slate100 = Color(0xFFF1F5F9);
const Color slate200 = Color(0xFFE2E8F0);
const Color slate300 = Color(0xFFCBD5E1);
const Color slate400 = Color(0xFF94A3B8);
const Color slate500 = Color(0xFF64748B);
const Color slate700 = Color(0xFF334155);
const Color slate800 = Color(0xFF1E293B);
const Color slate900 = Color(0xFF0F172A);
const Color rose50 = Color(0xFFFFF1F2);
const Color rose200 = Color(0xFFFECDD3);
const Color rose800 = Color(0xFF9F1239);
const Color emerald700 = Color(0xFF047857);
const Color emerald50 = Color(0xFFECFDF5);
const Color emerald200 = Color(0xFFA7F3D0);
const Color emerald800 = Color(0xFF065F46);
const Color amber50 = Color(0xFFFFFBEB);
const Color amber200 = Color(0xFFFDE68A);
const Color amber800 = Color(0xFF92400E);

const BorderRadius raioCartao = BorderRadius.all(Radius.circular(12));
const BorderRadius raioControle = BorderRadius.all(Radius.circular(8));

BoxDecoration decoracaoCartao({Color? borda}) {
  return BoxDecoration(
    color: Colors.white,
    borderRadius: raioCartao,
    border: Border.all(color: borda ?? slate200),
    boxShadow: const [
      BoxShadow(color: Color(0x0A0F172A), blurRadius: 2, offset: Offset(0, 1)),
    ],
  );
}

ThemeData buildGopTheme() {
  final scheme = ColorScheme.fromSeed(
    seedColor: navy800,
    primary: navy800,
    surface: Colors.white,
  );
  return ThemeData(
    useMaterial3: true,
    colorScheme: scheme,
    scaffoldBackgroundColor: slate50,
    appBarTheme: const AppBarTheme(
      backgroundColor: Colors.white,
      foregroundColor: slate900,
      surfaceTintColor: Colors.white,
      elevation: 0,
      scrolledUnderElevation: 0,
      centerTitle: false,
      shape: Border(bottom: BorderSide(color: slate200)),
      titleTextStyle: TextStyle(color: slate900, fontSize: 16, fontWeight: FontWeight.w600),
      iconTheme: IconThemeData(color: slate700),
    ),
    inputDecorationTheme: const InputDecorationTheme(
      filled: true,
      fillColor: Colors.white,
      isDense: true,
      contentPadding: EdgeInsets.symmetric(horizontal: 12, vertical: 12),
      hintStyle: TextStyle(color: slate400, fontSize: 14),
      labelStyle: TextStyle(color: slate500, fontSize: 14),
      border: OutlineInputBorder(
        borderRadius: raioControle,
        borderSide: BorderSide(color: slate300),
      ),
      enabledBorder: OutlineInputBorder(
        borderRadius: raioControle,
        borderSide: BorderSide(color: slate300),
      ),
      focusedBorder: OutlineInputBorder(
        borderRadius: raioControle,
        borderSide: BorderSide(color: navy600, width: 1.4),
      ),
    ),
    filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(
        backgroundColor: navy800,
        foregroundColor: Colors.white,
        disabledBackgroundColor: const Color(0x990B1F3A),
        minimumSize: const Size.fromHeight(44),
        shape: const RoundedRectangleBorder(borderRadius: raioControle),
        textStyle: const TextStyle(fontWeight: FontWeight.w600, fontSize: 14),
      ),
    ),
    outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
        foregroundColor: slate700,
        backgroundColor: Colors.white,
        minimumSize: const Size.fromHeight(44),
        side: const BorderSide(color: slate300),
        shape: const RoundedRectangleBorder(borderRadius: raioControle),
        textStyle: const TextStyle(fontWeight: FontWeight.w500, fontSize: 14),
      ),
    ),
    dialogTheme: const DialogThemeData(
      backgroundColor: Colors.white,
      shape: RoundedRectangleBorder(borderRadius: raioCartao),
    ),
  );
}
