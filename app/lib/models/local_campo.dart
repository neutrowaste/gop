import 'mapa_ativo.dart';
import '../formatacao.dart';

class PontoMapa {
  const PontoMapa({required this.latitude, required this.longitude});

  final double latitude;
  final double longitude;
}

class MapaTrecho {
  const MapaTrecho({
    required this.trechoExecucaoId,
    required this.escalaId,
    required this.trechoCodigo,
    required this.ruaNome,
    required this.ordem,
    required this.status,
    required this.percentualExecutado,
    required this.pontos,
  });

  final int trechoExecucaoId;
  final int escalaId;
  final String trechoCodigo;
  final String ruaNome;
  final int ordem;
  final String status;
  final double percentualExecutado;
  final List<PontoMapa> pontos;

  String get rotuloRua {
    final rua = ruaNome.trim();
    if (rua.isEmpty) return trechoCodigo;
    return '$trechoCodigo · $rua';
  }

  factory MapaTrecho.fromJson(Map<String, dynamic> json) {
    return MapaTrecho(
      trechoExecucaoId: inteiro(json['trechoExecucaoId']),
      escalaId: inteiro(json['escalaId']),
      trechoCodigo: json['trechoCodigo'] as String? ?? '',
      ruaNome: json['ruaNome'] as String? ?? '',
      ordem: inteiro(json['ordem']),
      status: json['status'] as String? ?? '',
      percentualExecutado: (json['percentualExecutado'] as num?)?.toDouble() ?? 0,
      pontos: pontosDaGeometria(json['geometry']),
    );
  }
}

/// Plano da escala da ocorrência e a posição do ativo que a gerou.
class LocalCampo {
  const LocalCampo({
    required this.trechoDestaqueId,
    required this.ativo,
    required this.trechos,
  });

  final int? trechoDestaqueId;
  final MapaAtivo? ativo;
  final List<MapaTrecho> trechos;

  MapaTrecho? get trechoDestaque {
    final id = trechoDestaqueId;
    if (id == null) return null;
    for (final trecho in trechos) {
      if (trecho.trechoExecucaoId == id) return trecho;
    }
    return null;
  }

  bool get temGeometria => pontosParaEnquadrar().isNotEmpty;

  List<PontoMapa> pontosParaEnquadrar() {
    final pontos = <PontoMapa>[];
    for (final trecho in trechos) {
      pontos.addAll(trecho.pontos);
    }
    final ativo = this.ativo;
    if (ativo != null) {
      pontos.add(PontoMapa(latitude: ativo.latitude, longitude: ativo.longitude));
    }
    return pontos;
  }

  factory LocalCampo.fromJson(Map<String, dynamic> json) {
    final ativoJson = json['ativo'];
    final trechosJson = json['trechos'];
    return LocalCampo(
      trechoDestaqueId: inteiroOpcional(json['trechoDestaqueId']),
      ativo: ativoJson is Map ? MapaAtivo.fromJson(Map<String, dynamic>.from(ativoJson)) : null,
      trechos: trechosJson is List
          ? trechosJson
              .whereType<Map>()
              .map((item) => MapaTrecho.fromJson(Map<String, dynamic>.from(item)))
              .toList()
          : const [],
    );
  }
}

List<PontoMapa> pontosDaGeometria(dynamic geometry) {
  if (geometry is! Map || geometry['type'] != 'LineString') return const [];
  final coordenadas = geometry['coordinates'];
  if (coordenadas is! List) return const [];
  final pontos = <PontoMapa>[];
  for (final par in coordenadas) {
    if (par is! List || par.length < 2) continue;
    final longitude = par[0];
    final latitude = par[1];
    if (longitude is! num || latitude is! num) continue;
    pontos.add(PontoMapa(latitude: latitude.toDouble(), longitude: longitude.toDouble()));
  }
  return pontos;
}

/// O ativo leva o supervisor até o GPS. Sem posição, o meio do trecho da ocorrência.
PontoMapa? destinoDoLocal(LocalCampo local) {
  final ativo = local.ativo;
  if (ativo != null) {
    return PontoMapa(latitude: ativo.latitude, longitude: ativo.longitude);
  }
  final destaque = local.trechoDestaque;
  if (destaque != null && destaque.pontos.isNotEmpty) {
    return destaque.pontos[destaque.pontos.length ~/ 2];
  }
  for (final trecho in local.trechos) {
    if (trecho.pontos.isNotEmpty) return trecho.pontos.first;
  }
  return null;
}

String rotuloStatusTrecho(String status) => switch (status) {
      'EXECUTADO' => 'Executado',
      'SUSPEITO' => 'Suspeito',
      'PENDENTE' => 'Pendente',
      'FORA_DA_ROTA' => 'Fora da rota',
      'PLANEJADO' => 'Planejado',
      'JUSTIFICADO' => 'Justificado',
      _ => status,
    };

String corStatusTrecho(String status) => switch (status) {
      'EXECUTADO' => '#4ade80',
      'SUSPEITO' => '#fbbf24',
      'PENDENTE' => '#f87171',
      'FORA_DA_ROTA' => '#3b82f6',
      'PLANEJADO' => '#6b7280',
      'JUSTIFICADO' => '#a78bfa',
      _ => '#94a3b8',
    };

String rotuloTurno(String turno) => switch (turno) {
      'MANHA' => 'Manhã',
      'TARDE' => 'Tarde',
      'NOITE' => 'Noite',
      _ => turno,
    };

String orientacaoVerificacao(String tipo) => switch (tipo) {
      'GPS_SILENCIOSO' =>
        'No local, confira se o aparelho está ligado e transmitindo, e se a equipe está na área da escala.',
      'ORDEM_PLANO_VIOLADA' =>
        'No local, confira se a equipe pulou este trecho e se a via estava bloqueada ou a ordem foi invertida de propósito.',
      _ => 'Confira o problema descrito no local antes de encerrar.',
    };
