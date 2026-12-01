import 'dart:typed_data';

import '../models/ocorrencia.dart';
import '../models/setor.dart';
import 'api_client.dart';

class OcorrenciaService {
  OcorrenciaService(this._api);

  final ApiClient _api;

  Future<List<Ocorrencia>> listar({
    String? data,
    int? setorId,
    String? status,
    String? tipo,
  }) async {
    final json = await _api.getLista('/v1/org/ocorrencias', query: {
      'data': data,
      'setorId': setorId == null || setorId == 0 ? null : '$setorId',
      'status': status,
      'tipo': tipo,
    });
    return json
        .whereType<Map>()
        .map((item) => Ocorrencia.fromJson(Map<String, dynamic>.from(item)))
        .toList();
  }

  Future<Ocorrencia> buscar(int id) async {
    final json = await _api.getJson('/v1/org/ocorrencias/$id');
    return Ocorrencia.fromJson(json as Map<String, dynamic>);
  }

  Future<Ocorrencia> resolver(
    int id, {
    required String status,
    String? observacao,
    Uint8List? foto,
    String? nomeFoto,
  }) async {
    final texto = observacao?.trim();
    final observacaoEnvio = (texto == null || texto.isEmpty) ? null : texto;
    final dynamic json;
    if (foto == null) {
      json = await _api.postJson('/v1/org/ocorrencias/$id/resolver', {
        'status': status,
        'observacao': observacaoEnvio,
      });
    } else {
      final nome = (nomeFoto == null || nomeFoto.isEmpty) ? 'evidencia.jpg' : nomeFoto;
      json = await _api.postMultipart(
        '/v1/org/ocorrencias/$id/resolver',
        campos: {
          'status': status,
          if (observacaoEnvio != null) 'observacao': observacaoEnvio,
        },
        arquivoCampo: 'foto',
        arquivoBytes: foto,
        arquivoNome: nome,
      );
    }
    return Ocorrencia.fromJson(json as Map<String, dynamic>);
  }

  Future<Uint8List> baixarEvidencia(int id) async {
    final bytes = await _api.getBytes('/v1/org/ocorrencias/$id/evidencia');
    return Uint8List.fromList(bytes);
  }

  Future<List<Setor>> listarSetores() async {
    final json = await _api.getLista('/v1/org/setores');
    return json
        .whereType<Map>()
        .map((item) => Setor.fromJson(Map<String, dynamic>.from(item)))
        .where((setor) => setor.ativo)
        .toList();
  }
}
