import 'package:flutter/material.dart';

import '../theme/gop_theme.dart';

class MarcaGop extends StatelessWidget {
  const MarcaGop({super.key, this.tamanho = 32});

  final double tamanho;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: tamanho,
      height: tamanho,
      decoration: BoxDecoration(
        color: navy800,
        borderRadius: BorderRadius.circular(tamanho > 36 ? 12 : 8),
      ),
      child: Icon(Icons.domain, color: Colors.white, size: tamanho * 0.55),
    );
  }
}

class GopAppBar extends StatelessWidget implements PreferredSizeWidget {
  const GopAppBar({
    super.key,
    this.titulo = 'GOP',
    this.acoes,
    this.onVoltar,
    this.dicaVoltar = 'Voltar',
  });

  final String titulo;
  final List<Widget>? acoes;
  final VoidCallback? onVoltar;
  final String dicaVoltar;

  @override
  Size get preferredSize => const Size.fromHeight(kToolbarHeight);

  @override
  Widget build(BuildContext context) {
    return AppBar(
      automaticallyImplyLeading: false,
      leading: onVoltar == null
          ? const Center(child: MarcaGop())
          : IconButton(
              tooltip: dicaVoltar,
              onPressed: onVoltar,
              icon: const Icon(Icons.arrow_back),
            ),
      title: Text(titulo),
      actions: acoes,
    );
  }
}

class CabecalhoPagina extends StatelessWidget {
  const CabecalhoPagina({
    super.key,
    required this.titulo,
    this.olho,
    this.subtitulo,
    this.acao,
  });

  final String titulo;
  final String? olho;
  final String? subtitulo;
  final Widget? acao;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Expanded(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              if (olho != null) ...[
                Text(
                  olho!.toUpperCase(),
                  style: const TextStyle(
                    color: navy600,
                    fontSize: 11,
                    fontWeight: FontWeight.w600,
                    letterSpacing: 2.2,
                  ),
                ),
                const SizedBox(height: 6),
              ],
              Text(
                titulo,
                style: const TextStyle(
                  color: slate900,
                  fontSize: 24,
                  fontWeight: FontWeight.w600,
                  letterSpacing: -0.3,
                  height: 1.2,
                ),
              ),
              if (subtitulo != null) ...[
                const SizedBox(height: 6),
                Text(subtitulo!, style: const TextStyle(color: slate500, fontSize: 14, height: 1.4)),
              ],
            ],
          ),
        ),
        if (acao != null) ...[
          const SizedBox(width: 12),
          acao!,
        ],
      ],
    );
  }
}

class CartaoGop extends StatelessWidget {
  const CartaoGop({super.key, required this.child, this.padding = const EdgeInsets.all(16)});

  final Widget child;
  final EdgeInsets padding;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: double.infinity,
      padding: padding,
      decoration: decoracaoCartao(),
      child: child,
    );
  }
}

class RotuloCampo extends StatelessWidget {
  const RotuloCampo(this.texto, {super.key});

  final String texto;

  @override
  Widget build(BuildContext context) {
    return Text(
      texto.toUpperCase(),
      style: const TextStyle(
        fontSize: 11,
        letterSpacing: 0.6,
        color: slate400,
        fontWeight: FontWeight.w600,
      ),
    );
  }
}
