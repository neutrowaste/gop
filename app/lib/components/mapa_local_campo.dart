import 'dart:math' as math;

import 'package:flutter/material.dart';
import 'package:maplibre_gl/maplibre_gl.dart';

import '../config/api_config.dart';
import '../formatacao.dart';
import '../models/local_campo.dart';
import '../models/mapa_ativo.dart';
import '../theme/gop_theme.dart';

class MapaLocalCampo extends StatefulWidget {
  const MapaLocalCampo({super.key, required this.local});

  final LocalCampo local;

  @override
  State<MapaLocalCampo> createState() => _MapaLocalCampoState();
}

class _MapaLocalCampoState extends State<MapaLocalCampo> {
  MapLibreMapController? _controller;

  Future<void> _desenhar() async {
    final controller = _controller;
    if (controller == null || !mounted) return;
    final local = widget.local;
    try {
      await controller.clearLines();
      await controller.clearCircles();
      final destaqueId = local.trechoDestaqueId;
      for (final trecho in local.trechos) {
        if (trecho.pontos.length < 2 || trecho.trechoExecucaoId == destaqueId) continue;
        await controller.addLine(
          LineOptions(
            geometry: _latLngs(trecho.pontos),
            lineColor: corStatusTrecho(trecho.status),
            lineWidth: 5,
            lineOpacity: 0.95,
          ),
        );
      }
      final destaque = local.trechoDestaque;
      if (destaque != null && destaque.pontos.length >= 2) {
        final linha = _latLngs(destaque.pontos);
        await controller.addLine(
          LineOptions(geometry: linha, lineColor: '#ffffff', lineWidth: 12, lineOpacity: 0.95),
        );
        await controller.addLine(
          LineOptions(geometry: linha, lineColor: '#be123c', lineWidth: 7, lineOpacity: 1),
        );
      }
      final ativo = local.ativo;
      if (ativo != null) {
        await controller.addCircle(
          CircleOptions(
            geometry: LatLng(ativo.latitude, ativo.longitude),
            circleRadius: 11,
            circleColor: corSinal(ativo.situacaoSinal),
            circleStrokeWidth: 3,
            circleStrokeColor: '#ffffff',
          ),
        );
      }
      await _enquadrar(controller, local.pontosParaEnquadrar());
    } catch (_) {
      // O estilo pode recarregar no meio do desenho. O relato não depende do mapa.
    }
  }

  Future<void> _enquadrar(MapLibreMapController controller, List<PontoMapa> pontos) async {
    if (pontos.isEmpty) return;
    if (pontos.length == 1) {
      await controller.animateCamera(
        CameraUpdate.newLatLngZoom(LatLng(pontos.first.latitude, pontos.first.longitude), 16),
      );
      return;
    }
    var minLat = pontos.first.latitude;
    var maxLat = minLat;
    var minLng = pontos.first.longitude;
    var maxLng = minLng;
    for (final ponto in pontos) {
      minLat = math.min(minLat, ponto.latitude);
      maxLat = math.max(maxLat, ponto.latitude);
      minLng = math.min(minLng, ponto.longitude);
      maxLng = math.max(maxLng, ponto.longitude);
    }
    if (minLat == maxLat && minLng == maxLng) {
      await controller.animateCamera(CameraUpdate.newLatLngZoom(LatLng(minLat, minLng), 16));
      return;
    }
    await controller.animateCamera(
      CameraUpdate.newLatLngBounds(
        LatLngBounds(southwest: LatLng(minLat, minLng), northeast: LatLng(maxLat, maxLng)),
        left: 36,
        top: 36,
        right: 36,
        bottom: 36,
      ),
    );
  }

  List<LatLng> _latLngs(List<PontoMapa> pontos) {
    return pontos.map((ponto) => LatLng(ponto.latitude, ponto.longitude)).toList();
  }

  @override
  Widget build(BuildContext context) {
    final pontos = widget.local.pontosParaEnquadrar();
    final centro = pontos.isEmpty
        ? const LatLng(-23.55, -46.63)
        : LatLng(pontos.first.latitude, pontos.first.longitude);
    return ClipRRect(
      borderRadius: BorderRadius.circular(12),
      child: SizedBox(
        height: 280,
        child: MapLibreMap(
          styleString: estiloMapa,
          initialCameraPosition: CameraPosition(target: centro, zoom: 15),
          compassEnabled: true,
          myLocationEnabled: false,
          onMapCreated: (controller) => _controller = controller,
          onStyleLoadedCallback: _desenhar,
        ),
      ),
    );
  }
}

class LegendaLocalCampo extends StatelessWidget {
  const LegendaLocalCampo({super.key, required this.local});

  final LocalCampo local;

  @override
  Widget build(BuildContext context) {
    final ativo = local.ativo;
    final destaque = local.trechoDestaque;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        if (destaque != null)
          Text(
            'Trecho da ocorrência: ${destaque.rotuloRua} · ordem ${destaque.ordem}',
            style: const TextStyle(color: slate900, fontSize: 13, height: 1.35),
          ),
        if (ativo != null) ...[
          const SizedBox(height: 4),
          Text(
            _resumoAtivo(ativo),
            style: const TextStyle(color: slate500, fontSize: 13, height: 1.35),
          ),
          if (ativo.turno.isNotEmpty) ...[
            const SizedBox(height: 2),
            Text(
              'Turno ${rotuloTurno(ativo.turno)} · ${ativo.setorNome}',
              style: const TextStyle(color: slate500, fontSize: 13),
            ),
          ],
        ],
        if (local.trechos.isNotEmpty) ...[
          const SizedBox(height: 10),
          const Text(
            'PLANO DESTA ESCALA',
            style: TextStyle(fontSize: 11, letterSpacing: 0.6, color: slate500, fontWeight: FontWeight.w600),
          ),
          const SizedBox(height: 6),
          ...local.trechos.map((trecho) {
            final destaqueTrecho = trecho.trechoExecucaoId == local.trechoDestaqueId;
            return Padding(
              padding: const EdgeInsets.only(bottom: 4),
              child: Text(
                '${trecho.ordem}. ${trecho.rotuloRua} · ${rotuloStatusTrecho(trecho.status)}'
                ' · ${trecho.percentualExecutado.toStringAsFixed(0)}%'
                '${destaqueTrecho ? ' · ocorrência' : ''}',
                style: TextStyle(
                  color: destaqueTrecho ? const Color(0xFF9F1239) : slate500,
                  fontSize: 13,
                  fontWeight: destaqueTrecho ? FontWeight.w600 : FontWeight.w400,
                  height: 1.35,
                ),
              ),
            );
          }),
        ],
      ],
    );
  }
}

String _resumoAtivo(MapaAtivo ativo) {
  final velocidade = ativo.velocidadeKmh;
  final velocidadeTexto = velocidade == null ? '' : ' · ${velocidade.toStringAsFixed(0)} km/h';
  return '${ativo.equipamentoCodigo} · ${rotuloSinal(ativo.situacaoSinal)} · ${formatarDataHora(ativo.recebidoEm)}$velocidadeTexto';
}
