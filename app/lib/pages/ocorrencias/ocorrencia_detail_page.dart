import 'dart:async';
import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';
import 'package:image_picker/image_picker.dart';

import '../../components/alerta_mensagem.dart';
import '../../components/chrome_gop.dart';
import '../../components/mapa_local_campo.dart';
import '../../components/status_badge.dart';
import '../../formatacao.dart';
import '../../models/local_campo.dart';
import '../../models/ocorrencia.dart';
import '../../services/api_erro.dart';
import '../../services/mapa_service.dart';
import '../../services/navegacao.dart';
import '../../services/ocorrencia_service.dart';
import '../../theme/gop_theme.dart';

class OcorrenciaDetailPage extends StatefulWidget {
  const OcorrenciaDetailPage({
    super.key,
    required this.ocorrencias,
    required this.mapa,
    required this.id,
  });

  final OcorrenciaService ocorrencias;
  final MapaService mapa;
  final int id;

  @override
  State<OcorrenciaDetailPage> createState() => _OcorrenciaDetailPageState();
}

class _OcorrenciaDetailPageState extends State<OcorrenciaDetailPage> {
  final _observacao = TextEditingController();
  Timer? _timer;

  Ocorrencia? _ocorrencia;
  LocalCampo? _local;
  Uint8List? _foto;
  String? _nomeFoto;
  Uint8List? _fotoSalva;
  var _fotoIndisponivel = false;
  var _carregando = true;
  var _salvando = false;
  var _buscandoLocal = false;
  String? _erro;
  String? _ok;
  String? _avisoMapa;

  @override
  void initState() {
    super.initState();
    _carregar();
    _timer = Timer.periodic(const Duration(seconds: 15), (_) => _carregar(silencioso: true));
  }

  @override
  void dispose() {
    _timer?.cancel();
    _observacao.dispose();
    super.dispose();
  }

  Future<void> _carregar({bool silencioso = false}) async {
    if (!silencioso) {
      setState(() {
        _carregando = true;
        _erro = null;
      });
    }
    try {
      final ocorrencia = await widget.ocorrencias.buscar(widget.id);
      if (!mounted) return;
      setState(() {
        _ocorrencia = ocorrencia;
        _carregando = false;
      });
      await _carregarLocal(silencioso: silencioso);
      if (ocorrencia.temEvidenciaFoto && _fotoSalva == null) {
        await _carregarFotoSalva();
      }
    } catch (erro) {
      if (!mounted) return;
      if (silencioso) return;
      setState(() {
        _erro = mensagemErro(erro, 'Falha ao carregar ocorrência');
        _carregando = false;
      });
    }
  }

  Future<void> _carregarLocal({required bool silencioso}) async {
    if (!silencioso) setState(() => _buscandoLocal = true);
    try {
      final local = await widget.mapa.localDaOcorrencia(widget.id);
      if (!mounted) return;
      setState(() {
        _local = local;
        _buscandoLocal = false;
        _avisoMapa = local.temGeometria
            ? null
            : 'Esta escala ainda não tem geometria nem posição do ativo. O relato continua disponível.';
      });
    } catch (_) {
      if (!mounted) return;
      setState(() {
        _buscandoLocal = false;
        _avisoMapa = 'Não foi possível carregar o local do trecho. O relato continua disponível.';
      });
    }
  }

  Future<void> _resolver(String status) async {
    setState(() {
      _salvando = true;
      _erro = null;
      _ok = null;
    });
    try {
      final ocorrencia = await widget.ocorrencias.resolver(
        widget.id,
        status: status,
        observacao: _observacao.text,
        foto: _foto,
        nomeFoto: _nomeFoto,
      );
      if (!mounted) return;
      setState(() {
        _ocorrencia = ocorrencia;
        _salvando = false;
        _ok = status == statusJustificada ? 'Ocorrência justificada.' : 'Ocorrência resolvida.';
      });
    } on ApiException catch (erro) {
      if (!mounted) return;
      setState(() {
        _salvando = false;
        _erro = erro.mensagem;
      });
      if (erro.jaTratada) await _carregar(silencioso: true);
    } catch (erro) {
      if (!mounted) return;
      setState(() {
        _salvando = false;
        _erro = mensagemErro(erro, 'Falha ao tratar ocorrência');
      });
    }
  }

  Future<void> _carregarFotoSalva() async {
    try {
      final bytes = await widget.ocorrencias.baixarEvidencia(widget.id);
      if (!mounted) return;
      setState(() {
        _fotoSalva = bytes;
        _fotoIndisponivel = false;
      });
    } catch (_) {
      if (!mounted) return;
      setState(() => _fotoIndisponivel = true);
    }
  }

  Future<void> _anexarFoto(ImageSource origem) async {
    try {
      final arquivo = await ImagePicker().pickImage(
        source: origem,
        maxWidth: 1600,
        imageQuality: 80,
      );
      if (arquivo == null || !mounted) return;
      final bytes = await arquivo.readAsBytes();
      if (!mounted) return;
      setState(() {
        _foto = bytes;
        _nomeFoto = arquivo.name;
      });
    } catch (_) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Não foi possível obter a foto.')),
      );
    }
  }

  Future<void> _irAoLocal() async {
    final local = _local;
    if (local == null) return;
    final destino = destinoDoLocal(local);
    if (destino == null) return;
    final abriu = await abrirNoMapa(destino.latitude, destino.longitude);
    if (!abriu && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(content: Text('Não foi possível abrir o mapa do aparelho.')),
      );
    }
  }

  void _voltar() {
    if (context.canPop()) {
      context.pop();
      return;
    }
    context.go('/ocorrencias');
  }

  @override
  Widget build(BuildContext context) {
    final ocorrencia = _ocorrencia;
    return Scaffold(
      appBar: GopAppBar(titulo: 'GOP', onVoltar: _voltar, dicaVoltar: 'Ocorrências'),
      body: _carregando && ocorrencia == null
          ? const Center(child: CircularProgressIndicator())
          : ocorrencia == null
              ? Padding(
                  padding: const EdgeInsets.all(24),
                  child: AlertaMensagem.erro(_erro ?? 'Ocorrência inválida'),
                )
              : ListView(
                  keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
                  padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
                  children: [
                    CabecalhoPagina(
                      olho: 'Ocorrência',
                      titulo: rotuloTipoOcorrencia(ocorrencia.tipo),
                      subtitulo:
                          '${formatarDataIso(ocorrencia.escalaData)} · ${ocorrencia.setorNome} · ${_equipe(ocorrencia)} · ${ocorrencia.equipamentoCodigo}',
                      acao: BadgeStatus(ocorrencia.status),
                    ),
                    if (_erro != null) ...[
                      const SizedBox(height: 16),
                      AlertaMensagem.erro(_erro!),
                    ],
                    if (_ok != null) ...[
                      const SizedBox(height: 16),
                      AlertaMensagem.sucesso(_ok!),
                    ],
                    const SizedBox(height: 16),
                    _dados(ocorrencia),
                    const SizedBox(height: 16),
                    _localCard(),
                  ],
                ),
    );
  }

  String _equipe(Ocorrencia ocorrencia) {
    final nomes = ocorrencia.colaboradoresNomes.trim();
    return nomes.isEmpty ? '—' : nomes;
  }

  Widget _dados(Ocorrencia ocorrencia) {
    return CartaoGop(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const RotuloCampo('Descrição'),
          const SizedBox(height: 4),
          Text(ocorrencia.descricao, style: const TextStyle(color: slate800, fontSize: 14, height: 1.4)),
          const SizedBox(height: 14),
          const RotuloCampo('Detectada em'),
          const SizedBox(height: 4),
          Text(
            formatarDataHora(ocorrencia.detectadaEm),
            style: const TextStyle(color: slate800, fontSize: 14),
          ),
          if ((ocorrencia.trechoCodigo ?? '').isNotEmpty) ...[
            const SizedBox(height: 14),
            const RotuloCampo('Trecho'),
            const SizedBox(height: 4),
            Text(ocorrencia.trechoCodigo!, style: const TextStyle(color: slate800, fontSize: 14)),
          ],
          if (ocorrencia.aberta) ...[
            const Divider(height: 28, color: slate100),
            const Text(
              'Observação (opcional)',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: slate500),
            ),
            const SizedBox(height: 6),
            TextField(
              controller: _observacao,
              maxLength: 500,
              minLines: 3,
              maxLines: 5,
              decoration: const InputDecoration(
                hintText: 'Ex.: aparelho religado no local, ou parada por bloqueio na via',
              ),
            ),
            const SizedBox(height: 12),
            const Text(
              'Foto (opcional)',
              style: TextStyle(fontSize: 12, fontWeight: FontWeight.w500, color: slate500),
            ),
            const SizedBox(height: 6),
            _seletorFoto(),
            const SizedBox(height: 8),
            const Text(
              'A observação e a foto ficam no histórico do sistema web.',
              style: TextStyle(color: slate500, fontSize: 12, height: 1.35),
            ),
            const SizedBox(height: 14),
            FilledButton(
              style: FilledButton.styleFrom(backgroundColor: emerald700),
              onPressed: _salvando ? null : () => _resolver(statusResolvida),
              child: Text(_salvando ? 'Salvando…' : 'Marcar como resolvida'),
            ),
            const SizedBox(height: 8),
            OutlinedButton(
              onPressed: _salvando ? null : () => _resolver(statusJustificada),
              child: const Text('Justificar'),
            ),
          ] else ...[
            const Divider(height: 28, color: slate100),
            const RotuloCampo('Tratada em'),
            const SizedBox(height: 4),
            Text(
              ocorrencia.resolvidaEm == null ? '—' : formatarDataHora(ocorrencia.resolvidaEm!),
              style: const TextStyle(color: slate800, fontSize: 14),
            ),
            const SizedBox(height: 14),
            const RotuloCampo('Tratada por'),
            const SizedBox(height: 4),
            Text(_tratadaPor(ocorrencia), style: const TextStyle(color: slate800, fontSize: 14)),
            if ((ocorrencia.observacaoResolucao ?? '').trim().isNotEmpty) ...[
              const SizedBox(height: 14),
              const RotuloCampo('Observação'),
              const SizedBox(height: 4),
              Text(ocorrencia.observacaoResolucao!, style: const TextStyle(color: slate800, fontSize: 14, height: 1.4)),
            ],
            if (ocorrencia.temEvidenciaFoto) ...[
              const SizedBox(height: 14),
              const RotuloCampo('Foto'),
              const SizedBox(height: 8),
              _imagemEvidencia(_fotoSalva),
            ],
          ],
        ],
      ),
    );
  }

  Widget _seletorFoto() {
    final foto = _foto;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        if (foto != null) ...[
          ClipRRect(
            borderRadius: raioControle,
            child: Image.memory(foto, height: 180, width: double.infinity, fit: BoxFit.cover),
          ),
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton(
              onPressed: _salvando ? null : () => setState(() {
                _foto = null;
                _nomeFoto = null;
              }),
              child: const Text('Remover foto'),
            ),
          ),
        ],
        Row(
          children: [
            Expanded(
              child: OutlinedButton.icon(
                onPressed: _salvando ? null : () => _anexarFoto(ImageSource.camera),
                icon: const Icon(Icons.photo_camera_outlined, size: 18),
                label: const Text('Câmera'),
              ),
            ),
            const SizedBox(width: 8),
            Expanded(
              child: OutlinedButton.icon(
                onPressed: _salvando ? null : () => _anexarFoto(ImageSource.gallery),
                icon: const Icon(Icons.photo_outlined, size: 18),
                label: const Text('Galeria'),
              ),
            ),
          ],
        ),
      ],
    );
  }

  Widget _imagemEvidencia(Uint8List? bytes) {
    if (bytes == null) {
      return Text(
        _fotoIndisponivel ? 'Não foi possível carregar a foto.' : 'Carregando foto…',
        style: const TextStyle(color: slate500, fontSize: 13),
      );
    }
    return ClipRRect(
      borderRadius: raioControle,
      child: Image.memory(bytes, height: 220, width: double.infinity, fit: BoxFit.cover),
    );
  }

  String _tratadaPor(Ocorrencia ocorrencia) {
    final nome = ocorrencia.resolvidaPorNome?.trim();
    if (nome == null || nome.isEmpty) return 'Fechamento automático';
    return nome;
  }

  Widget _localCard() {
    final local = _local;
    final destino = local == null ? null : destinoDoLocal(local);
    return CartaoGop(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const Text(
            'Local / trecho',
            style: TextStyle(fontSize: 15, fontWeight: FontWeight.w600, color: slate900),
          ),
          const SizedBox(height: 4),
          const Text(
            'Plano desta escala e o ativo que gerou a ocorrência.',
            style: TextStyle(color: slate500, fontSize: 13, height: 1.4),
          ),
          const SizedBox(height: 12),
          if (_buscandoLocal && local == null) const LinearProgressIndicator(),
          if (local != null && local.temGeometria) ...[
            MapaLocalCampo(
              key: ValueKey('${local.trechoDestaqueId}-${local.ativo?.recebidoEm}-${local.trechos.length}'),
              local: local,
            ),
            const SizedBox(height: 10),
            LegendaLocalCampo(local: local),
          ],
          if (destino != null) ...[
            const SizedBox(height: 12),
            OutlinedButton.icon(
              onPressed: _irAoLocal,
              icon: const Icon(Icons.navigation_outlined, size: 18),
              label: const Text('Ir ao local'),
            ),
          ],
          if (_avisoMapa != null) ...[
            const SizedBox(height: 8),
            Text(_avisoMapa!, style: const TextStyle(color: slate500, fontSize: 13, height: 1.4)),
          ],
        ],
      ),
    );
  }
}




