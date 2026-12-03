import { DecimalPipe } from '@angular/common';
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
  signal,
} from '@angular/core';
import type { Feature, FeatureCollection, Point } from 'geojson';
import maplibregl, { GeoJSONSource, LngLatBounds, Map as MapLibreMap, Marker, Popup } from 'maplibre-gl';

import { ESTILO_BASEMAP } from '../../services/basemap';
import {
  normalizarGeometriaSetor,
  pontosDaGeometria,
  wktParaGeoJson,
} from '../../services/geometria-wkt';

export interface PontoMapaPapeleira {
  id?: number | string;
  codigo: string;
  qrCode?: string | null;
  endereco?: string | null;
  status: 'ATIVA' | 'INATIVA' | 'VALIDO' | 'ATUALIZAVEL' | 'DUPLICADO' | 'INVALIDO';
  foraDoSetor?: boolean;
  latitude: number;
  longitude: number;
}

const CENTRO_RECIFE: [number, number] = [-34.881, -8.047];
const FONTE_SETOR = 'gop-pap-setor';
const FONTE_PONTOS = 'gop-pap-pontos';
const CAMADA_SETOR_FILL = 'gop-pap-setor-fill';
const CAMADA_SETOR_LINE = 'gop-pap-setor-line';
const CAMADA_PONTOS = 'gop-pap-pontos-circle';
const CAMADA_PONTOS_LABEL = 'gop-pap-pontos-label';

@Component({
  selector: 'app-editor-ponto-papeleira',
  standalone: true,
  imports: [DecimalPipe],
  templateUrl: './editor-ponto-papeleira.component.html',
  host: {
    class: 'block h-full min-h-[22rem]',
  },
})
export class EditorPontoPapeleiraComponent implements AfterViewInit, OnChanges, OnDestroy {
  @Input() interativo = true;
  @Input() latitude: number | null = null;
  @Input() longitude: number | null = null;
  @Input() setorGeomWkt: string | null = null;
  @Input() setorGeomGeoJson: unknown = null;
  @Input() pontos: PontoMapaPapeleira[] = [];
  @Input() instrucao = 'Clique no mapa para marcar a posição da papeleira ou arraste o marcador.';

  @Output() readonly pontoSelecionado = new EventEmitter<{ latitude: number; longitude: number }>();
  @Output() readonly pontoClicado = new EventEmitter<PontoMapaPapeleira>();

  @ViewChild('mapaContainer', { static: true }) private mapaContainer!: ElementRef<HTMLDivElement>;

  readonly latAtual = signal<number | null>(null);
  readonly lngAtual = signal<number | null>(null);

  private mapa: MapLibreMap | null = null;
  private marcador: Marker | null = null;
  private resizeObserver: ResizeObserver | null = null;
  private mapaPronto = false;

  ngAfterViewInit(): void {
    const container = this.mapaContainer.nativeElement;
    this.mapa = new maplibregl.Map({
      container,
      style: ESTILO_BASEMAP,
      center: this.centroInicial(),
      zoom: this.latitude != null && this.longitude != null ? 16 : 12,
    });
    this.mapa.addControl(new maplibregl.NavigationControl({ showCompass: false }), 'top-right');

    this.resizeObserver = new ResizeObserver(() => this.mapa?.resize());
    this.resizeObserver.observe(container);

    this.mapa.on('load', () => {
      this.mapaPronto = true;
      this.mapa!.resize();
      this.mapa!.addSource(FONTE_SETOR, { type: 'geojson', data: this.colecaoVazia() });
      this.mapa!.addLayer({
        id: CAMADA_SETOR_FILL,
        type: 'fill',
        source: FONTE_SETOR,
        paint: {
          'fill-color': '#1e4a7a',
          'fill-opacity': 0.14,
        },
      });
      this.mapa!.addLayer({
        id: CAMADA_SETOR_LINE,
        type: 'line',
        source: FONTE_SETOR,
        paint: {
          'line-color': '#1e4a7a',
          'line-width': 2,
          'line-dasharray': [3, 2],
        },
      });

      this.mapa!.addSource(FONTE_PONTOS, { type: 'geojson', data: this.colecaoVazia() });
      this.mapa!.addLayer({
        id: CAMADA_PONTOS,
        type: 'circle',
        source: FONTE_PONTOS,
        paint: {
          'circle-radius': 7,
          'circle-color': [
            'match',
            ['get', 'status'],
            'ATIVA',
            '#047857',
            'VALIDO',
            '#047857',
            'ATUALIZAVEL',
            '#d97706',
            'DUPLICADO',
            '#e11d48',
            'INVALIDO',
            '#e11d48',
            'INATIVA',
            '#64748b',
            '#1d4ed8',
          ],
          'circle-stroke-width': ['case', ['==', ['get', 'foraDoSetor'], true], 3, 2],
          'circle-stroke-color': ['case', ['==', ['get', 'foraDoSetor'], true], '#f59e0b', '#ffffff'],
        },
      });
      this.mapa!.addLayer({
        id: CAMADA_PONTOS_LABEL,
        type: 'symbol',
        source: FONTE_PONTOS,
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

      this.mapa!.on('click', CAMADA_PONTOS, (evento) => {
        if (this.interativo) {
          return;
        }
        const feature = evento.features?.[0];
        if (!feature || feature.geometry.type !== 'Point') {
          return;
        }
        const props = feature.properties ?? {};
        const coords = feature.geometry.coordinates as [number, number];
        const codigo = String(props['codigo'] ?? '');
        const qr = props['qrCode'] ? `<br/><span style="color:#475569">QR: ${props['qrCode']}</span>` : '';
        const end = props['endereco'] ? `<br/><span style="color:#475569">${props['endereco']}</span>` : '';
        const fora = props['foraDoSetor'] === true || props['foraDoSetor'] === 'true'
          ? '<br/><span style="color:#b45309;font-weight:600">Fora da área do setor</span>'
          : '';
        new Popup({ offset: 10 })
          .setLngLat(coords)
          .setHTML(`<div style="font-size:12px"><strong>${codigo}</strong> · ${props['status']}${qr}${end}${fora}</div>`)
          .addTo(this.mapa!);

        const alvo = this.pontos.find((item) => item.codigo === codigo && item.latitude === coords[1] && item.longitude === coords[0]);
        if (alvo) {
          this.pontoClicado.emit(alvo);
        }
      });

      this.mapa!.on('mouseenter', CAMADA_PONTOS, () => {
        if (!this.interativo && this.mapa) {
          this.mapa.getCanvas().style.cursor = 'pointer';
        }
      });
      this.mapa!.on('mouseleave', CAMADA_PONTOS, () => {
        if (this.mapa) {
          this.mapa.getCanvas().style.cursor = this.interativo ? 'crosshair' : '';
        }
      });

      if (this.interativo) {
        this.mapa!.getCanvas().style.cursor = 'crosshair';
      }

      this.atualizarSetor();
      this.atualizarPontos();
      this.sincronizarMarcador(true);
    });

    this.mapa.on('click', (evento) => {
      if (!this.interativo) {
        return;
      }
      this.definirPosicao(evento.lngLat.lat, evento.lngLat.lng, true);
    });
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (!this.mapaPronto) {
      return;
    }
    if (changes['setorGeomWkt'] || changes['setorGeomGeoJson']) {
      this.atualizarSetor();
    }
    if (changes['pontos']) {
      this.atualizarPontos();
    }
    if (changes['latitude'] || changes['longitude']) {
      this.sincronizarMarcador(false);
    }
  }

  ngOnDestroy(): void {
    this.marcador?.remove();
    this.resizeObserver?.disconnect();
    this.mapa?.remove();
    this.mapa = null;
  }

  centralizar(): void {
    if (!this.mapa || !this.mapaPronto) {
      return;
    }
    this.enquadrar();
  }

  private centroInicial(): [number, number] {
    if (this.latitude != null && this.longitude != null) {
      return [this.longitude, this.latitude];
    }
    return CENTRO_RECIFE;
  }

  private definirPosicao(lat: number, lng: number, emitir: boolean): void {
    const latFix = Number(lat.toFixed(6));
    const lngFix = Number(lng.toFixed(6));
    this.latAtual.set(latFix);
    this.lngAtual.set(lngFix);

    if (!this.mapa) {
      return;
    }
    if (!this.marcador) {
      this.marcador = new Marker({ color: '#047857', draggable: this.interativo })
        .setLngLat([lngFix, latFix])
        .addTo(this.mapa);
      if (this.interativo) {
        this.marcador.on('dragend', () => {
          const pos = this.marcador?.getLngLat();
          if (pos) {
            this.definirPosicao(pos.lat, pos.lng, true);
          }
        });
      }
    } else {
      this.marcador.setLngLat([lngFix, latFix]);
    }

    if (emitir) {
      this.pontoSelecionado.emit({ latitude: latFix, longitude: lngFix });
    }
  }

  private sincronizarMarcador(enquadrarAoFinal: boolean): void {
    if (this.latitude != null && this.longitude != null && Number.isFinite(this.latitude) && Number.isFinite(this.longitude)) {
      this.definirPosicao(this.latitude, this.longitude, false);
    } else {
      this.latAtual.set(null);
      this.lngAtual.set(null);
      this.marcador?.remove();
      this.marcador = null;
    }
    if (enquadrarAoFinal) {
      this.enquadrar();
    }
  }

  private atualizarSetor(): void {
    const source = this.mapa?.getSource(FONTE_SETOR) as GeoJSONSource | undefined;
    if (!source) {
      return;
    }
    const geo = normalizarGeometriaSetor(this.setorGeomGeoJson)
      ?? (this.setorGeomWkt ? wktParaGeoJson(this.setorGeomWkt) : null);
    if (!geo) {
      source.setData(this.colecaoVazia());
      return;
    }
    source.setData({
      type: 'FeatureCollection',
      features: [{ type: 'Feature', geometry: geo, properties: {} }],
    });
    this.enquadrar();
  }

  private atualizarPontos(): void {
    const source = this.mapa?.getSource(FONTE_PONTOS) as GeoJSONSource | undefined;
    if (!source) {
      return;
    }
    const features: Feature<Point>[] = this.pontos
      .filter((p) => Number.isFinite(p.latitude) && Number.isFinite(p.longitude))
      .map((p) => ({
        type: 'Feature',
        geometry: {
          type: 'Point',
          coordinates: [p.longitude, p.latitude],
        },
        properties: {
          codigo: p.codigo,
          qrCode: p.qrCode ?? '',
          endereco: p.endereco ?? '',
          status: p.status,
          foraDoSetor: Boolean(p.foraDoSetor),
        },
      }));
    source.setData({ type: 'FeatureCollection', features });
    if (features.length > 0 && !this.interativo) {
      this.enquadrar();
    }
  }

  private enquadrar(): void {
    if (!this.mapa) {
      return;
    }
    const coords: [number, number][] = [];
    const geo = normalizarGeometriaSetor(this.setorGeomGeoJson)
      ?? (this.setorGeomWkt ? wktParaGeoJson(this.setorGeomWkt) : null);
    if (geo) {
      coords.push(...pontosDaGeometria(geo));
    }
    for (const p of this.pontos) {
      if (Number.isFinite(p.latitude) && Number.isFinite(p.longitude)) {
        coords.push([p.longitude, p.latitude]);
      }
    }
    if (this.latAtual() != null && this.lngAtual() != null) {
      coords.push([this.lngAtual()!, this.latAtual()!]);
    }
    if (coords.length === 0) {
      return;
    }
    if (coords.length === 1) {
      this.mapa.flyTo({ center: coords[0], zoom: 16, duration: 350 });
      return;
    }
    const bounds = new LngLatBounds(coords[0], coords[0]);
    for (const c of coords) {
      bounds.extend(c);
    }
    this.mapa.fitBounds(bounds, { padding: 48, maxZoom: 16, duration: 350 });
  }

  private colecaoVazia(): FeatureCollection {
    return { type: 'FeatureCollection', features: [] };
  }
}
