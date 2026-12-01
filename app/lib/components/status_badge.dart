import 'package:flutter/material.dart';

import '../models/ocorrencia.dart';
import '../theme/gop_theme.dart';

class GopBadge extends StatelessWidget {
  const GopBadge({
    super.key,
    required this.rotulo,
    required this.fundo,
    required this.texto,
  });

  final String rotulo;
  final Color fundo;
  final Color texto;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 4),
      decoration: BoxDecoration(color: fundo, borderRadius: BorderRadius.circular(999)),
      child: Text(
        rotulo,
        style: TextStyle(color: texto, fontSize: 12, fontWeight: FontWeight.w500),
      ),
    );
  }
}

class BadgeStatus extends StatelessWidget {
  const BadgeStatus(this.status, {super.key});

  final String status;

  @override
  Widget build(BuildContext context) {
    final (fundo, texto) = switch (status) {
      statusAberta => (amber50, amber800),
      statusJustificada => (navy50, navy700),
      statusResolvida => (emerald50, emerald700),
      _ => (slate100, slate700),
    };
    return GopBadge(rotulo: rotuloStatusOcorrencia(status), fundo: fundo, texto: texto);
  }
}

class BadgeTipo extends StatelessWidget {
  const BadgeTipo(this.tipo, {super.key});

  final String tipo;

  @override
  Widget build(BuildContext context) {
    final gps = tipo == tipoGpsSilencioso;
    return GopBadge(
      rotulo: rotuloTipoOcorrencia(tipo),
      fundo: gps ? amber50 : navy50,
      texto: gps ? amber800 : navy700,
    );
  }
}
