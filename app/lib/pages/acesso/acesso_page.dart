import 'package:flutter/material.dart';

import '../../components/chrome_gop.dart';
import '../../services/sessao_controller.dart';

class SemAcessoPage extends StatelessWidget {
  const SemAcessoPage({super.key, required this.sessao});

  final SessaoController sessao;

  @override
  Widget build(BuildContext context) {
    final nome = sessao.sessao?.nome ?? '';
    return Scaffold(
      appBar: const GopAppBar(),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
        children: [
          CabecalhoPagina(
            olho: 'Acesso',
            titulo: nome.isEmpty ? 'Sem acesso às ocorrências' : '$nome, este usuário não trata ocorrências',
            subtitulo:
                'Peça ao administrador da empresa para liberar o menu Ocorrências. O app de campo usa o mesmo acesso do painel.',
          ),
          const SizedBox(height: 20),
          OutlinedButton(onPressed: sessao.sair, child: const Text('Sair')),
        ],
      ),
    );
  }
}

class PermissoesPage extends StatelessWidget {
  const PermissoesPage({super.key, required this.sessao});

  final SessaoController sessao;

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: const GopAppBar(),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
        children: [
          CabecalhoPagina(
            olho: 'Acesso',
            titulo: 'Não foi possível verificar o acesso',
            subtitulo: sessao.erroPermissoes ?? 'Falha ao consultar a API.',
          ),
          const SizedBox(height: 20),
          FilledButton(onPressed: sessao.carregarPermissoes, child: const Text('Tentar de novo')),
          const SizedBox(height: 8),
          OutlinedButton(onPressed: sessao.sair, child: const Text('Sair')),
        ],
      ),
    );
  }
}
