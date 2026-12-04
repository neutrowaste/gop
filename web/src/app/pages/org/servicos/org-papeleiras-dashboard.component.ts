import { DatePipe } from '@angular/common';
import { Component, DestroyRef, Injector, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { EMPTY, Observable, catchError, forkJoin, interval, map, of, startWith, switchMap } from 'rxjs';

import {
  CORES_SITUACAO_PAPELEIRA,
  MapaPapeleirasDashboardComponent,
  PontoDashboardPapeleira,
  ServicoResumoPonto,
} from '../../../components/mapa-papeleiras-dashboard/mapa-papeleiras-dashboard.component';
import {
  DIA_SEMANA_OPCOES,
  Escala,
  Setor,
  TURNO_LABELS,
} from '../../../models/cadastros-operacionais';
import {
  Papeleira,
  PapeleiraDemanda,
  PapeleiraPlano,
  SITUACAO_PRAZO_LABELS,
  STATUS_DEMANDA_LABELS,
  SituacaoPrazoPapeleira,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoServicoPapeleira,
} from '../../../models/papeleira';
import { CadastrosOperacionaisApiService } from '../../../services/cadastros-operacionais-api.service';
import { hojeIso } from '../../../services/data-local';
import { mensagemHttp } from '../../../services/http-erro';
import { PapeleiraApiService } from '../../../services/papeleira-api.service';

const INTERVALO_POLLING_MS = 30_000;
const TAMANHO_PAGINA_CARGA = 200;
const MAX_PAGINAS_CARGA = 10;

export type FiltroSituacaoPapeleira = 'all' | SituacaoPrazoPapeleira;

export interface SetorPapeleiraResumo {
  setorId: number;
  nome: string;
  total: number;
  vencidas: number;
  aVencer: number;
  noPrazo: number;
  semPlano: number;
  percentualEmDia: number;
}

export interface EscalaPapeleiraResumo {
  escala: Escala;
  totalDemandas: number;
  concluidas: number;
  emExecucao: number;
  percentual: number;
}

export interface PrioridadePapeleiraLinha {
  papeleiraId: number;
  codigo: string;
  setorNome: string;
  endereco: string | null;
  tipoServico: TipoServicoPapeleira;
  proximoVencimento: string;
  diasParaVencimento: number;
  situacaoPrazo: SituacaoPrazoPapeleira;
  temDemandaNoDia: boolean;
}

const PESO_SITUACAO: Record<SituacaoPrazoPapeleira, number> = {
  VENCIDA: 3,
  A_VENCER: 2,
  NO_PRAZO: 1,
  SEM_PROGRAMACAO: 0,
};

@Component({
  selector: 'app-org-papeleiras-dashboard',
  standalone: true,
  imports: [DatePipe, RouterLink, MapaPapeleirasDashboardComponent],
  templateUrl: './org-papeleiras-dashboard.component.html',
  host: {
    class: 'block h-full min-h-0',
  },
})
export class OrgPapeleirasDashboardComponent implements OnInit {
  private readonly papeleiraApi = inject(PapeleiraApiService);
  private readonly cadastrosApi = inject(CadastrosOperacionaisApiService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly injector = inject(Injector);

  readonly coresSituacao = CORES_SITUACAO_PAPELEIRA;
  readonly situacaoLabels = SITUACAO_PRAZO_LABELS;
  readonly tipoServicoLabels = TIPO_SERVICO_PAPELEIRA_LABELS;
  readonly turnoLabels = TURNO_LABELS;
  readonly diaSemanaLabels = new Map(DIA_SEMANA_OPCOES.map((d) => [d.valor, d.label]));

  readonly carregando = signal(true);
  readonly erro = signal<string | null>(null);
  readonly dataSelecionada = signal<string>(hojeIso());
  readonly ultimaAtualizacaoEm = signal<Date | null>(null);

  readonly setores = signal<Setor[]>([]);
  readonly papeleiras = signal<Papeleira[]>([]);
  readonly planos = signal<PapeleiraPlano[]>([]);
  readonly escalasDoDia = signal<Escala[]>([]);
  readonly escalasFrequencia = signal<Escala[]>([]);
  readonly demandasDoDia = signal<PapeleiraDemanda[]>([]);

  readonly setorFocoId = signal<number | null>(null);
  readonly filtroSituacao = signal<FiltroSituacaoPapeleira>('all');
  readonly papeleiraFocoId = signal<number | null>(null);

  readonly todosPontos = computed<PontoDashboardPapeleira[]>(() => {
    const planosPorPapeleira = new Map<number, PapeleiraPlano[]>();
    for (const plano of this.planos()) {
      if (!plano.ativo) {
        continue;
      }
      const lista = planosPorPapeleira.get(plano.papeleiraId) ?? [];
      lista.push(plano);
      planosPorPapeleira.set(plano.papeleiraId, lista);
    }

    const demandasPorPapeleira = new Map<number, PapeleiraDemanda[]>();
    for (const dem of this.demandasDoDia()) {
      if (dem.status === 'CANCELADA') {
        continue;
      }
      const lista = demandasPorPapeleira.get(dem.papeleiraId) ?? [];
      lista.push(dem);
      demandasPorPapeleira.set(dem.papeleiraId, lista);
    }

    return this.papeleiras().map((p) => {
      const planosItem = planosPorPapeleira.get(p.id) ?? [];
      const servicosResumo: ServicoResumoPonto[] = planosItem
        .map((pl) => ({
          tipoServico: pl.tipoServico,
          proximoVencimento: pl.proximoVencimento,
          diasParaVencimento: pl.diasParaVencimento,
          situacaoPrazo: pl.situacaoPrazo,
        }))
        .sort((a, b) => a.diasParaVencimento - b.diasParaVencimento);

      let situacaoPrazo: SituacaoPrazoPapeleira = 'SEM_PROGRAMACAO';
      for (const s of servicosResumo) {
        if (PESO_SITUACAO[s.situacaoPrazo] > PESO_SITUACAO[situacaoPrazo]) {
          situacaoPrazo = s.situacaoPrazo;
        }
      }

      const maisUrgente = servicosResumo[0] ?? null;
      const demandasItem = demandasPorPapeleira.get(p.id) ?? [];
      const demandasNoDiaResumo =
        demandasItem.length > 0
          ? demandasItem
              .map(
                (d) =>
                  `${TIPO_SERVICO_PAPELEIRA_LABELS[d.tipoServico]} (${STATUS_DEMANDA_LABELS[d.status]})`,
              )
              .join(' · ')
          : null;

      return {
        id: p.id,
        codigo: p.codigo,
        setorId: p.setorId,
        setorNome: p.setorNome,
        endereco: p.endereco,
        bairro: p.bairro,
        latitude: p.latitude,
        longitude: p.longitude,
        condicaoFisica: p.condicaoFisica,
        foraDoSetor: p.foraDoSetor,
        situacaoPrazo,
        proximoVencimento: maisUrgente?.proximoVencimento ?? null,
        diasParaVencimento: maisUrgente?.diasParaVencimento ?? null,
        servicosResumo,
        temDemandaNoDia: demandasItem.length > 0,
        demandasNoDiaResumo,
      };
    });
  });

  readonly pontosDoRecorteSetor = computed(() => {
    const setorId = this.setorFocoId();
    const todos = this.todosPontos();
    return setorId == null ? todos : todos.filter((p) => p.setorId === setorId);
  });

  readonly pontosVisiveisMapa = computed(() => {
    const filtro = this.filtroSituacao();
    const lista = this.pontosDoRecorteSetor();
    return filtro === 'all' ? lista : lista.filter((p) => p.situacaoPrazo === filtro);
  });

  readonly setoresResumo = computed<SetorPapeleiraResumo[]>(() => {
    const pontos = this.todosPontos();
    const porSetor = new Map<number, PontoDashboardPapeleira[]>();
    for (const p of pontos) {
      const lista = porSetor.get(p.setorId) ?? [];
      lista.push(p);
      porSetor.set(p.setorId, lista);
    }

    const resumos: SetorPapeleiraResumo[] = this.setores().map((setor) => {
      const lista = porSetor.get(setor.id) ?? [];
      const total = lista.length;
      const vencidas = lista.filter((p) => p.situacaoPrazo === 'VENCIDA').length;
      const aVencer = lista.filter((p) => p.situacaoPrazo === 'A_VENCER').length;
      const noPrazo = lista.filter((p) => p.situacaoPrazo === 'NO_PRAZO').length;
      const semPlano = lista.filter((p) => p.situacaoPrazo === 'SEM_PROGRAMACAO').length;
      const comPlano = total - semPlano;
      const percentualEmDia =
        comPlano > 0 ? Math.round(((noPrazo + aVencer) / comPlano) * 100) : total > 0 ? 100 : 0;

      return {
        setorId: setor.id,
        nome: setor.nome,
        total,
        vencidas,
        aVencer,
        noPrazo,
        semPlano,
        percentualEmDia,
      };
    });

    return resumos.sort(
      (a, b) => b.vencidas - a.vencidas || a.nome.localeCompare(b.nome, 'pt-BR'),
    );
  });

  readonly setorFoco = computed(
    () => this.setoresResumo().find((s) => s.setorId === this.setorFocoId()) ?? null,
  );

  readonly resumo = computed(() => {
    const lista = this.pontosDoRecorteSetor();
    const total = lista.length;
    const vencidas = lista.filter((p) => p.situacaoPrazo === 'VENCIDA').length;
    const aVencer = lista.filter((p) => p.situacaoPrazo === 'A_VENCER').length;
    const noPrazo = lista.filter((p) => p.situacaoPrazo === 'NO_PRAZO').length;
    const semPlano = lista.filter((p) => p.situacaoPrazo === 'SEM_PROGRAMACAO').length;
    const precisamManutencao = lista.filter(
      (p) => p.condicaoFisica === 'REPARO_NECESSARIO' || p.condicaoFisica === 'TROCA_NECESSARIA',
    ).length;
    const comEscalaHoje = lista.filter((p) => p.temDemandaNoDia).length;
    return {
      total,
      vencidas,
      aVencer,
      noPrazo,
      semPlano,
      precisamManutencao,
      comEscalaHoje,
    };
  });

  readonly alertaSaude = computed(() => {
    const r = this.resumo();
    const pctVencidas = r.total > 0 ? Math.round((r.vencidas / r.total) * 100) : 0;
    if (r.vencidas > 0 && (pctVencidas >= 20 || r.vencidas >= 10)) {
      return {
        label: 'CRÍTICO',
        classe: 'text-rose-600',
        fundo: 'bg-rose-50',
        detalhe: `${r.vencidas} vencida(s) · ${r.precisamManutencao} em reparo/troca`,
      };
    }
    if (r.vencidas > 0 || r.aVencer > 0 || r.precisamManutencao > 0) {
      return {
        label: 'ATENÇÃO',
        classe: 'text-amber-600',
        fundo: 'bg-amber-50',
        detalhe: `${r.vencidas} vencida(s) · ${r.aVencer} a vencer`,
      };
    }
    return {
      label: 'EM DIA',
      classe: 'text-emerald-600',
      fundo: 'bg-emerald-50',
      detalhe: r.total > 0 ? 'Nenhuma papeleira vencida' : 'Sem papeleiras ativas',
    };
  });

  readonly escalasDiaResumo = computed<EscalaPapeleiraResumo[]>(() => {
    const setorId = this.setorFocoId();
    const escalas = this.escalasDoDia().filter(
      (e) => e.ativo && (setorId == null || e.setorId === setorId),
    );
    const demandas = this.demandasDoDia();

    return escalas.map((escala) => {
      const dems = demandas.filter(
        (d) =>
          d.status !== 'CANCELADA' &&
          (d.escalaId === escala.id ||
            (d.escalaId == null && d.setorId === escala.setorId && d.turno === escala.turno)),
      );
      const totalDemandas = dems.length;
      const concluidas = dems.filter((d) => d.status === 'CONCLUIDA').length;
      const emExecucao = dems.filter((d) => d.status === 'EM_EXECUCAO').length;
      const percentual = totalDemandas > 0 ? Math.round((concluidas / totalDemandas) * 100) : 0;
      return { escala, totalDemandas, concluidas, emExecucao, percentual };
    });
  });

  readonly frequenciasAtivas = computed(() => {
    const setorId = this.setorFocoId();
    return this.escalasFrequencia().filter(
      (e) =>
        e.ativo &&
        e.origemId == null &&
        (setorId == null || e.setorId === setorId),
    );
  });

  readonly prioridadesTabela = computed<PrioridadePapeleiraLinha[]>(() => {
    const linhas: PrioridadePapeleiraLinha[] = [];
    for (const p of this.pontosVisiveisMapa()) {
      if (p.situacaoPrazo !== 'VENCIDA' && p.situacaoPrazo !== 'A_VENCER') {
        continue;
      }
      const critico = p.servicosResumo[0];
      if (!critico) {
        continue;
      }
      linhas.push({
        papeleiraId: p.id,
        codigo: p.codigo,
        setorNome: p.setorNome,
        endereco: p.endereco,
        tipoServico: critico.tipoServico,
        proximoVencimento: critico.proximoVencimento,
        diasParaVencimento: critico.diasParaVencimento,
        situacaoPrazo: critico.situacaoPrazo,
        temDemandaNoDia: p.temDemandaNoDia,
      });
    }
    return linhas.sort((a, b) => a.diasParaVencimento - b.diasParaVencimento).slice(0, 60);
  });

  readonly donutCss = computed(() => {
    const r = this.resumo();
    const total = r.total || 1;
    const fatias: { cor: string; valor: number }[] = [
      { cor: CORES_SITUACAO_PAPELEIRA.VENCIDA, valor: r.vencidas },
      { cor: CORES_SITUACAO_PAPELEIRA.A_VENCER, valor: r.aVencer },
      { cor: CORES_SITUACAO_PAPELEIRA.NO_PRAZO, valor: r.noPrazo },
      { cor: CORES_SITUACAO_PAPELEIRA.SEM_PROGRAMACAO, valor: r.semPlano },
    ];
    let acumulado = 0;
    const paradas: string[] = [];
    for (const f of fatias) {
      if (f.valor <= 0) {
        continue;
      }
      const inicio = acumulado;
      acumulado += (f.valor / total) * 100;
      paradas.push(`${f.cor} ${inicio}% ${acumulado}%`);
    }
    if (paradas.length === 0) {
      return `conic-gradient(${CORES_SITUACAO_PAPELEIRA.SEM_PROGRAMACAO} 0% 100%)`;
    }
    return `conic-gradient(${paradas.join(', ')})`;
  });

  readonly fatiasLegenda = computed(() => {
    const r = this.resumo();
    return [
      { situacao: 'VENCIDA' as const, valor: r.vencidas },
      { situacao: 'A_VENCER' as const, valor: r.aVencer },
      { situacao: 'NO_PRAZO' as const, valor: r.noPrazo },
      { situacao: 'SEM_PROGRAMACAO' as const, valor: r.semPlano },
    ];
  });

  readonly contextoOperacao = computed(() => {
    const setor = this.setorFoco();
    if (setor) {
      return `${setor.nome} · ${setor.total} papeleira(s) ativa(s) · ${setor.vencidas} vencida(s)`;
    }
    return 'Visão territorial completa das papeleiras ativas, prazos por serviço e escalas programadas.';
  });

  ngOnInit(): void {
    toObservable(this.dataSelecionada, { injector: this.injector })
      .pipe(
        switchMap((data) =>
          interval(INTERVALO_POLLING_MS).pipe(
            startWith(0),
            switchMap(() =>
              forkJoin({
                setores: this.cadastrosApi.listarSetores().pipe(catchError(() => of([] as Setor[]))),
                papeleiras: this.carregarTodasPapeleirasAtivas().pipe(
                  catchError(() => of([] as Papeleira[])),
                ),
                planos: this.papeleiraApi
                  .listarPlanos({ somenteAtivos: true })
                  .pipe(catchError(() => of([] as PapeleiraPlano[]))),
                escalasDia: this.cadastrosApi
                  .listarEscalas({ data, moduloCodigo: 'COLETA_PAPELEIRAS' })
                  .pipe(catchError(() => of([] as Escala[]))),
                frequencias: this.cadastrosApi
                  .listarEscalas({ tipo: 'FREQUENCIA', moduloCodigo: 'COLETA_PAPELEIRAS' })
                  .pipe(catchError(() => of([] as Escala[]))),
                demandasDia: this.papeleiraApi
                  .listarDemandas({ dataInicio: data, dataFim: data })
                  .pipe(catchError(() => of([] as PapeleiraDemanda[]))),
              }).pipe(
                catchError((err: unknown) => {
                  this.erro.set(mensagemHttp(err, 'Falha ao carregar dashboard de Papeleiras'));
                  this.carregando.set(false);
                  return EMPTY;
                }),
              ),
            ),
          ),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(({ setores, papeleiras, planos, escalasDia, frequencias, demandasDia }) => {
        const setoresPap = setores.filter(
          (s) => s.ativo && s.moduloCodigo?.toUpperCase() === 'COLETA_PAPELEIRAS',
        );
        this.setores.set(setoresPap);
        this.papeleiras.set(papeleiras);
        this.planos.set(planos);
        this.escalasDoDia.set(escalasDia);
        this.escalasFrequencia.set(frequencias);
        this.demandasDoDia.set(demandasDia);
        this.ultimaAtualizacaoEm.set(new Date());
        this.carregando.set(false);
        this.erro.set(null);
      });
  }

  onDataChange(valor: string): void {
    if (!valor || valor === this.dataSelecionada()) {
      return;
    }
    this.dataSelecionada.set(valor);
  }

  voltarParaHoje(): void {
    this.onDataChange(hojeIso());
  }

  selecionarSetor(setorId: number | null): void {
    this.setorFocoId.set(this.setorFocoId() === setorId ? null : setorId);
    this.papeleiraFocoId.set(null);
  }

  selecionarFiltro(filtro: FiltroSituacaoPapeleira): void {
    this.filtroSituacao.set(this.filtroSituacao() === filtro ? 'all' : filtro);
  }

  focarNoMapa(papeleiraId: number): void {
    this.papeleiraFocoId.set(null);
    setTimeout(() => this.papeleiraFocoId.set(papeleiraId), 0);
  }

  abrirPapeleira(id: number): void {
    void this.router.navigate(['/org/papeleiras', id]);
  }

  pct(parte: number, total: number): number {
    return total > 0 ? Math.round((parte / total) * 100) : 0;
  }

  rotuloDias(escala: Escala): string {
    if (!escala.diasSemana?.length) {
      return '—';
    }
    return escala.diasSemana.map((d) => this.diaSemanaLabels.get(d) ?? d).join(', ');
  }

  corBarraSetor(setor: SetorPapeleiraResumo): string {
    if (setor.vencidas > 0) {
      return setor.percentualEmDia >= 70 ? 'bg-amber-500' : 'bg-rose-500';
    }
    if (setor.aVencer > 0) {
      return 'bg-amber-400';
    }
    return 'bg-emerald-500';
  }

  private carregarTodasPapeleirasAtivas(): Observable<Papeleira[]> {
    return this.papeleiraApi
      .listar({ ativo: true, page: 0, size: TAMANHO_PAGINA_CARGA })
      .pipe(
        switchMap((primeira) => {
          const totalPaginas = Math.min(primeira.totalPaginas, MAX_PAGINAS_CARGA);
          if (totalPaginas <= 1) {
            return of(primeira.itens);
          }
          const extras: Observable<Papeleira[]>[] = [];
          for (let page = 1; page < totalPaginas; page++) {
            extras.push(
              this.papeleiraApi
                .listar({ ativo: true, page, size: TAMANHO_PAGINA_CARGA })
                .pipe(
                  map((p) => p.itens),
                  catchError(() => of([] as Papeleira[])),
                ),
            );
          }
          return forkJoin(extras).pipe(
            map((listas) => [primeira.itens, ...listas].flat()),
          );
        }),
      );
  }
}
