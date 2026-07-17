import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'theme/app_theme.dart';
import 'features/auth/auth_page.dart';
import 'features/dashboard/home_page.dart';
import 'features/biblioteca/biblioteca_page.dart';
import 'features/chat/chat_page.dart';
import 'features/admin/admin_page.dart';

void main() {
  runApp(const ProviderScope(child: DocuMaintApp()));
}

class DocuMaintApp extends StatelessWidget {
  const DocuMaintApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Lumina',
      debugShowCheckedModeBanner: false,
      theme: AppTheme.lightTheme,
      home: const AuthPage(),
      routes: {
        '/home': (_) => const HomePage(),
        '/biblioteca': (_) => const BibliotecaPage(),
        '/chat': (_) => const ChatPage(),
        '/admin': (_) => const AdminPage(),
      },
    );
  }
}
