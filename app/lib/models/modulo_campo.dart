import 'package:flutter/material.dart';

/// Módulos do app de campo. Novos módulos entram nesta lista;
/// [disponivel] libera o fluxo. Os demais ficam visíveis como próxima etapa.
class ModuloCampo {
  const ModuloCampo({
    required this.codigo,
    required this.titulo,
    required this.resumo,
    required this.foco,
    required this.disponivel,
    required this.rota,
    required this.icone,
    required this.cor,
  });

  final String codigo;
  final String titulo;
  final String resumo;
  final String foco;
  final bool disponivel;
  final String rota;
  final IconData icone;
  final Color cor;
}

const List<ModuloCampo> modulosCampo = [
  ModuloCampo(
    codigo: 'VARRIACAO',
    titulo: 'Ocorrências da varrição',
    resumo: 'Receber a ocorrência, ir ao trecho e encerrar no local.',
    foco: 'Tratamento operacional das ocorrências geradas pelo sistema.',
    disponivel: true,
    rota: '/ocorrencias',
    icone: Icons.notifications_active_outlined,
    cor: Color(0xFF1D4ED8),
  ),
  ModuloCampo(
    codigo: 'PAPELEIRAS',
    titulo: 'Papeleiras',
    resumo: 'Consultar as demandas do dia, ler o QR e registrar a vistoria.',
    foco: 'Vistoria, higienização e registro de manutenção das papeleiras.',
    disponivel: false,
    rota: '/papeleiras',
    icone: Icons.delete_outline,
    cor: Color(0xFF047857),
  ),
];

ModuloCampo moduloCampoPorCodigo(String codigo) {
  return modulosCampo.firstWhere((modulo) => modulo.codigo == codigo);
}
