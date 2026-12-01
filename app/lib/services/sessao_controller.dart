import 'dart:convert';

import 'package:flutter/foundation.dart';

import '../models/acesso.dart';
import '../models/sessao.dart';
import 'api_client.dart';
import 'api_erro.dart';
import 'armazenamento_sessao.dart';

enum CargaPermissoes { pendente, pronta, falhou }

class SessaoController extends ChangeNotifier {
  SessaoController({required ArmazenamentoSessao armazenamento}) : _armazenamento = armazenamento;

  final ArmazenamentoSessao _armazenamento;
  ApiClient? _api;

  Sessao? _sessao;
  List<AcessoMenu> acessos = const [];
  List<ModuloUsuario> modulos = const [];
  CargaPermissoes carga = CargaPermissoes.pendente;
  String? aviso;
  String? erroPermissoes;

  String? get accessToken => _sessao?.accessToken;
  Sessao? get sessao => _sessao;
  bool get autenticado => _sessao != null;
  bool get ehAdminEmpresa => _sessao?.ehAdminEmpresa ?? false;

  bool get temOcorrencias {
    if (ehAdminEmpresa) return true;
    return acessos.any((item) => item.liberado && item.codigo.toUpperCase() == 'OCORRENCIAS');
  }

  bool temModulo(String codigo) {
    if (ehAdminEmpresa) return true;
    return modulos.any((item) => item.liberado && item.codigo.toUpperCase() == codigo.toUpperCase());
  }

  /// Admin entra com o papel do token. Os demais só seguem depois de ler o menu.
  bool get bloquearPorPermissoes => carga == CargaPermissoes.falhou && !ehAdminEmpresa;

  void vincular(ApiClient api) {
    _api = api;
  }

  Future<void> restaurar() async {
    final bruto = await _armazenamento.ler();
    if (bruto == null || bruto.isEmpty) return;
    try {
      final sessao = Sessao.fromJson(jsonDecode(bruto) as Map<String, dynamic>);
      if (!sessao.vigente) {
        await _armazenamento.apagar();
        aviso = 'Sua sessão expirou. Entre novamente para continuar.';
        return;
      }
      _sessao = sessao;
      await carregarPermissoes();
    } catch (_) {
      _sessao = null;
      await _armazenamento.apagar();
    }
  }

  Future<String?> entrar(String email, String senha) async {
    final api = _exigirApi();
    try {
      final json = await api.postJson(
        '/v1/auth/login',
        {'email': email.trim(), 'senha': senha},
        autenticado: false,
      );
      final nova = Sessao.fromJson(json as Map<String, dynamic>);
      _sessao = nova;
      aviso = null;
      await _armazenamento.gravar(jsonEncode(nova.toJson()));
      await carregarPermissoes();
      return null;
    } catch (erro) {
      return mensagemErro(erro, 'Falha ao autenticar. Tente novamente.');
    }
  }

  Future<void> carregarPermissoes() async {
    final api = _exigirApi();
    if (_sessao == null) return;
    try {
      final acessosJson = await api.getLista('/v1/auth/me/acessos');
      final modulosJson = await api.getLista('/v1/auth/me/modulos');
      acessos = acessosJson
          .whereType<Map>()
          .map((item) => AcessoMenu.fromJson(Map<String, dynamic>.from(item)))
          .toList();
      modulos = modulosJson
          .whereType<Map>()
          .map((item) => ModuloUsuario.fromJson(Map<String, dynamic>.from(item)))
          .toList();
      carga = CargaPermissoes.pronta;
      erroPermissoes = null;
      notifyListeners();
    } on ApiException catch (erro) {
      if (erro.status == 401) return;
      carga = CargaPermissoes.falhou;
      erroPermissoes = erro.mensagem;
      notifyListeners();
    } catch (erro) {
      carga = CargaPermissoes.falhou;
      erroPermissoes = mensagemErro(erro, 'Falha ao verificar acessos');
      notifyListeners();
    }
  }

  Future<void> sair() async {
    _limpar(avisoLogin: null);
    await _armazenamento.apagar();
    notifyListeners();
  }

  void encerrarPorExpiracao() {
    if (_sessao == null) return;
    _limpar(avisoLogin: 'Sua sessão expirou. Entre novamente para continuar.');
    _armazenamento.apagar();
    notifyListeners();
  }

  void consumirAviso() {
    aviso = null;
  }

  void _limpar({required String? avisoLogin}) {
    _sessao = null;
    acessos = const [];
    modulos = const [];
    carga = CargaPermissoes.pendente;
    erroPermissoes = null;
    aviso = avisoLogin;
  }

  ApiClient _exigirApi() {
    final api = _api;
    if (api == null) {
      throw StateError('Cliente HTTP não vinculado à sessão.');
    }
    return api;
  }
}
