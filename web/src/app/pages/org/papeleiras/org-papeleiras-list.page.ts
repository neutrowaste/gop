import { DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';

import {
  EditorPontoPapeleiraComponent,
  PontoMapaPapeleira,
} from '../../../components/editor-ponto-papeleira/editor-ponto-papeleira.component';
import { Setor, rotuloSetor } from '../../../models/cadastros-operacionais';
import {
  CONDICAO_FISICA_LABELS,
  Papeleira,
  PapeleiraImportacaoConfirmarItem,
  PapeleiraImportacaoPreview,
  PapeleiraImportacaoResultado,
  PapeleiraRequest,
  REGRA_CICLO_LABELS,
  RegraCicloPapeleira,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoServicoPapeleira,
} from '../../../models/papeleira';
import { CadastrosOperacionaisApiService } from '../../../services/cadastros-operacionais-api.service';
import { hojeIso } from '../../../services/data-local';
import { mensagemHttp } from '../../../services/http-erro';
import { PapeleiraApiService } from '../../../services/papeleira-api.service';

type ModoPainel = 'lista' | 'manual' | 'shapefile';

@Component({
  selector: 'app-org-papeleiras-list-page',
  imports: [
    DecimalPipe,
    FormsModule,
    ReactiveFormsModule,
    RouterLink,
    RouterLinkActive,
    EditorPontoPapeleiraComponent,
  ],
  templateUrl: './org-papeleiras-list.page.html',
})
export class OrgPapeleirasListPage implements OnInit {
  private readonly papeleiraApi = inject(PapeleiraApiService);
  private readonly cadastrosApi = inject(CadastrosOperacionaisApiService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);

  readonly rotuloSetor = rotuloSetor;
  readonly condicaoLabels = CONDICAO_FISICA_LABELS;
  readonly tipoServicoLabels = TIPO_SERVICO_PAPELEIRA_LABELS;
  readonly regraCicloLabels = REGRA_CICLO_LABELS;
  readonly tiposServico: TipoServicoPapeleira[] = [
    'HIGIENIZACAO',
    'VISTORIA',
    'MANUTENCAO_PREVENTIVA',
  ];
  readonly regrasCiclo: RegraCicloPapeleira[] = ['INTERVALO_EXECUCAO', 'CICLO_FIXO'];

  // Periodicidade inicial opcional no cadastro manual
  readonly definirPeriodicidadeInicial = signal(false);
  readonly formPlanoInicial = this.fb.nonNullable.group({
    tipoServico: ['HIGIENIZACAO' as TipoServicoPapeleira, Validators.required],
    regraCiclo: ['INTERVALO_EXECUCAO' as RegraCicloPapeleira, Validators.required],
    periodicidadeDias: [15, [Validators.required, Validators.min(1), Validators.max(365)]],
    vigenciaInicio: [hojeIso(), Validators.required],
    diasAvisoPrevio: [3, [Validators.min(0), Validators.max(60)]],
  });

  readonly modo = signal<ModoPainel>('lista');
  readonly carregando = signal(true);
  readonly salvando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly ok = signal<string | null>(null);

  readonly setores = signal<Setor[]>([]);
  readonly papeleiras = signal<Papeleira[]>([]);
  readonly paginaAtual = signal(0);
  readonly totalPaginas = signal(0);
  readonly totalElementos = signal(0);
  readonly tamanhoPagina = 50;

  // Filtros WEB-05
  readonly filtroBusca = signal('');
  readonly filtroSetorId = signal<number | null>(null);
  readonly filtroSituacao = signal<'todas' | 'ativas' | 'inativas'>('todas');
  readonly filtroContrato = signal('');

  // Cadastro / Edição manual WEB-02
  readonly editandoId = signal<number | null>(null);
  readonly previaManualAberta = signal(false);
  readonly pontoLat = signal<number | null>(null);
  readonly pontoLng = signal<number | null>(null);

  readonly form = this.fb.nonNullable.group({
    setorId: [0, [Validators.required, Validators.min(1)]],
    codigo: ['', [Validators.required, Validators.maxLength(80)]],
    qrCode: ['', [Validators.maxLength(160)]],
    endereco: ['', [Validators.maxLength(255)]],
    bairro: ['', [Validators.maxLength(120)]],
    lote: ['', [Validators.maxLength(60)]],
    rpa: ['', [Validators.maxLength(60)]],
    codigoContrato: ['', [Validators.maxLength(80)]],
    dataInstalacao: [''],
    observacoes: ['', [Validators.maxLength(500)]],
  });

  // Importação Shapefile WEB-03
  readonly arquivoShapefile = signal<File | null>(null);
  readonly previaImportacao = signal<PapeleiraImportacaoPreview | null>(null);
  readonly resultadoImportacao = signal<PapeleiraImportacaoResultado | null>(null);
  readonly atualizarExistentes = signal(false);

  readonly formImportacao = this.fb.nonNullable.group({
    setorId: [0, [Validators.required, Validators.min(1)]],
    atributoCodigo: [''],
    atributoQr: [''],
    atributoEndereco: [''],
    atributoBairro: [''],
    atributoLote: [''],
    atributoRpa: [''],
    atributoContrato: [''],
  });

  // Inativação com motivo
  readonly inativandoAlvo = signal<Papeleira | null>(null);
  readonly motivoInativacao = signal('');

  readonly pontosLista = computed<PontoMapaPapeleira[]>(() =>
    this.papeleiras().map((p) => ({
      id: p.id,
      codigo: p.codigo,
      qrCode: p.qrCode,
      endereco: p.endereco,
      status: p.ativo ? 'ATIVA' : 'INATIVA',
      foraDoSetor: p.foraDoSetor,
      latitude: p.latitude,
      longitude: p.longitude,
    })),
  );

  readonly pontosPreviaImportacao = computed<PontoMapaPapeleira[]>(() => {
    const previa = this.previaImportacao();
    if (!previa) {
      return [];
    }
    return previa.itens
      .filter((item) => item.latitude != null && item.longitude != null)
      .map((item) => ({
        id: item.indice,
        codigo: item.codigo || `#${item.indice}`,
        qrCode: item.qrCode,
        endereco: item.endereco,
        status: item.status,
        foraDoSetor: item.foraDoSetor,
        latitude: item.latitude!,
        longitude: item.longitude!,
      }));
  });

  readonly resumoLista = computed(() => {
    const lista = this.papeleiras();
    return {
      ativas: lista.filter((p) => p.ativo).length,
      inativas: lista.filter((p) => !p.ativo).length,
      foraDoSetor: lista.filter((p) => p.foraDoSetor).length,
    };
  });

  readonly setorFiltroSelecionado = computed(() => {
    const id = this.filtroSetorId();
    return id == null ? null : (this.setores().find((s) => s.id === id) ?? null);
  });

  ngOnInit(): void {
    this.carregarSetoresPapeleiras();
    this.carregar(0);
  }

  carregarSetoresPapeleiras(): void {
    this.cadastrosApi.listarSetores().subscribe({
      next: (todos) => {
        const filtrados = todos.filter(
          (setor) => setor.ativo && setor.moduloCodigo?.toUpperCase() === 'COLETA_PAPELEIRAS',
        );
        this.setores.set(filtrados);
      },
    });
  }

  carregar(pagina = this.paginaAtual()): void {
    this.carregando.set(true);
    this.erro.set(null);
    const situacao = this.filtroSituacao();
    this.papeleiraApi
      .listar({
        busca: this.filtroBusca() || null,
        setorId: this.filtroSetorId(),
        ativo: situacao === 'todas' ? null : situacao === 'ativas',
        codigoContrato: this.filtroContrato() || null,
        page: pagina,
        size: this.tamanhoPagina,
      })
      .subscribe({
        next: (res) => {
          this.papeleiras.set(res.itens);
          this.paginaAtual.set(res.pagina);
          this.totalPaginas.set(res.totalPaginas);
          this.totalElementos.set(res.totalElementos);
          this.carregando.set(false);
        },
        error: (err: unknown) => {
          this.erro.set(mensagemHttp(err, 'Falha ao carregar papeleiras'));
          this.carregando.set(false);
        },
      });
  }

  aplicarFiltros(): void {
    this.carregar(0);
  }

  limparFiltros(): void {
    this.filtroBusca.set('');
    this.filtroSetorId.set(null);
    this.filtroSituacao.set('todas');
    this.filtroContrato.set('');
    this.carregar(0);
  }

  abrirCadastroManual(papeleira?: Papeleira): void {
    this.erro.set(null);
    this.ok.set(null);
    this.previaManualAberta.set(false);
    if (papeleira) {
      this.editandoId.set(papeleira.id);
      this.form.reset({
        setorId: papeleira.setorId,
        codigo: papeleira.codigo,
        qrCode: papeleira.qrCode ?? '',
        endereco: papeleira.endereco ?? '',
        bairro: papeleira.bairro ?? '',
        lote: papeleira.lote ?? '',
        rpa: papeleira.rpa ?? '',
        codigoContrato: papeleira.codigoContrato ?? '',
        dataInstalacao: papeleira.dataInstalacao ?? '',
        observacoes: papeleira.observacoes ?? '',
      });
      this.pontoLat.set(papeleira.latitude);
      this.pontoLng.set(papeleira.longitude);
    } else {
      this.editandoId.set(null);
      this.form.reset({
        setorId: this.setores()[0]?.id ?? 0,
        codigo: '',
        qrCode: '',
        endereco: '',
        bairro: '',
        lote: '',
        rpa: '',
        codigoContrato: '',
        dataInstalacao: '',
        observacoes: '',
      });
      this.pontoLat.set(null);
      this.pontoLng.set(null);
      this.definirPeriodicidadeInicial.set(false);
      this.formPlanoInicial.reset({
        tipoServico: 'HIGIENIZACAO',
        regraCiclo: 'INTERVALO_EXECUCAO',
        periodicidadeDias: 15,
        vigenciaInicio: hojeIso(),
        diasAvisoPrevio: 3,
      });
    }
    this.modo.set('manual');
  }

  abrirImportacao(): void {
    this.erro.set(null);
    this.ok.set(null);
    this.arquivoShapefile.set(null);
    this.previaImportacao.set(null);
    this.resultadoImportacao.set(null);
    this.atualizarExistentes.set(false);
    this.formImportacao.reset({
      setorId: this.setores()[0]?.id ?? 0,
      atributoCodigo: '',
      atributoQr: '',
      atributoEndereco: '',
      atributoBairro: '',
      atributoLote: '',
      atributoRpa: '',
      atributoContrato: '',
    });
    this.modo.set('shapefile');
  }

  voltarParaLista(): void {
    this.modo.set('lista');
    this.editandoId.set(null);
    this.previaManualAberta.set(false);
  }

  setorFormulario(): Setor | null {
    const id = Number(this.form.controls.setorId.value);
    return this.setores().find((s) => s.id === id) ?? null;
  }

  setorImportacao(): Setor | null {
    const id = Number(this.formImportacao.controls.setorId.value);
    return this.setores().find((s) => s.id === id) ?? null;
  }

  onPontoMapaSelecionado(evento: { latitude: number; longitude: number }): void {
    this.pontoLat.set(evento.latitude);
    this.pontoLng.set(evento.longitude);
    this.previaManualAberta.set(false);
  }

  onLatitudeManual(valor: string): void {
    const num = Number(valor.replace(',', '.'));
    this.pontoLat.set(valor.trim() === '' || !Number.isFinite(num) ? null : num);
    this.previaManualAberta.set(false);
  }

  onLongitudeManual(valor: string): void {
    const num = Number(valor.replace(',', '.'));
    this.pontoLng.set(valor.trim() === '' || !Number.isFinite(num) ? null : num);
    this.previaManualAberta.set(false);
  }

  conferirAntesDeSalvar(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.erro.set('Preencha setor e código operacional antes de continuar.');
      return;
    }
    if (this.pontoLat() == null || this.pontoLng() == null) {
      this.erro.set('Clique no mapa (ou informe latitude e longitude) para marcar o ponto da papeleira.');
      return;
    }
    this.erro.set(null);
    this.previaManualAberta.set(true);
  }

  salvarManual(): void {
    if (this.form.invalid || this.pontoLat() == null || this.pontoLng() == null) {
      this.conferirAntesDeSalvar();
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    const raw = this.form.getRawValue();
    const request: PapeleiraRequest = {
      setorId: Number(raw.setorId),
      codigo: raw.codigo.trim(),
      qrCode: raw.qrCode.trim() || null,
      latitude: this.pontoLat(),
      longitude: this.pontoLng(),
      endereco: raw.endereco.trim() || null,
      bairro: raw.bairro.trim() || null,
      lote: raw.lote.trim() || null,
      rpa: raw.rpa.trim() || null,
      codigoContrato: raw.codigoContrato.trim() || null,
      dataInstalacao: raw.dataInstalacao || null,
      observacoes: raw.observacoes.trim() || null,
    };

    const id = this.editandoId();
    const req$ = id == null ? this.papeleiraApi.criar(request) : this.papeleiraApi.atualizar(id, request);
    req$.subscribe({
      next: (salva) => {
        const aviso = salva.foraDoSetor ? ' Atenção: ponto fora da área demarcada do setor.' : '';
        if (id == null && this.definirPeriodicidadeInicial() && this.formPlanoInicial.valid) {
          const p = this.formPlanoInicial.getRawValue();
          this.papeleiraApi
            .salvarPlano({
              papeleiraId: salva.id,
              tipoServico: p.tipoServico,
              regraCiclo: p.regraCiclo,
              periodicidadeDias: Number(p.periodicidadeDias),
              vigenciaInicio: p.vigenciaInicio,
              diasAvisoPrevio: Number(p.diasAvisoPrevio),
              ativo: true,
            })
            .subscribe({
              next: (planoSalvo) => {
                this.salvando.set(false);
                this.voltarParaLista();
                this.ok.set(
                  `Papeleira ${salva.codigo} cadastrada com periodicidade de ${this.tipoServicoLabels[planoSalvo.tipoServico]} (1º vencimento: ${planoSalvo.proximoVencimento}).${aviso}`,
                );
                this.carregar(0);
              },
              error: () => {
                this.salvando.set(false);
                this.voltarParaLista();
                this.ok.set(
                  `Papeleira ${salva.codigo} cadastrada, mas não foi possível salvar a periodicidade inicial.${aviso}`,
                );
                this.carregar(0);
              },
            });
          return;
        }
        this.salvando.set(false);
        this.voltarParaLista();
        this.ok.set(
          (id == null
            ? `Papeleira ${salva.codigo} cadastrada.`
            : `Papeleira ${salva.codigo} atualizada com auditoria.`) + aviso,
        );
        this.carregar(0);
      },
      error: (err: unknown) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao salvar papeleira'));
      },
    });
  }

  onArquivoShapefileSelecionado(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    this.arquivoShapefile.set(input.files?.[0] ?? null);
    this.previaImportacao.set(null);
    this.resultadoImportacao.set(null);
  }

  gerarPreviaShapefile(): void {
    const arquivo = this.arquivoShapefile();
    const raw = this.formImportacao.getRawValue();
    if (!raw.setorId || raw.setorId < 1) {
      this.erro.set('Selecione o setor de Papeleiras para a importação.');
      return;
    }
    if (!arquivo) {
      this.erro.set('Selecione um arquivo .zip contendo .shp, .shx, .dbf e .prj.');
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    this.resultadoImportacao.set(null);
    this.papeleiraApi
      .preVisualizarImportacao(Number(raw.setorId), arquivo, {
        atributoCodigo: raw.atributoCodigo,
        atributoQr: raw.atributoQr,
        atributoEndereco: raw.atributoEndereco,
        atributoBairro: raw.atributoBairro,
        atributoLote: raw.atributoLote,
        atributoRpa: raw.atributoRpa,
        atributoContrato: raw.atributoContrato,
      })
      .subscribe({
        next: (previa) => {
          this.salvando.set(false);
          this.previaImportacao.set(previa);
        },
        error: (err: unknown) => {
          this.salvando.set(false);
          this.previaImportacao.set(null);
          this.erro.set(mensagemHttp(err, 'Falha ao ler o Shapefile'));
        },
      });
  }

  itensElegiveisConfirmacao(): PapeleiraImportacaoConfirmarItem[] {
    const previa = this.previaImportacao();
    if (!previa) {
      return [];
    }
    const incluirAtualizaveis = this.atualizarExistentes();
    return previa.itens
      .filter((item) => {
        if (item.latitude == null || item.longitude == null || !item.codigo) {
          return false;
        }
        return item.status === 'VALIDO' || (incluirAtualizaveis && item.status === 'ATUALIZAVEL');
      })
      .map((item) => ({
        indice: item.indice,
        codigo: item.codigo!,
        qrCode: item.qrCode,
        latitude: item.latitude!,
        longitude: item.longitude!,
        endereco: item.endereco,
        bairro: item.bairro,
        lote: item.lote,
        rpa: item.rpa,
        codigoContrato: item.codigoContrato,
      }));
  }

  confirmarImportacaoShapefile(): void {
    const previa = this.previaImportacao();
    const itens = this.itensElegiveisConfirmacao();
    if (!previa || itens.length === 0) {
      this.erro.set('Não há pontos válidos para confirmar neste lote.');
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    this.papeleiraApi
      .confirmarImportacao({
        setorId: previa.setorId,
        atualizarExistentes: this.atualizarExistentes(),
        itens,
      })
      .subscribe({
        next: (resultado) => {
          this.salvando.set(false);
          this.resultadoImportacao.set(resultado);
          this.ok.set(
            `Importação concluída: ${resultado.incluidos} incluída(s), ${resultado.atualizados} atualizada(s), ${resultado.rejeitados} rejeitada(s).`,
          );
          this.carregar(0);
        },
        error: (err: unknown) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao confirmar a importação'));
        },
      });
  }

  abrirModalInativar(papeleira: Papeleira): void {
    this.inativandoAlvo.set(papeleira);
    this.motivoInativacao.set('');
  }

  fecharModalInativar(): void {
    this.inativandoAlvo.set(null);
    this.motivoInativacao.set('');
  }

  confirmarInativacao(): void {
    const alvo = this.inativandoAlvo();
    if (!alvo) {
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    this.papeleiraApi.inativar(alvo.id, this.motivoInativacao()).subscribe({
      next: () => {
        this.salvando.set(false);
        this.fecharModalInativar();
        this.ok.set(`Papeleira ${alvo.codigo} inativada preservando histórico.`);
        this.carregar(this.paginaAtual());
      },
      error: (err: unknown) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao inativar papeleira'));
      },
    });
  }

  onPontoListaClicado(ponto: PontoMapaPapeleira): void {
    if (typeof ponto.id === 'number') {
      void this.router.navigate(['/org/papeleiras', ponto.id]);
    }
  }

  classeStatusPreview(status: string): string {
    switch (status) {
      case 'VALIDO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'ATUALIZAVEL':
        return 'bg-amber-50 text-amber-800 border-amber-200';
      default:
        return 'bg-rose-50 text-rose-700 border-rose-200';
    }
  }

  resumoRegiao(item: Papeleira): string {
    return [item.lote ? `Lote ${item.lote}` : '', item.rpa || '', item.codigoContrato || '']
      .filter((parte) => parte.length > 0)
      .join(' · ') || '—';
  }
}
