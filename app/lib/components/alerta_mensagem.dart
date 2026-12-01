import 'package:flutter/material.dart';

import '../theme/gop_theme.dart';

class AlertaMensagem extends StatelessWidget {
  const AlertaMensagem.erro(this.mensagem, {super.key}) : sucesso = false;
  const AlertaMensagem.sucesso(this.mensagem, {super.key}) : sucesso = true;

  final String mensagem;
  final bool sucesso;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
      decoration: BoxDecoration(
        color: sucesso ? emerald50 : rose50,
        borderRadius: BorderRadius.circular(10),
        border: Border.all(color: sucesso ? const Color(0xFFA7F3D0) : rose200),
      ),
      child: Text(
        mensagem,
        style: TextStyle(color: sucesso ? emerald800 : rose800, fontSize: 14, height: 1.35),
      ),
    );
  }
}
