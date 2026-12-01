import '../models/local_campo.dart';
import 'api_client.dart';
import 'api_erro.dart';

class MapaService {
  MapaService(this._api);

  final ApiClient _api;

  /// Local da ocorrência: trechos da escala e a posição do ativo que a gerou.
  Future<LocalCampo> localDaOcorrencia(int id) async {
    final json = await _api.getJson('/v1/org/ocorrencias/$id/local');
    if (json is! Map) {
      throw ApiException(status: 200, mensagem: 'Resposta inesperada da API.');
    }
    return LocalCampo.fromJson(Map<String, dynamic>.from(json));
  }
}
