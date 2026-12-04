import {
  AfterViewInit,
  Component,
  ElementRef,
  EventEmitter,
  Input,
  OnChanges,
  OnDestroy,
  Output,
  SimpleChanges,
  ViewChild,
} from '@angular/core';
import type { Feature, FeatureCollection, Point } from 'geojson';
import maplibregl, { GeoJSONSource, LngLatBounds, Map as MapLibreMap, Popup } from 'maplibre-gl';

import { Setor } from '../../models/cadastros-operacionais';
import {
  CONDICAO_FISICA_LABELS,
  CondicaoFisicaPapeleira,
  SITUACAO_PRAZO_LABELS,
  SituacaoPrazoPapeleira,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoServicoPapeleira,
} from '../../models/papeleira';
import { ESTILO_BASEMAP } from '../../services/basemap';
import {
  normalizarGeometriaSetor,
  pontosDaGeometria,
  wktParaGeoJson,
} from '../../services/geometria-wkt';

export interface ServicoResumoPonto {
  tipoServico: TipoServicoPapeleira;
  proximoVencimento: string;
  diasParaVencimento: number;
  situacaoPrazo: SituacaoPrazoPapeleira;
}

export interface PontoDashboardPapeleira {
  id: number;
  codigo: string;
  setorId: number;
  setorNome: string;
  endereco: string | null;
  bairro: string | null;
  latitude: number;
  longitude: number;
  condicaoFisica: CondicaoFisicaPapeleira;
  foraDoSetor: boolean;
  situacaoPrazo: SituacaoPrazoPapeleira;
  proximoVencimento: string | null;
  diasParaVencimento: number | null;
  servicosResumo: ServicoResumoPonto[];
  temDemandaNoDia: boolean;
  demandasNoDiaResumo: string | null;
}

export const CORES_SITUACAO_PAPELEIRA: Record<SituacaoPrazoPapeleira, string> = {
  VENCIDA: '#e11d48',
  A_VENCER: '#d97706',
  NO_PRAZO: '#059669',
  SEM_PROGRAMACAO: '#64748b',
};

const CENTRO_PADRAO: [number, number] = [-34.881, -8.047];
const FONTE_SETORES = 'gop-pap-dash-setores';
const CAMADA_SETORES_FILL = 'gop-pap-dash-setores-fill';
const CAMADA_SETORES_LINE = 'gop-pap-dash-setores-line';
const FONTE_PONTOS = 'gop-pap-dash-pontos';
const CAMADA_VENCIDA_HALO = 'gop-pap-dash-vencida-halo';
const CAMADA_DEMANDA_ANEL = 'gop-pap-dash-demanda-anel';
const CAMADA_PONTOS = 'gop-pap-dash-pontos-circle';
const CAMADA_PONTOS_LABEL = 'gop-pap-dash-pontos-label';

@Component({
  selector: 'app-mapa-papeleiras-dashboard',
  standalone: true,
  templateUrl: './mapa-papeleiras-dashboard.component.html',
  host: {
    class: 'block h-full min-h-0 w-full',
  },
})
export class MapaPapeleirasDashboardComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() pontos: PontoDashboardPapeleira[] = [];
  @Input() setores: Setor[] = [];
  @Input() setorFocoId: number | null = null;
  @Input() papeleiraFocoId: number | null = null;
  @Output() readonly abrirPapeleira = new EventEmitter<number>();

  @ViewChild('mapaContainer', { static: true }) private mapaContainer!: ElementRef<HTMLDivElement>;

  readonly cores = CORES_SITUACAO_PAPELEIRA;

  private mapa: MapLibreMap | null = null;
  private mapaPronto = false;
  private popup: Popup | null = null;
  private resizeObserver: ResizeObserver | null = null;
  private assinaturaEnquadramento = '';
  private ultimoFocoPapeleiraId: number | null = null;
  private pontosPorId = new Map<number, PontoDashboardPapeleira>();

  ngAfterViewInit(): void {
    const container = this.mapaContainer.nativeElement;
    this.mapa = new maplibregl.Map({
      container,
      style: ESTILO_BASEMAP,
      center: CENTRO_PADRAO,
      zoom: 12,
    });
    this.mapa.addControl(new maplibregl.NavigationControl({ showCompass: false }), 'top-right');

    this.resizeObserver = new ResizeObserver(() => this.mapa?.resize());
    this.resizeObserver.observe(container);

    this.mapa.on('load', () => {
      this.mapaPronto = true;
      this.mapa!.resize();
      this.configurarCamadas();
      this.sincronizarMapa(true);
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    this.pontosPorId = new Map(this.pontos.map((p) => [p.id, p]));
    if (!this.mapaPronto) {
      return;
    }
    const mudouRecorteSetor = Boolean(changes['setorFocoId']);
    const mudouPontos = Boolean(changes['pontos']) || Boolean(changes['setores']);
    if (mudouPontos || mudouRecorteSetor) {
      this.sincronizarMapa(mudouRecorteSetor);
    }
    if (changes['papeleiraFocoId'] && this.papeleiraFocoId != null) {
      this.focarPapeleira(this.papeleiraFocoId);
    }
  }

  ngOnDestroy(): void {
    this.resizeObserver?.disconnect();
    this.popup?.remove();
    this.mapa?.remove();
    this.mapa = null;
  }

  private configurarCamadas(): void {
    const mapa = this.mapa!;
    mapa.addSource(FONTE_SETORES, { type: 'geojson', data: colecaoVazia() });
    mapa.addLayer({
      id: CAMADA_SETORES_FILL,
      type: 'fill',
      source: FONTE_SETORES,
      paint: {
        'fill-color': ['case', ['==', ['get', 'focado'], true], '#1e4a7a', '#64748b'],
        'fill-opacity': ['case', ['==', ['get', 'focado'], true], 0.14, 0.05],
      },
    });
    mapa.addLayer({
      id: CAMADA_SETORES_LINE,
      type: 'line',
      source: FONTE_SETORES,
      paint: {
        'line-color': ['case', ['==', ['get', 'focado'], true], '#1e4a7a', '#94a3b8'],
        'line-width': ['case', ['==', ['get', 'focado'], true], 2.2, 1.2],
        'line-dasharray': [3, 2],
      },
    });

    mapa.addSource(FONTE_PONTOS, { type: 'geojson', data: colecaoVazia() });

    // Halo de destaque para papeleiras vencidas
    mapa.addLayer({
      id: CAMADA_VENCIDA_HALO,
      type: 'circle',
      source: FONTE_PONTOS,
      filter: ['==', ['get', 'situacaoPrazo'], 'VENCIDA'],
      paint: {
        'circle-radius': 13,
        'circle-color': '#e11d48',
        'circle-opacity': 0.22,
      },
    });

    // Anel sutil azul para pontos com visita programada no dia selecionado
    mapa.addLayer({
      id: CAMADA_DEMANDA_ANEL,
      type: 'circle',
      source: FONTE_PONTOS,
      filter: ['==', ['get', 'temDemandaNoDia'], true],
      paint: {
        'circle-radius': 10.5,
        'circle-color': 'transparent',
        'circle-stroke-width': 2,
        'circle-stroke-color': '#2563eb',
        'circle-stroke-opacity': 0.85,
      },
    });

    mapa.addLayer({
      id: CAMADA_PONTOS,
      type: 'circle',
      source: FONTE_PONTOS,
      paint: {
        'circle-radius': [
          'case',
          ['==', ['get', 'situacaoPrazo'], 'VENCIDA'],
          7.5,
          ['==', ['get', 'situacaoPrazo'], 'A_VENCER'],
          6.8,
          6,
        ],
        'circle-color': [
          'match',
          ['get', 'situacaoPrazo'],
          'VENCIDA',
          CORES_SITUACAO_PAPELEIRA.VENCIDA,
          'A_VENCER',
          CORES_SITUACAO_PAPELEIRA.A_VENCER,
          'NO_PRAZO',
          CORES_SITUACAO_PAPELEIRA.NO_PRAZO,
          'SEM_PROGRAMACAO',
          CORES_SITUACAO_PAPELEIRA.SEM_PROGRAMACAO,
          '#64748b',
        ],
        'circle-stroke-width': 2,
        'circle-stroke-color': '#ffffff',
      },
    });

    mapa.addLayer({
      id: CAMADA_PONTOS_LABEL,
      type: 'symbol',
      source: FONTE_PONTOS,
      minzoom: 14.2,
      layout: {
        'text-field': ['get', 'codigo'],
        'text-size': 11,
        'text-offset': [0, 1.35],
        'text-anchor': 'top',
        'text-optional': true,
      },
      paint: {
        'text-color': '#0f172a',
        'text-halo-color': '#ffffff',
        'text-halo-width': 1.5,
      },
    });

    mapa.on('click', CAMADA_PONTOS, (evento) => {
      const feature = evento.features?.[0];
      const id = Number(feature?.properties?.['id']);
      const ponto = this.pontosPorId.get(id);
      if (ponto) {
        this.exibirPopup(ponto);
      }
    });

    mapa.on('mouseenter', CAMADA_PONTOS, () => {
      mapa.getCanvas().style.cursor = 'pointer';
    });
    mapa.on('mouseleave', CAMADA_PONTOS, () => {
      mapa.getCanvas().style.cursor = '';
    });
  }

  private sincronizarMapa(forcarEnquadramento: boolean): void {
    const mapa = this.mapa;
    if (!mapa) {
      return;
    }

    // 1. Setores (polígonos)
    const featuresSetores: Feature[] = [];
    const setoresVisiveis =
      this.setorFocoId != null
        ? this.setores.filter((s) => s.id === this.setorFocoId)
        : this.setores;

    for (const setor of setoresVisiveis) {
      const geom =
        normalizarGeometriaSetor(setor.geomGeoJson) ??
        (setor.geomWkt ? normalizarGeometriaSetor(wktParaGeoJson(setor.geomWkt)) : null);
      if (geom) {
        featuresSetores.push({
          type: 'Feature',
          properties: {
            id: setor.id,
            nome: setor.nome,
            focado: this.setorFocoId === setor.id,
          },
          geometry: geom,
        });
      }
    }
    const fonteSetores = mapa.getSource(FONTE_SETORES) as GeoJSONSource | undefined;
    fonteSetores?.setData({ type: 'FeatureCollection', features: featuresSetores });

    // 2. Pontos (ordena para desenhar vencidas por cima)
    const prioridade: Record<SituacaoPrazoPapeleira, number> = {
      SEM_PROGRAMACAO: 0,
      NO_PRAZO: 1,
      A_VENCER: 2,
      VENCIDA: 3,
    };
    const ordenados = [...this.pontos].sort(
      (a, b) => prioridade[a.situacaoPrazo] - prioridade[b.situacaoPrazo],
    );

    const featuresPontos: Feature<Point>[] = ordenados
      .filter((p) => Number.isFinite(p.latitude) && Number.isFinite(p.longitude))
      .map((p) => ({
        type: 'Feature',
        properties: {
          id: p.id,
          codigo: p.codigo,
          situacaoPrazo: p.situacaoPrazo,
          temDemandaNoDia: p.temDemandaNoDia,
        },
        geometry: {
          type: 'Point',
          coordinates: [p.longitude, p.latitude],
        },
      }));

    const fontePontos = mapa.getSource(FONTE_PONTOS) as GeoJSONSource | undefined;
    fontePontos?.setData({ type: 'FeatureCollection', features: featuresPontos });

    // 3. Enquadramento automático só na primeira carga ou troca de setor
    const assinatura = `${this.setorFocoId ?? 'todos'}::${featuresPontos.length > 0 ? 'p' : '0'}::${featuresSetores.length}`;
    if (forcarEnquadramento || this.assinaturaEnquadramento !== assinatura) {
      if (this.assinaturaEnquadramento === '' || forcarEnquadramento) {
        this.enquadrar(featuresPontos, featuresSetores);
      }
      this.assinaturaEnquadramento = assinatura;
    }

    if (this.papeleiraFocoId != null && this.papeleiraFocoId !== this.ultimoFocoPapeleiraId) {
      this.focarPapeleira(this.papeleiraFocoId);
    }
  }

  private enquadrar(pontos: Feature<Point>[], setores: Feature[]): void {
    const mapa = this.mapa;
    if (!mapa) {
      return;
    }
    const bounds = new LngLatBounds();
    let temCoord = false;

    for (const p of pontos) {
      bounds.extend(p.geometry.coordinates as [number, number]);
      temCoord = true;
    }
    for (const s of setores) {
      for (const coord of pontosDaGeometria(s.geometry as Parameters<typeof pontosDaGeometria>[0])) {
        bounds.extend(coord);
        temCoord = true;
      }
    }

    if (!temCoord) {
      return;
    }
    const sw = bounds.getSouthWest();
    const ne = bounds.getNorthEast();
    if (Math.abs(sw.lng - ne.lng) < 0.0002 && Math.abs(sw.lat - ne.lat) < 0.0002) {
      mapa.flyTo({ center: [sw.lng, sw.lat], zoom: 16, duration: 400 });
    } else {
      mapa.fitBounds(bounds, { padding: 48, maxZoom: 16, duration: 400 });
    }
  }

  private focarPapeleira(id: number): void {
    const ponto = this.pontosPorId.get(id);
    if (!ponto || !this.mapa) {
      return;
    }
    this.ultimoFocoPapeleiraId = id;
    this.mapa.flyTo({
      center: [ponto.longitude, ponto.latitude],
      zoom: Math.max(this.mapa.getZoom(), 16.5),
      duration: 450,
    });
    this.exibirPopup(ponto);
  }

  private exibirPopup(ponto: PontoDashboardPapeleira): void {
    if (!this.mapa) {
      return;
    }
    this.popup?.remove();

    const corBadge = CORES_SITUACAO_PAPELEIRA[ponto.situacaoPrazo];
    const labelSituacao = SITUACAO_PRAZO_LABELS[ponto.situacaoPrazo];

    const container = document.createElement('div');
    container.className = 'min-w-[215px] max-w-[270px] space-y-1.5 text-xs text-slate-700';

    const header = document.createElement('div');
    header.className = 'flex items-center justify-between gap-2';

    const titulo = document.createElement('strong');
    titulo.className = 'font-mono text-sm font-semibold text-slate-900';
    titulo.textContent = ponto.codigo;

    const badge = document.createElement('span');
    badge.className = 'rounded-full px-2 py-0.5 text-[10px] font-semibold text-white';
    badge.style.backgroundColor = corBadge;
    badge.textContent = labelSituacao;

    header.append(titulo, badge);
    container.append(header);

    const local = document.createElement('p');
    local.className = 'text-[11px] text-slate-500';
    local.textContent = `${ponto.setorNome}${ponto.endereco ? ' · ' + ponto.endereco : ''}`;
    container.append(local);

    if (ponto.servicosResumo.length > 0) {
      const lista = document.createElement('div');
      lista.className = 'space-y-0.5 rounded bg-slate-50 p-1.5 text-[11px]';
      for (const s of ponto.servicosResumo) {
        const linha = document.createElement('div');
        linha.className = 'flex items-center justify-between gap-2';
        const nomeSrv = document.createElement('span');
        nomeSrv.className = 'font-medium text-slate-700';
        nomeSrv.textContent = TIPO_SERVICO_PAPELEIRA_LABELS[s.tipoServico];

        const prazo = document.createElement('span');
        prazo.className = 'font-mono text-[10px]';
        prazo.style.color = CORES_SITUACAO_PAPELEIRA[s.situacaoPrazo];
        const detalhe =
          s.diasParaVencimento < 0
            ? `${-s.diasParaVencimento}d atraso`
            : s.diasParaVencimento === 0
              ? 'hoje'
              : `em ${s.diasParaVencimento}d`;
        prazo.textContent = `${s.proximoVencimento} (${detalhe})`;

        linha.append(nomeSrv, prazo);
        lista.append(linha);
      }
      container.append(lista);
    } else {
      const semPlano = document.createElement('p');
      semPlano.className = 'text-[11px] italic text-slate-400';
      semPlano.textContent = 'Sem plano de periodicidade configurado.';
      container.append(semPlano);
    }

    if (
      ponto.condicaoFisica === 'REPARO_NECESSARIO' ||
      ponto.condicaoFisica === 'TROCA_NECESSARIA'
    ) {
      const cond = document.createElement('p');
      cond.className = 'rounded bg-rose-50 px-1.5 py-0.5 text-[11px] font-medium text-rose-700';
      cond.textContent = `Condição: ${CONDICAO_FISICA_LABELS[ponto.condicaoFisica]}`;
      container.append(cond);
    }

    if (ponto.temDemandaNoDia && ponto.demandasNoDiaResumo) {
      const dem = document.createElement('p');
      dem.className = 'rounded bg-blue-50 px-1.5 py-0.5 text-[11px] font-medium text-blue-800';
      dem.textContent = `Visita hoje: ${ponto.demandasNoDiaResumo}`;
      container.append(dem);
    }

    const rodape = document.createElement('div');
    rodape.className = 'pt-1';
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className =
      'w-full rounded bg-navy-800 px-2.5 py-1 text-center text-[11px] font-semibold text-white hover:bg-navy-700';
    btn.textContent = 'Abrir cadastro da papeleira';
    btn.addEventListener('click', () => {
      this.abrirPapeleira.emit(ponto.id);
    });
    rodape.append(btn);
    container.append(rodape);

    this.popup = new Popup({ closeButton: true, offset: 12 })
      .setLngLat([ponto.longitude, ponto.latitude])
      .setDOMContent(container)
      .addTo(this.mapa);
  }
}

function colecaoVazia(): FeatureCollection {
  return { type: 'FeatureCollection', features: [] };
}
