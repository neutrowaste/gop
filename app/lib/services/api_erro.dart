import 'dart:convert';

class ApiException implements Exception {
  ApiException({required this.status, required this.mensagem});

  final int status;
  final String mensagem;

  bool get jaTratada => status == 422;

  @override
  String toString() => mensagem;
}

String mensagemHttp(int status, String body, String fallback) {
  final detalhe = detalheProblema(body);
  if (detalhe != null) return detalhe;
  if (status == 401) return 'Email ou senha inválidos';
  if (status == 0) return 'Não foi possível conectar à API.';
  return '$fallback (HTTP $status)';
}

String? detalheProblema(String body) {
  final texto = body.trim();
  if (texto.isEmpty) return null;
  try {
    final json = jsonDecode(texto);
    if (json is Map) {
      for (final chave in ['detail', 'message']) {
        final valor = json[chave];
        if (valor is String && valor.trim().isNotEmpty) return valor.trim();
      }
    }
  } catch (_) {
    return null;
  }
  return null;
}

String mensagemErro(Object erro, String fallback) {
  if (erro is ApiException && erro.mensagem.trim().isNotEmpty) {
    return erro.mensagem;
  }
  return fallback;
}
