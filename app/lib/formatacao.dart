String dataIsoLocal(DateTime data) {
  final mes = data.month.toString().padLeft(2, '0');
  final dia = data.day.toString().padLeft(2, '0');
  return '${data.year}-$mes-$dia';
}

String hojeIso([DateTime? agora]) => dataIsoLocal(agora ?? DateTime.now());

String formatarDataIso(String iso) {
  final partes = iso.split('-');
  if (partes.length != 3) return iso;
  return '${partes[2]}/${partes[1]}/${partes[0]}';
}

String formatarDataHora(String iso) {
  final data = DateTime.tryParse(iso);
  if (data == null) return iso;
  final local = data.toLocal();
  String dois(int valor) => valor.toString().padLeft(2, '0');
  return '${dois(local.day)}/${dois(local.month)}/${local.year} ${dois(local.hour)}:${dois(local.minute)}';
}

List<String> listaStrings(dynamic valor) {
  if (valor is List) {
    return valor.map((item) => item.toString()).toList();
  }
  return const [];
}

int inteiro(dynamic valor) {
  if (valor is int) return valor;
  if (valor is num) return valor.toInt();
  throw FormatException('Número inválido: $valor');
}

int? inteiroOpcional(dynamic valor) {
  if (valor == null) return null;
  return inteiro(valor);
}
