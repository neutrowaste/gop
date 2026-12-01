import 'package:flutter/material.dart';
import 'package:flutter_localizations/flutter_localizations.dart';
import 'package:go_router/go_router.dart';

import 'guards/auth_guard.dart';
import 'pages/acesso/acesso_page.dart';
import 'pages/login/login_page.dart';
import 'pages/modulos/modulos_page.dart';
import 'pages/ocorrencias/ocorrencia_detail_page.dart';
import 'pages/ocorrencias/ocorrencias_list_page.dart';
import 'pages/papeleiras/papeleiras_page.dart';
import 'services/api_client.dart';
import 'services/mapa_service.dart';
import 'services/ocorrencia_service.dart';
import 'services/sessao_controller.dart';
import 'theme/gop_theme.dart';

class GopCampoApp extends StatefulWidget {
  const GopCampoApp({super.key, required this.sessao, required this.api});

  final SessaoController sessao;
  final ApiClient api;

  @override
  State<GopCampoApp> createState() => _GopCampoAppState();
}

class _GopCampoAppState extends State<GopCampoApp> {
  late final OcorrenciaService _ocorrencias = OcorrenciaService(widget.api);
  late final MapaService _mapa = MapaService(widget.api);
  late final GoRouter _router = GoRouter(
    initialLocation: '/modulos',
    refreshListenable: widget.sessao,
    redirect: (context, state) => redirecionarSessao(
      autenticado: widget.sessao.autenticado,
      bloquearPorPermissoes: widget.sessao.bloquearPorPermissoes,
      temOcorrencias: widget.sessao.temOcorrencias,
      location: state.uri.path,
    ),
    routes: [
      GoRoute(
        path: '/login',
        builder: (context, state) => LoginPage(sessao: widget.sessao),
      ),
      GoRoute(
        path: '/sem-acesso',
        builder: (context, state) => SemAcessoPage(sessao: widget.sessao),
      ),
      GoRoute(
        path: '/permissoes',
        builder: (context, state) => PermissoesPage(sessao: widget.sessao),
      ),
      GoRoute(
        path: '/modulos',
        builder: (context, state) => ModulosPage(sessao: widget.sessao),
      ),
      GoRoute(
        path: '/papeleiras',
        builder: (context, state) => const PapeleirasPage(),
      ),
      GoRoute(
        path: '/ocorrencias',
        builder: (context, state) => OcorrenciasListPage(
          sessao: widget.sessao,
          ocorrencias: _ocorrencias,
        ),
        routes: [
          GoRoute(
            path: ':id',
            builder: (context, state) {
              final id = int.tryParse(state.pathParameters['id'] ?? '');
              if (id == null) {
                return const Scaffold(body: Center(child: Text('Ocorrência inválida')));
              }
              return OcorrenciaDetailPage(
                ocorrencias: _ocorrencias,
                mapa: _mapa,
                id: id,
              );
            },
          ),
        ],
      ),
    ],
  );

  @override
  void dispose() {
    _router.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return MaterialApp.router(
      title: 'GOP Campo',
      theme: buildGopTheme(),
      locale: const Locale('pt', 'BR'),
      supportedLocales: const [Locale('pt', 'BR')],
      localizationsDelegates: const [
        GlobalMaterialLocalizations.delegate,
        GlobalWidgetsLocalizations.delegate,
        GlobalCupertinoLocalizations.delegate,
      ],
      routerConfig: _router,
    );
  }
}
