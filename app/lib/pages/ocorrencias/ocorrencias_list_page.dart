import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../components/alerta_mensagem.dart';
import '../../components/chrome_gop.dart';
import '../../components/ocorrencia_card.dart';
import '../../formatacao.dart';
import '../../models/ocorrencia.dart';
import '../../models/setor.dart';
import '../../services/ocorrencia_service.dart';
import '../../services/api_erro.dart';
import '../../services/sessao_controller.dart';
import '../../theme/gop_theme.dart';

class OcorrenciasListPage extends StatefulWidget {
  const OcorrenciasListPage({super.key, required this.sessao, required this.ocorrencias});

  final SessaoController sessao;
  final OcorrenciaService ocorrencias;

  @override
  State<OcorrenciasListPage> createState() => _OcorrenciasListPageState();
}

class _OcorrenciasListPageState extends State<OcorrenciasListPage> {
  List<Ocorrencia> _lista = const [];
  List<Setor> _setores = const [];
  var _carregando = true;
  String? _erro;
  int _geracao = 0;

  String _data = hojeIso();
  int _setorId = 0;
  String _status = statusAberta;
  String _tipo = '';

  @override
  void initState() {
    super.initState();
    _carregarSetores();
    _carregar();
  }

  Future<void> _carregarSetores() async {
    try {
      final setores = await widget.ocorrencias.listarSetores();
      if (!mounted) return;
      setState(() => _setores = setores);
    } catch (_) {
      // O filtro de setor fica só com "Todos" se o cadastro não responder.
    }
  }

  Future<void> _carregar() async {
    final geracao = ++_geracao;
    setState(() {
      _carregando = true;
      _erro = null;
    });
    try {
      final lista = await widget.ocorrencias.listar(
        data: _data.isEmpty ? null : _data,
        setorId: _setorId,
        status: _status.isEmpty ? null : _status,
        tipo: _tipo.isEmpty ? null : _tipo,
      );
      if (!mounted || geracao != _geracao) return;
      setState(() {
        _lista = destacarGpsSilencioso(lista);
        _carregando = false;
      });
    } catch (erro) {
      if (!mounted || geracao != _geracao) return;
      setState(() {
        _erro = mensagemErro(erro, 'Falha ao listar ocorrências');
        _carregando = false;
      });
    }
  }

  Future<void> _abrirFiltros() async {
    final aplicado = await showModalBottomSheet<_FiltroOcorrencia>(
      context: context,
      isScrollControlled: true,
      showDragHandle: true,
      builder: (context) => _FiltroSheet(
        inicial: _FiltroOcorrencia(data: _data, setorId: _setorId, status: _status, tipo: _tipo),
        setores: _setores,
      ),
    );
    if (aplicado == null || !mounted) return;
    setState(() {
      _data = aplicado.data;
      _setorId = aplicado.setorId;
      _status = aplicado.status;
      _tipo = aplicado.tipo;
    });
    await _carregar();
  }

  Future<void> _abrir(Ocorrencia ocorrencia) async {
    await context.push('/ocorrencias/${ocorrencia.id}');
    if (mounted) await _carregar();
  }

  Future<void> _sair() async {
    final confirmar = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Sair da conta?'),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context, false), child: const Text('Cancelar')),
          TextButton(onPressed: () => Navigator.pop(context, true), child: const Text('Sair')),
        ],
      ),
    );
    if (confirmar == true) await widget.sessao.sair();
  }

  void _voltarAosModulos() {
    if (context.canPop()) {
      context.pop();
      return;
    }
    context.go('/modulos');
  }

  @override
  Widget build(BuildContext context) {
    final empresa = widget.sessao.sessao?.empresaNome;
    return Scaffold(
      appBar: GopAppBar(
        titulo: (empresa == null || empresa.isEmpty) ? 'GOP' : empresa,
        onVoltar: _voltarAosModulos,
        dicaVoltar: 'Módulos',
        acoes: [
          IconButton(tooltip: 'Atualizar', onPressed: _carregar, icon: const Icon(Icons.refresh)),
          IconButton(tooltip: 'Sair', onPressed: _sair, icon: const Icon(Icons.logout)),
        ],
      ),
      body: _corpo(),
    );
  }

  Widget _filtroResumo() {
    return Material(
      color: Colors.white,
      borderRadius: raioCartao,
      child: InkWell(
        borderRadius: raioCartao,
        onTap: _abrirFiltros,
        child: Ink(
          decoration: decoracaoCartao(),
          padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 12),
          child: Row(
            children: [
              const Icon(Icons.tune, color: navy700, size: 18),
              const SizedBox(width: 10),
              Expanded(
                child: Text(
                  _resumoFiltro(),
                  style: const TextStyle(color: slate700, fontSize: 13),
                ),
              ),
              const Icon(Icons.expand_more, color: slate400, size: 20),
            ],
          ),
        ),
      ),
    );
  }

  String _resumoFiltro() {
    final data = _data.isEmpty ? 'Todas as datas' : formatarDataIso(_data);
    final status = _status.isEmpty ? 'Todos os status' : rotuloStatusOcorrencia(_status);
    final tipo = _tipo.isEmpty ? 'Todos os tipos' : rotuloTipoOcorrencia(_tipo);
    return '$data · $status · $tipo';
  }

  Widget _corpo() {
    return RefreshIndicator(
      onRefresh: _carregar,
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(20, 24, 20, 32),
        children: [
          const CabecalhoPagina(
            olho: 'Varrição',
            titulo: 'Ocorrências',
            subtitulo: 'Desvios do motor de regras: ordem do plano violada e GPS em silêncio.',
          ),
          const SizedBox(height: 16),
          _filtroResumo(),
          const SizedBox(height: 16),
          if (_erro != null) ...[
            AlertaMensagem.erro(_erro!),
            const SizedBox(height: 12),
          ],
          if (_carregando && _lista.isEmpty)
            const Padding(
              padding: EdgeInsets.symmetric(vertical: 36),
              child: Center(child: CircularProgressIndicator()),
            )
          else if (!_carregando && _lista.isEmpty && _erro == null)
            const CartaoGop(
              padding: EdgeInsets.symmetric(vertical: 36, horizontal: 16),
              child: Column(
                children: [
                  Icon(Icons.check_circle_outline, size: 32, color: slate300),
                  SizedBox(height: 12),
                  Text(
                    'Nenhuma ocorrência encontrada para os filtros selecionados.',
                    textAlign: TextAlign.center,
                    style: TextStyle(color: slate500, fontSize: 14),
                  ),
                ],
              ),
            )
          else
            ..._lista.map(
              (ocorrencia) => Padding(
                padding: const EdgeInsets.only(bottom: 10),
                child: OcorrenciaCard(ocorrencia: ocorrencia, onTap: () => _abrir(ocorrencia)),
              ),
            ),
        ],
      ),
    );
  }
}

class _FiltroOcorrencia {
  const _FiltroOcorrencia({
    required this.data,
    required this.setorId,
    required this.status,
    required this.tipo,
  });

  final String data;
  final int setorId;
  final String status;
  final String tipo;
}

class _FiltroSheet extends StatefulWidget {
  const _FiltroSheet({required this.inicial, required this.setores});

  final _FiltroOcorrencia inicial;
  final List<Setor> setores;

  @override
  State<_FiltroSheet> createState() => _FiltroSheetState();
}

class _FiltroSheetState extends State<_FiltroSheet> {
  late String _data = widget.inicial.data;
  late int _setorId = widget.inicial.setorId;
  late String _status = widget.inicial.status;
  late String _tipo = widget.inicial.tipo;

  Future<void> _escolherData() async {
    final atual = DateTime.tryParse(_data) ?? DateTime.now();
    final escolhida = await showDatePicker(
      context: context,
      initialDate: atual,
      firstDate: DateTime(2020),
      lastDate: DateTime.now().add(const Duration(days: 365)),
    );
    if (!mounted || escolhida == null) return;
    setState(() => _data = dataIsoLocal(escolhida));
  }

  @override
  Widget build(BuildContext context) {
    return SafeArea(
      child: SingleChildScrollView(
        padding: EdgeInsets.fromLTRB(20, 0, 20, 20 + MediaQuery.viewInsetsOf(context).bottom),
        child: Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          const Text('Filtros', style: TextStyle(fontSize: 18, fontWeight: FontWeight.w600, color: slate900)),
          const SizedBox(height: 16),
          _rotulo('Data'),
          OutlinedButton(
            onPressed: _escolherData,
            child: Align(
              alignment: Alignment.centerLeft,
              child: Text(_data.isEmpty ? 'Todas as datas' : formatarDataIso(_data)),
            ),
          ),
          Align(
            alignment: Alignment.centerLeft,
            child: TextButton(
              onPressed: () => setState(() => _data = ''),
              child: const Text('Todas as datas'),
            ),
          ),
          _rotulo('Setor'),
          DropdownButtonFormField<int>(
            initialValue: _setorId,
            isExpanded: true,
            items: [
              const DropdownMenuItem(value: 0, child: Text('Todos')),
              ...widget.setores.map(
                (setor) => DropdownMenuItem(value: setor.id, child: Text(setor.rotulo)),
              ),
            ],
            onChanged: (valor) => setState(() => _setorId = valor ?? 0),
          ),
          const SizedBox(height: 12),
          _rotulo('Tipo'),
          DropdownButtonFormField<String>(
            initialValue: _tipo,
            isExpanded: true,
            items: const [
              DropdownMenuItem(value: '', child: Text('Todos')),
              DropdownMenuItem(value: tipoOrdemPlanoViolada, child: Text('Ordem do plano violada')),
              DropdownMenuItem(value: tipoGpsSilencioso, child: Text('GPS em silêncio')),
            ],
            onChanged: (valor) => setState(() => _tipo = valor ?? ''),
          ),
          const SizedBox(height: 12),
          _rotulo('Status'),
          DropdownButtonFormField<String>(
            initialValue: _status,
            isExpanded: true,
            items: const [
              DropdownMenuItem(value: '', child: Text('Todos')),
              DropdownMenuItem(value: statusAberta, child: Text('Aberta')),
              DropdownMenuItem(value: statusResolvida, child: Text('Resolvida')),
              DropdownMenuItem(value: statusJustificada, child: Text('Justificada')),
            ],
            onChanged: (valor) => setState(() => _status = valor ?? ''),
          ),
          const SizedBox(height: 20),
          FilledButton(
            onPressed: () => Navigator.pop(
              context,
              _FiltroOcorrencia(data: _data, setorId: _setorId, status: _status, tipo: _tipo),
            ),
            child: const Text('Aplicar'),
          ),
          TextButton(
            onPressed: () => Navigator.pop(
              context,
              _FiltroOcorrencia(data: '', setorId: 0, status: '', tipo: ''),
            ),
            child: const Text('Limpar filtros'),
          ),
        ],
        ),
      ),
    );
  }

  Widget _rotulo(String texto) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 6),
      child: Text(texto, style: const TextStyle(fontSize: 12, fontWeight: FontWeight.w600, color: slate500)),
    );
  }
}
