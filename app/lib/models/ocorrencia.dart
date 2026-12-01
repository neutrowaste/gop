import '../formatacao.dart';

const String tipoGpsSilencioso = 'GPS_SILENCIOSO';
const String tipoOrdemPlanoViolada = 'ORDEM_PLANO_VIOLADA';

const String statusAberta = 'ABERTA';
const String statusResolvida = 'RESOLVIDA';
const String statusJustificada = 'JUSTIFICADA';

String rotuloTipoOcorrencia(String tipo) => switch (tipo) {
      tipoGpsSilencioso => 'GPS em silêncio',
      tipoOrdemPlanoViolada => 'Ordem do plano violada',
      _ => tipo,
    };

String rotuloStatusOcorrencia(String status) => switch (status) {
      statusAberta => 'Aberta',
      statusResolvida => 'Resolvida',
      statusJustificada => 'Justificada',
      _ => status,
    };

class Ocorrencia {
  const Ocorrencia({
    required this.id,
    required this.escalaId,
    required this.escalaData,
    required this.setorNome,
    required this.colaboradoresNomes,
    required this.equipamentoId,
    required this.equipamentoCodigo,
    required this.trechoExecucaoId,
    required this.trechoCodigo,
    required this.tipo,
    required this.descricao,
    required this.status,
    required this.detectadaEm,
    required this.resolvidaEm,
    required this.resolvidaPorNome,
    required this.observacaoResolucao,
    required this.temEvidenciaFoto,
    required this.ativo,
  });

  final int id;
  final int escalaId;
  final String escalaData;
  final String setorNome;
  final String colaboradoresNomes;
  final int equipamentoId;
  final String equipamentoCodigo;
  final int? trechoExecucaoId;
  final String? trechoCodigo;
  final String tipo;
  final String descricao;
  final String status;
  final String detectadaEm;
  final String? resolvidaEm;
  final String? resolvidaPorNome;
  final String? observacaoResolucao;
  final bool temEvidenciaFoto;
  final bool ativo;

  bool get aberta => status == statusAberta;
  bool get gpsSilencioso => tipo == tipoGpsSilencioso;

  factory Ocorrencia.fromJson(Map<String, dynamic> json) {
    return Ocorrencia(
      id: inteiro(json['id']),
      escalaId: inteiro(json['escalaId']),
      escalaData: json['escalaData'] as String? ?? '',
      setorNome: json['setorNome'] as String? ?? '',
      colaboradoresNomes: json['colaboradoresNomes'] as String? ?? '',
      equipamentoId: inteiro(json['equipamentoId']),
      equipamentoCodigo: json['equipamentoCodigo'] as String? ?? '',
      trechoExecucaoId: inteiroOpcional(json['trechoExecucaoId']),
      trechoCodigo: json['trechoCodigo'] as String?,
      tipo: json['tipo'] as String? ?? '',
      descricao: json['descricao'] as String? ?? '',
      status: json['status'] as String? ?? '',
      detectadaEm: json['detectadaEm'] as String? ?? '',
      resolvidaEm: json['resolvidaEm'] as String?,
      resolvidaPorNome: json['resolvidaPorNome'] as String?,
      observacaoResolucao: json['observacaoResolucao'] as String?,
      temEvidenciaFoto: json['temEvidenciaFoto'] as bool? ?? false,
      ativo: json['ativo'] as bool? ?? true,
    );
  }
}

/// GPS em silêncio fica no topo; dentro de cada grupo permanece a ordem da API
/// (`detectadaEm` descendente).
List<Ocorrencia> destacarGpsSilencioso(List<Ocorrencia> lista) {
  final gps = lista.where((item) => item.gpsSilencioso);
  final demais = lista.where((item) => !item.gpsSilencioso);
  return [...gps, ...demais];
}
