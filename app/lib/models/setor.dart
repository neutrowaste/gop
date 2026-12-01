import '../formatacao.dart';

class Setor {
  const Setor({
    required this.id,
    required this.codigo,
    required this.nome,
    required this.moduloNome,
    required this.ativo,
  });

  final int id;
  final String? codigo;
  final String nome;
  final String moduloNome;
  final bool ativo;

  String get rotulo {
    final codigoLimpo = codigo?.trim();
    final base = (codigoLimpo != null && codigoLimpo.isNotEmpty) ? '$codigoLimpo · $nome' : nome;
    final modulo = moduloNome.trim();
    return modulo.isEmpty ? base : '$base · $modulo';
  }

  factory Setor.fromJson(Map<String, dynamic> json) {
    return Setor(
      id: inteiro(json['id']),
      codigo: json['codigo'] as String?,
      nome: json['nome'] as String? ?? '',
      moduloNome: json['moduloNome'] as String? ?? '',
      ativo: json['ativo'] as bool? ?? true,
    );
  }
}
