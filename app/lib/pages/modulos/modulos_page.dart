import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../components/chrome_gop.dart';
import '../../models/modulo_campo.dart';
import '../../services/sessao_controller.dart';
import '../../theme/gop_theme.dart';

class ModulosPage extends StatelessWidget {
  const ModulosPage({super.key, required this.sessao});

  final SessaoController sessao;

  Future<void> _sair(BuildContext context) async {
    final confirmar = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Sair da conta?'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          TextButton(onPressed: () => Navigator.pop(context, true), child: const Text('Sair')),
        ],
      ),
    );
    if (confirmar == true) await sessao.sair();
  }

  @override
  Widget build(BuildContext context) {
    final empresa = sessao.sessao?.empresaNome;
    final nome = sessao.sessao?.nome.trim() ?? '';
    return Scaffold(
      appBar: GopAppBar(
        titulo: (empresa == null || empresa.isEmpty) ? 'GOP' : empresa,
        acoes: [
          IconButton(tooltip: 'Sair', onPressed: () => _sair(context), icon: const Icon(Icons.logout)),
        ],
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
        children: [
          CabecalhoPagina(
            olho: 'App de campo',
            titulo: 'Módulos',
            subtitulo: nome.isEmpty
                ? 'Escolha o trabalho do dia. Histórico, indicadores e o mapa da operação ficam no painel web.'
                : '$nome, escolha o trabalho do dia. Histórico e o mapa da operação ficam no painel web.',
          ),
          const SizedBox(height: 20),
          ...modulosCampo.map(
            (modulo) => Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: _CartaoModulo(modulo: modulo, onTap: () => context.push(modulo.rota)),
            ),
          ),
        ],
      ),
    );
  }
}

class _CartaoModulo extends StatelessWidget {
  const _CartaoModulo({required this.modulo, required this.onTap});

  final ModuloCampo modulo;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.white,
      borderRadius: raioCartao,
      child: InkWell(
        borderRadius: raioCartao,
        onTap: onTap,
        child: Ink(
          decoration: decoracaoCartao(),
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Container(
                width: 40,
                height: 40,
                decoration: BoxDecoration(color: navy50, borderRadius: BorderRadius.circular(8)),
                child: Icon(modulo.icone, color: modulo.disponivel ? navy700 : slate400, size: 22),
              ),
              const SizedBox(width: 14),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Row(
                      children: [
                        Expanded(
                          child: Text(
                            modulo.titulo,
                            style: const TextStyle(fontSize: 15, fontWeight: FontWeight.w600, color: slate900),
                          ),
                        ),
                        if (!modulo.disponivel)
                          Container(
                            padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 3),
                            decoration: BoxDecoration(color: slate100, borderRadius: BorderRadius.circular(999)),
                            child: const Text(
                              'Em breve',
                              style: TextStyle(fontSize: 11, fontWeight: FontWeight.w500, color: slate500),
                            ),
                          ),
                      ],
                    ),
                    const SizedBox(height: 4),
                    Text(modulo.resumo, style: const TextStyle(color: slate500, fontSize: 13, height: 1.35)),
                  ],
                ),
              ),
              const SizedBox(width: 8),
              const Icon(Icons.chevron_right, color: slate400, size: 20),
            ],
          ),
        ),
      ),
    );
  }
}
