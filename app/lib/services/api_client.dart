import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:http/http.dart' as http;

import 'api_erro.dart';

class ApiClient {
  ApiClient({
    required String baseUrl,
    required this.token,
    this.onUnauthorized,
    http.Client? httpClient,
  })  : baseUrl = _normalizar(baseUrl),
        _http = httpClient ?? http.Client();

  final String baseUrl;
  final String? Function() token;
  final void Function()? onUnauthorized;
  final http.Client _http;

  static String _normalizar(String base) {
    var valor = base.trim();
    while (valor.endsWith('/')) {
      valor = valor.substring(0, valor.length - 1);
    }
    return valor;
  }

  Future<dynamic> getJson(String path, {Map<String, String?>? query}) {
    return _json(() => _http.get(_uri(path, query), headers: _cabecalhos(true)), autenticado: true);
  }

  Future<List<dynamic>> getLista(String path, {Map<String, String?>? query}) async {
    final json = await getJson(path, query: query);
    if (json is List) return json;
    throw ApiException(status: 200, mensagem: 'Resposta inesperada da API.');
  }

  Future<List<int>> getBytes(String path) async {
    final cabecalhos = _cabecalhos(true)..remove('Content-Type');
    cabecalhos['Accept'] = 'image/jpeg, image/png, image/webp, */*';
    final resposta = await _enviar(() => _http.get(_uri(path), headers: cabecalhos), autenticado: true);
    return resposta.bodyBytes;
  }

  Future<dynamic> postMultipart(
    String path, {
    required Map<String, String> campos,
    String? arquivoCampo,
    List<int>? arquivoBytes,
    String? arquivoNome,
  }) async {
    final pedido = http.MultipartRequest('POST', _uri(path));
    pedido.headers.addAll(_cabecalhos(true)..remove('Content-Type'));
    pedido.fields.addAll(campos);
    if (arquivoBytes != null && arquivoCampo != null) {
      pedido.files.add(
        http.MultipartFile.fromBytes(
          arquivoCampo,
          arquivoBytes,
          filename: arquivoNome ?? 'evidencia.jpg',
        ),
      );
    }
    final resposta = await _enviar(
      () async => http.Response.fromStream(await _http.send(pedido)),
      autenticado: true,
      limite: const Duration(seconds: 60),
    );
    if (resposta.body.isEmpty) return null;
    return jsonDecode(resposta.body);
  }

  Future<dynamic> postJson(String path, Map<String, dynamic> corpo, {bool autenticado = true}) {
    return _json(
      () => _http.post(
        _uri(path),
        headers: _cabecalhos(autenticado),
        body: jsonEncode(corpo),
      ),
      autenticado: autenticado,
    );
  }

  Future<dynamic> _json(Future<http.Response> Function() pedido, {required bool autenticado}) async {
    final resposta = await _enviar(pedido, autenticado: autenticado);
    if (resposta.body.isEmpty) return null;
    return jsonDecode(resposta.body);
  }

  Future<http.Response> _enviar(
    Future<http.Response> Function() pedido, {
    required bool autenticado,
    Duration limite = const Duration(seconds: 20),
  }) async {
    final http.Response resposta;
    try {
      resposta = await pedido().timeout(limite);
    } on TimeoutException {
      throw ApiException(status: 0, mensagem: 'Não foi possível conectar à API.');
    } on SocketException {
      throw ApiException(status: 0, mensagem: 'Não foi possível conectar à API.');
    } on http.ClientException {
      throw ApiException(status: 0, mensagem: 'Não foi possível conectar à API.');
    } on HandshakeException {
      throw ApiException(status: 0, mensagem: 'Não foi possível conectar à API.');
    }

    if (resposta.statusCode == 401 && autenticado) {
      onUnauthorized?.call();
    }
    if (resposta.statusCode >= 400) {
      throw ApiException(
        status: resposta.statusCode,
        mensagem: mensagemHttp(resposta.statusCode, resposta.body, 'Falha na API'),
      );
    }
    return resposta;
  }

  Uri _uri(String path, [Map<String, String?>? query]) {
    final normalizado = path.startsWith('/') ? path : '/$path';
    final parametros = <String, String>{};
    query?.forEach((chave, valor) {
      if (valor != null && valor.isNotEmpty) parametros[chave] = valor;
    });
    return Uri.parse('$baseUrl$normalizado').replace(
      queryParameters: parametros.isEmpty ? null : parametros,
    );
  }

  Map<String, String> _cabecalhos(bool autenticado) {
    final cabecalhos = <String, String>{
      'Accept': 'application/json',
      'Content-Type': 'application/json; charset=utf-8',
    };
    if (!autenticado) return cabecalhos;
    final atual = token();
    if (atual != null && atual.isNotEmpty) {
      cabecalhos['Authorization'] = 'Bearer $atual';
    }
    return cabecalhos;
  }
}
