import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:gop_campo/pages/login/login_page.dart';
import 'package:gop_campo/services/armazenamento_sessao.dart';
import 'package:gop_campo/services/sessao_controller.dart';

void main() {
  testWidgets('login pede e-mail e senha', (tester) async {
    final sessao = SessaoController(armazenamento: _Memoria());
    await tester.pumpWidget(MaterialApp(home: LoginPage(sessao: sessao)));

    expect(find.text('Entrar'), findsOneWidget);
    expect(find.text('Email'), findsOneWidget);
    expect(find.text('Senha'), findsOneWidget);
  });
}

class _Memoria implements ArmazenamentoSessao {
  String? valor;

  @override
  Future<void> apagar() async => valor = null;

  @override
  Future<void> gravar(String valor) async => this.valor = valor;

  @override
  Future<String?> ler() async => valor;
}
