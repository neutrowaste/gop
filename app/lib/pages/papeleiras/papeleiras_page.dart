import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../components/chrome_gop.dart';
import '../../models/modulo_campo.dart';
import '../../theme/gop_theme.dart';

class PapeleirasPage extends StatelessWidget {
  const PapeleirasPage({super.key});

  @override
  Widget build(BuildContext context) {
    final modulo = moduloCampoPorCodigo('PAPELEIRAS');
    return Scaffold(
      appBar: GopAppBar(
        titulo: 'GOP',
        onVoltar: () => context.canPop() ? context.pop() : context.go('/modulos'),
      ),
      body: ListView(
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
        children: [
          CabecalhoPagina(
            olho: modulo.titulo,
            titulo: 'Em preparação',
            subtitulo: modulo.foco,
          ),
          const SizedBox(height: 16),
          const CartaoGop(
            child: Text(
              'A vistoria de papeleiras entra numa próxima etapa: demandas do dia, mapa, QR Code, checklist, higienização e foto. A varrição já pode ser tratada neste app.',
              style: TextStyle(color: slate800, fontSize: 14, height: 1.45),
            ),
          ),
        ],
      ),
    );
  }
}
