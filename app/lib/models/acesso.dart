class AcessoMenu {
  const AcessoMenu({
    required this.codigo,
    required this.nome,
    required this.grupo,
    required this.ordem,
    required this.liberado,
  });

  final String codigo;
  final String nome;
  final String grupo;
  final int ordem;
  final bool liberado;

  factory AcessoMenu.fromJson(Map<String, dynamic> json) {
    return AcessoMenu(
      codigo: json['codigo'] as String? ?? '',
      nome: json['nome'] as String? ?? '',
      grupo: json['grupo'] as String? ?? '',
      ordem: (json['ordem'] as num?)?.toInt() ?? 0,
      liberado: json['liberado'] as bool? ?? false,
    );
  }
}

class ModuloUsuario {
  const ModuloUsuario({
    required this.codigo,
    required this.nome,
    required this.liberado,
  });

  final String codigo;
  final String nome;
  final bool liberado;

  factory ModuloUsuario.fromJson(Map<String, dynamic> json) {
    return ModuloUsuario(
      codigo: json['codigo'] as String? ?? '',
      nome: json['nome'] as String? ?? '',
      liberado: json['liberado'] as bool? ?? false,
    );
  }
}
