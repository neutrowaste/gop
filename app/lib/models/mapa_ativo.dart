import '../formatacao.dart';

const String sinalOnline = 'ONLINE';
const String sinalAtencao = 'ATENCAO';
const String sinalOffline = 'OFFLINE';

String rotuloSinal(String situacao) => switch (situacao) {
      sinalOnline => 'Online',
      sinalAtencao => 'Atenção',
      sinalOffline => 'Offline',
      _ => situacao,
    };

String corSinal(String situacao) => switch (situacao) {
      sinalOnline => '#22c55e',
      sinalAtencao => '#f59e0b',
      sinalOffline => '#94a3b8',
      _ => '#94a3b8',
    };

class MapaAtivo {
  const MapaAtivo({
    required this.escalaId,
    required this.equipamentoId,
    required this.equipamentoCodigo,
    required this.colaboradoresNomes,
    required this.setorNome,
    required this.turno,
    required this.supervisorNome,
    required this.latitude,
    required this.longitude,
    required this.velocidadeKmh,
    required this.recebidoEm,
    required this.situacaoSinal,
  });

  final int escalaId;
  final int equipamentoId;
  final String equipamentoCodigo;
  final String colaboradoresNomes;
  final String setorNome;
  final String turno;
  final String supervisorNome;
  final double latitude;
  final double longitude;
  final double? velocidadeKmh;
  final String recebidoEm;
  final String situacaoSinal;

  factory MapaAtivo.fromJson(Map<String, dynamic> json) {
    return MapaAtivo(
      escalaId: inteiro(json['escalaId']),
      equipamentoId: inteiro(json['equipamentoId']),
      equipamentoCodigo: json['equipamentoCodigo'] as String? ?? '',
      colaboradoresNomes: json['colaboradoresNomes'] as String? ?? '',
      setorNome: json['setorNome'] as String? ?? '',
      turno: json['turno'] as String? ?? '',
      supervisorNome: json['supervisorNome'] as String? ?? '',
      latitude: (json['latitude'] as num).toDouble(),
      longitude: (json['longitude'] as num).toDouble(),
      velocidadeKmh: (json['velocidadeKmh'] as num?)?.toDouble(),
      recebidoEm: json['recebidoEm'] as String? ?? '',
      situacaoSinal: json['situacaoSinal'] as String? ?? '',
    );
  }
}

MapaAtivo? ativoDaOcorrencia({
  required int escalaId,
  required int equipamentoId,
  required List<MapaAtivo> ativos,
}) {
  for (final ativo in ativos) {
    if (ativo.escalaId == escalaId && ativo.equipamentoId == equipamentoId) {
      return ativo;
    }
  }
  return null;
}

List<MapaAtivo> ativosDoMapa(Map<String, dynamic> json) {
  final lista = json['ativos'];
  if (lista is! List) return const [];
  return lista
      .whereType<Map>()
      .map((item) => MapaAtivo.fromJson(Map<String, dynamic>.from(item)))
      .toList();
}
