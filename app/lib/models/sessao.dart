import '../formatacao.dart';

class Sessao {
  const Sessao({
    required this.accessToken,
    required this.tokenType,
    required this.expiraEm,
    required this.usuarioId,
    required this.empresaId,
    required this.empresaNome,
    required this.empresaCodigo,
    required this.nome,
    required this.email,
    required this.papeis,
    required this.permissoes,
  });

  final String accessToken;
  final String tokenType;
  final DateTime expiraEm;
  final int usuarioId;
  final int? empresaId;
  final String? empresaNome;
  final String? empresaCodigo;
  final String nome;
  final String email;
  final List<String> papeis;
  final List<String> permissoes;

  bool get vigente => expiraEm.isAfter(DateTime.now());

  bool temPapel(String papel) =>
      papeis.any((item) => item.toUpperCase() == papel.toUpperCase());

  bool get ehAdminEmpresa => temPapel('ADMIN_EMPRESA');

  factory Sessao.fromJson(Map<String, dynamic> json) {
    return Sessao(
      accessToken: json['accessToken'] as String,
      tokenType: json['tokenType'] as String? ?? 'Bearer',
      expiraEm: DateTime.parse(json['expiraEm'] as String),
      usuarioId: inteiro(json['usuarioId']),
      empresaId: inteiroOpcional(json['empresaId']),
      empresaNome: json['empresaNome'] as String?,
      empresaCodigo: json['empresaCodigo'] as String?,
      nome: json['nome'] as String? ?? '',
      email: json['email'] as String? ?? '',
      papeis: listaStrings(json['papeis']),
      permissoes: listaStrings(json['permissoes']),
    );
  }

  Map<String, dynamic> toJson() => {
        'accessToken': accessToken,
        'tokenType': tokenType,
        'expiraEm': expiraEm.toUtc().toIso8601String(),
        'usuarioId': usuarioId,
        'empresaId': empresaId,
        'empresaNome': empresaNome,
        'empresaCodigo': empresaCodigo,
        'nome': nome,
        'email': email,
        'papeis': papeis,
        'permissoes': permissoes,
      };
}
