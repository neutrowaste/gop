import 'package:flutter/material.dart';

import '../formatacao.dart';
import '../models/ocorrencia.dart';
import '../theme/gop_theme.dart';
import 'status_badge.dart';

class OcorrenciaCard extends StatelessWidget {
  const OcorrenciaCard({super.key, required this.ocorrencia, required this.onTap});

  final Ocorrencia ocorrencia;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final equipe = ocorrencia.colaboradoresNomes.trim().isEmpty ? '—' : ocorrencia.colaboradoresNomes;
    return Material(
      color: Colors.white,
      borderRadius: raioCartao,
      child: InkWell(
        borderRadius: raioCartao,
        onTap: onTap,
        child: Ink(
          decoration: decoracaoCartao(),
          padding: const EdgeInsets.fromLTRB(16, 14, 8, 14),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Wrap(
                      spacing: 8,
                      runSpacing: 8,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        BadgeTipo(ocorrencia.tipo),
                        BadgeStatus(ocorrencia.status),
                      ],
                    ),
                    const SizedBox(height: 10),
                    Text(
                      ocorrencia.descricao,
                      style: const TextStyle(color: slate800, fontSize: 14, height: 1.4),
                    ),
                    const SizedBox(height: 8),
                    Text(
                      '${formatarDataIso(ocorrencia.escalaData)} · ${ocorrencia.setorNome}',
                      style: const TextStyle(color: slate500, fontSize: 13),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      '$equipe · ${ocorrencia.equipamentoCodigo}',
                      style: const TextStyle(color: slate500, fontSize: 13),
                    ),
                    const SizedBox(height: 2),
                    Text(
                      formatarDataHora(ocorrencia.detectadaEm),
                      style: const TextStyle(color: slate400, fontSize: 12),
                    ),
                  ],
                ),
              ),
              const Padding(
                padding: EdgeInsets.only(top: 2),
                child: Icon(Icons.chevron_right, color: slate400, size: 20),
              ),
            ],
          ),
        ),
      ),
    );
  }
}
