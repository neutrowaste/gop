import 'package:flutter_secure_storage/flutter_secure_storage.dart';

abstract class ArmazenamentoSessao {
  Future<String?> ler();
  Future<void> gravar(String valor);
  Future<void> apagar();
}

class ArmazenamentoSeguro implements ArmazenamentoSessao {
  ArmazenamentoSeguro({FlutterSecureStorage? storage})
      : _storage = storage ?? const FlutterSecureStorage(aOptions: AndroidOptions());

  static const _chave = 'gop.campo.sessao';
  final FlutterSecureStorage _storage;

  @override
  Future<String?> ler() => _storage.read(key: _chave);

  @override
  Future<void> gravar(String valor) => _storage.write(key: _chave, value: valor);

  @override
  Future<void> apagar() => _storage.delete(key: _chave);
}
