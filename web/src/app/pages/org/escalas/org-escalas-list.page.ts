import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  FormsModule,
  ReactiveFormsModule,
  Validators,
} from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import {
  Colaborador,
  DIA_SEMANA_OPCOES,
  DiaSemana,
  Escala,
  EscalaPapeleiraServicoRequest,
  MODO_SELECAO_PAPELEIRA_LABELS,
  ModoSelecaoPapeleira,
  Setor,
  TIPO_ESCALA_LABELS,
  TURNO_LABELS,
  TURNO_OPCOES,
  TipoEscala,
  Trecho,
  Turno,
  rotuloSetor,
} from '../../../models/cadastros-operacionais';
import { EmpresaModulo, OrganizacaoUsuario } from '../../../models/organizacao';
import {
  Papeleira,
  PapeleiraAlerta,
  SITUACAO_PRAZO_LABELS,
  SituacaoPrazoPapeleira,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoServicoPapeleira,
} from '../../../models/papeleira';
import { AutenticacaoService } from '../../../services/autenticacao.service';
import { CadastrosOperacionaisApiService } from '../../../services/cadastros-operacionais-api.service';
import { hojeIso as hoje } from '../../../services/data-local';
import { mensagemHttp } from '../../../services/http-erro';
import { OrganizacaoApiService } from '../../../services/organizacao-api.service';
import { PapeleiraApiService } from '../../../services/papeleira-api.service';

function minLengthArray(min: number) {
  return (control: AbstractControl) => {
    const valor = control.value as unknown;
    return Array.isArray(valor) && valor.length >= min ? null : { minLengthArray: true };
  };
}

export type VisaoEscala = 'dia' | 'frequencias';

interface ChecklistPublicadoOpcao {
  versaoId: number;
  modeloCodigo: string;
  modeloNome: string;
  tipoServico: TipoServicoPapeleira;
  numeroVersao: number;
}

interface ServicoOpcao {
  codigo: string;
  nome: string;
}

const MODULOS_OPERACIONAIS_ESCALA = new Set(['VARRIACAO_VIAS', 'COLETA_PAPELEIRAS']);

@Component({
  selector: 'app-org-escalas-list-page',
  imports: [DatePipe, FormsModule, ReactiveFormsModule, RouterLink],
  templateUrl: './org-escalas-list.page.html',
})
export class OrgEscalasListPage implements OnInit {
  private readonly api = inject(CadastrosOperacionaisApiService);
  private readonly orgApi = inject(OrganizacaoApiService);
  private readonly papeleiraApi = inject(PapeleiraApiService);
  private readonly auth = inject(AutenticacaoService);
  private readonly fb = inject(FormBuilder);
  private readonly router = inject(Router);

  readonly turnoOpcoes = TURNO_OPCOES;
  readonly turnoLabels = TURNO_LABELS;
  readonly tipoLabels = TIPO_ESCALA_LABELS;
  readonly diaSemanaOpcoes = DIA_SEMANA_OPCOES;
  readonly rotuloSetor = rotuloSetor;
  readonly tipoServicoPapLabels = TIPO_SERVICO_PAPELEIRA_LABELS;
  readonly modoSelecaoPapLabels = MODO_SELECAO_PAPELEIRA_LABELS;
  readonly situacaoPrazoLabels = SITUACAO_PRAZO_LABELS;

  readonly tiposServicoPap: TipoServicoPapeleira[] = [
    'HIGIENIZACAO',
    'VISTORIA',
    'MANUTENCAO_PREVENTIVA',
  ];

  readonly visao = signal<VisaoEscala>('dia');
  readonly carregando = signal(true);
  readonly salvando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly ok = signal<string | null>(null);

  readonly escalas = signal<Escala[]>([]);
  readonly setores = signal<Setor[]>([]);
  readonly colaboradores = signal<Colaborador[]>([]);
  readonly supervisores = signal<OrganizacaoUsuario[]>([]);
  readonly trechosDoSetor = signal<Trecho[]>([]);
  readonly modulosContratados = signal<EmpresaModulo[]>([]);

  // Papeleiras — checklists publicados, pontos do setor e alertas de vencimento
  readonly temPapeleiras = computed(() => this.auth.temModulo('COLETA_PAPELEIRAS'));
  readonly checklistsPublicados = signal<ChecklistPublicadoOpcao[]>([]);
  readonly papeleirasDoSetor = signal<Papeleira[]>([]);
  readonly alertasPapeleiras = signal<PapeleiraAlerta[]>([]);
  readonly alertasExpandido = signal(false);
  readonly modoSelecaoPap = signal<ModoSelecaoPapeleira>('TODAS_ATIVAS');
  readonly papeleiraIdsSelecionadas = signal<number[]>([]);
  readonly buscaPapeleiraManual = signal('');
  readonly servicosPapSelecionados = signal<Record<TipoServicoPapeleira, boolean>>({
    HIGIENIZACAO: false,
    VISTORIA: false,
    MANUTENCAO_PREVENTIVA: false,
  });
  readonly checklistPorServico = signal<Record<TipoServicoPapeleira, number>>({
    HIGIENIZACAO: 0,
    VISTORIA: 0,
    MANUTENCAO_PREVENTIVA: 0,
  });

  readonly mostrarForm = signal(false);
  readonly filtroModuloCodigo = signal('');
  readonly formModuloCodigo = signal('VARRIACAO_VIAS');

  readonly filtro = this.fb.nonNullable.group({
    data: [hoje()],
    moduloCodigo: [''],
    setorId: [0],
    tipo: ['' as TipoEscala | ''],
  });

  readonly form = this.fb.nonNullable.group({
    moduloCodigo: ['VARRIACAO_VIAS'],
    tipo: ['AVULSA' as TipoEscala, [Validators.required]],
    data: [hoje(), [Validators.required]],
    diasSemana: this.fb.nonNullable.control<DiaSemana[]>([]),
    turno: ['MANHA' as Turno, [Validators.required]],
    setorId: [0, [Validators.required, Validators.min(1)]],
    colaboradorIds: this.fb.nonNullable.control<number[]>([], minLengthArray(1)),
    trechoIds: this.fb.nonNullable.control<number[]>([]),
    supervisorUsuarioId: [0, [Validators.required, Validators.min(1)]],
    publicarImediatamente: [true],
  });

  readonly servicosDisponiveis = computed<ServicoOpcao[]>(() => {
    const mapa = new Map<string, string>();
    for (const m of this.modulosContratados()) {
      const cod = m.codigo?.toUpperCase();
      if (cod && MODULOS_OPERACIONAIS_ESCALA.has(cod)) {
        mapa.set(cod, m.nome);
      }
    }
    for (const s of this.setores()) {
      const cod = s.moduloCodigo?.toUpperCase();
      if (cod && !mapa.has(cod)) {
        mapa.set(cod, s.moduloNome || this.rotuloModulo(cod));
      }
    }
    return [...mapa.entries()].map(([codigo, nome]) => ({ codigo, nome }));
  });

  readonly setoresFiltradosNoFiltro = computed(() => {
    const cod = this.filtroModuloCodigo().toUpperCase();
    if (!cod) {
      return this.setores();
    }
    return this.setores().filter((s) => s.moduloCodigo?.toUpperCase() === cod);
  });

  readonly setoresDoForm = computed(() => {
    const cod = this.formModuloCodigo().toUpperCase();
    if (!cod) {
      return this.setores();
    }
    return this.setores().filter((s) => s.moduloCodigo?.toUpperCase() === cod);
  });

  readonly formEhPapeleiras = computed(
    () => this.formModuloCodigo().toUpperCase() === 'COLETA_PAPELEIRAS',
  );

  readonly quantidadeServicosPapSelecionados = computed(() => {
    const mapa = this.servicosPapSelecionados();
    return this.tiposServicoPap.filter((t) => mapa[t]).length;
  });

  readonly papeleirasFiltradasManual = computed(() => {
    const termo = this.buscaPapeleiraManual().trim().toLowerCase();
    const lista = this.papeleirasDoSetor();
    if (!termo) {
      return lista;
    }
    return lista.filter(
      (p) =>
        p.codigo.toLowerCase().includes(termo) ||
        (p.endereco ?? '').toLowerCase().includes(termo) ||
        (p.bairro ?? '').toLowerCase().includes(termo),
    );
  });

  readonly resumoAlertasPap = computed(() => {
    const lista = this.alertasPapeleiras();
    return {
      total: lista.length,
      vencidas: lista.filter((a) => a.situacaoPrazo === 'VENCIDA').length,
      aVencer: lista.filter((a) => a.situacaoPrazo === 'A_VENCER').length,
    };
  });

  ngOnInit(): void {
    this.carregarBases();
    this.carregar();

    this.filtro.controls.moduloCodigo.valueChanges.subscribe((modulo) => {
      this.filtroModuloCodigo.set(modulo ?? '');
      this.filtro.controls.setorId.setValue(0, { emitEvent: false });
      this.carregar();
    });
    this.filtro.controls.setorId.valueChanges.subscribe(() => this.carregar());
    this.filtro.controls.tipo.valueChanges.subscribe(() => this.carregar());
    this.filtro.controls.data.valueChanges.subscribe(() => {
      if (this.visao() === 'dia') {
        this.carregar();
      }
    });
    this.form.controls.tipo.valueChanges.subscribe((tipo) => this.aplicarValidadoresTipo(tipo));
    this.form.controls.moduloCodigo.valueChanges.subscribe((modulo) => this.aoTrocarServicoForm(modulo));
    this.form.controls.setorId.valueChanges.subscribe((setorId) => this.aoTrocarSetorForm(Number(setorId)));
  }

  mostrarDia(): void {
    this.visao.set('dia');
    this.carregar();
  }

  mostrarFrequencias(): void {
    this.visao.set('frequencias');
    this.carregar();
  }

  carregarBases(): void {
    this.orgApi.listarModulosContratados().subscribe({
      next: (lista) => this.modulosContratados.set(lista),
      error: () => this.modulosContratados.set([]),
    });
    this.api.listarSetores().subscribe({
      next: (lista) => this.setores.set(lista.filter((s) => s.ativo)),
    });
    this.api.listarColaboradores().subscribe({
      next: (lista) => this.colaboradores.set(lista.filter((c) => c.ativo)),
    });
    this.orgApi.listarUsuarios().subscribe({
      next: (lista) => this.supervisores.set(lista.filter((u) => u.ativo)),
    });
    if (this.temPapeleiras()) {
      this.carregarChecklistsEAlertasPapeleiras();
    }
  }

  carregarChecklistsEAlertasPapeleiras(): void {
    this.papeleiraApi.listarChecklists({ ativo: true }).subscribe({
      next: (modelos) => {
        const publicadas: ChecklistPublicadoOpcao[] = [];
        for (const m of modelos) {
          for (const v of m.versoes) {
            if (v.status === 'PUBLICADA') {
              publicadas.push({
                versaoId: v.id,
                modeloCodigo: m.codigo,
                modeloNome: m.nome,
                tipoServico: m.tipoServico,
                numeroVersao: v.numeroVersao,
              });
            }
          }
        }
        this.checklistsPublicados.set(publicadas);
        this.ajustarChecklistsPadrao();
      },
      error: () => this.checklistsPublicados.set([]),
    });
    this.papeleiraApi.listarAlertas().subscribe({
      next: (lista) => this.alertasPapeleiras.set(lista),
      error: () => this.alertasPapeleiras.set([]),
    });
  }

  carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    const raw = this.filtro.getRawValue();
    const frequencias = this.visao() === 'frequencias';
    this.api
      .listarEscalas({
        data: frequencias ? undefined : raw.data || undefined,
        setorId: raw.setorId || undefined,
        tipo: frequencias ? 'FREQUENCIA' : raw.tipo || undefined,
        moduloCodigo: raw.moduloCodigo || undefined,
      })
      .subscribe({
        next: (lista) => {
          this.escalas.set(lista);
          this.carregando.set(false);
        },
        error: (erro: unknown) => {
          this.erro.set(mensagemHttp(erro, 'Falha ao listar escalas'));
          this.carregando.set(false);
        },
      });
  }

  limparFiltros(): void {
    this.filtroModuloCodigo.set('');
    this.filtro.reset({
      data: this.visao() === 'dia' ? hoje() : '',
      moduloCodigo: '',
      setorId: 0,
      tipo: '',
    });
    this.carregar();
  }

  abrirForm(opcoes?: {
    moduloCodigo?: string;
    setorId?: number;
    modoSelecaoPap?: ModoSelecaoPapeleira;
  }): void {
    const tipoInicial: TipoEscala = this.visao() === 'frequencias' ? 'FREQUENCIA' : 'AVULSA';
    const moduloPadrao =
      opcoes?.moduloCodigo ||
      this.filtroModuloCodigo() ||
      this.servicosDisponiveis()[0]?.codigo ||
      'VARRIACAO_VIAS';

    this.formModuloCodigo.set(moduloPadrao);

    const setoresCandidatos = this.setores().filter(
      (s) => s.moduloCodigo?.toUpperCase() === moduloPadrao.toUpperCase(),
    );
    const setorInicial = opcoes?.setorId ?? setoresCandidatos[0]?.id ?? 0;

    this.form.reset(
      {
        moduloCodigo: moduloPadrao,
        tipo: tipoInicial,
        data: this.filtro.controls.data.value || hoje(),
        diasSemana: [],
        turno: 'MANHA',
        setorId: setorInicial,
        colaboradorIds: [],
        trechoIds: [],
        supervisorUsuarioId: this.supervisores()[0]?.id ?? 0,
        publicarImediatamente: true,
      },
      { emitEvent: false },
    );

    this.modoSelecaoPap.set(opcoes?.modoSelecaoPap ?? 'TODAS_ATIVAS');
    this.papeleiraIdsSelecionadas.set([]);
    this.buscaPapeleiraManual.set('');
    this.ajustarChecklistsPadrao();
    this.aplicarValidadoresTipo(tipoInicial);
    this.aoTrocarSetorForm(setorInicial);
    this.mostrarForm.set(true);
  }

  abrirEscalaParaVencidas(setorId?: number): void {
    this.abrirForm({
      moduloCodigo: 'COLETA_PAPELEIRAS',
      setorId,
      modoSelecaoPap: 'VENCIDAS_A_VENCER',
    });
  }

  fecharForm(): void {
    this.mostrarForm.set(false);
  }

  selecionarServicoForm(codigo: string): void {
    this.formModuloCodigo.set(codigo);
    this.form.controls.moduloCodigo.setValue(codigo);
  }

  checklistsDoServico(tipo: TipoServicoPapeleira): ChecklistPublicadoOpcao[] {
    return this.checklistsPublicados().filter((c) => c.tipoServico === tipo);
  }

  toggleServicoPap(tipo: TipoServicoPapeleira, marcado: boolean): void {
    this.servicosPapSelecionados.set({
      ...this.servicosPapSelecionados(),
      [tipo]: marcado,
    });
    if (marcado && !this.checklistPorServico()[tipo]) {
      const primeiro = this.checklistsDoServico(tipo)[0];
      if (primeiro) {
        this.selecionarChecklistDoServico(tipo, primeiro.versaoId);
      }
    }
  }

  selecionarChecklistDoServico(tipo: TipoServicoPapeleira, versaoId: number): void {
    this.checklistPorServico.set({
      ...this.checklistPorServico(),
      [tipo]: Number(versaoId),
    });
  }

  togglePapeleiraManual(id: number, marcado: boolean): void {
    const atual = this.papeleiraIdsSelecionadas();
    this.papeleiraIdsSelecionadas.set(
      marcado ? [...new Set([...atual, id])] : atual.filter((item) => item !== id),
    );
  }

  selecionarTodasPapeleirasManuais(): void {
    this.papeleiraIdsSelecionadas.set(this.papeleirasFiltradasManual().map((p) => p.id));
  }

  limparPapeleirasManuais(): void {
    this.papeleiraIdsSelecionadas.set([]);
  }

  registrarAvisoAlerta(alerta: PapeleiraAlerta): void {
    this.papeleiraApi.registrarEnvioAviso(alerta.planoId).subscribe({
      next: () => {
        this.ok.set(`Aviso registrado para ${alerta.papeleiraCodigo} sem duplicidade.`);
        this.carregarChecklistsEAlertasPapeleiras();
      },
      error: (err) => this.erro.set(mensagemHttp(err, 'Falha ao registrar aviso')),
    });
  }

  colaboradoresSelecionados(): number[] {
    return this.form.controls.colaboradorIds.value;
  }

  todosColaboradoresSelecionados(): boolean {
    const ativos = this.colaboradores();
    return ativos.length > 0 && ativos.every((c) => this.colaboradoresSelecionados().includes(c.id));
  }

  toggleTodosColaboradores(marcado: boolean): void {
    this.form.controls.colaboradorIds.setValue(marcado ? this.colaboradores().map((c) => c.id) : []);
    this.form.controls.colaboradorIds.markAsTouched();
  }

  toggleColaborador(id: number, marcado: boolean): void {
    const atual = this.colaboradoresSelecionados();
    const proximo = marcado ? [...atual, id] : atual.filter((item) => item !== id);
    this.form.controls.colaboradorIds.setValue([...new Set(proximo)]);
    this.form.controls.colaboradorIds.markAsTouched();
  }

  trechosSelecionados(): number[] {
    return this.form.controls.trechoIds.value;
  }

  todosTrechosSelecionados(): boolean {
    const trechos = this.trechosDoSetor();
    return trechos.length > 0 && trechos.every((t) => this.trechosSelecionados().includes(t.id));
  }

  toggleTodosTrechos(marcado: boolean): void {
    this.form.controls.trechoIds.setValue(marcado ? this.trechosDoSetor().map((t) => t.id) : []);
    this.form.controls.trechoIds.markAsTouched();
  }

  toggleTrecho(id: number, marcado: boolean): void {
    const atual = this.trechosSelecionados();
    const proximo = marcado ? [...atual, id] : atual.filter((item) => item !== id);
    this.form.controls.trechoIds.setValue([...new Set(proximo)]);
    this.form.controls.trechoIds.markAsTouched();
  }

  diasSelecionados(): DiaSemana[] {
    return this.form.controls.diasSemana.value;
  }

  toggleDiaSemana(dia: DiaSemana, marcado: boolean): void {
    const atual = this.diasSelecionados();
    const proximo = marcado ? [...atual, dia] : atual.filter((item) => item !== dia);
    this.form.controls.diasSemana.setValue([...new Set(proximo)]);
    this.form.controls.diasSemana.markAsTouched();
  }

  rotuloModulo(codigo?: string | null): string {
    switch (codigo?.toUpperCase()) {
      case 'COLETA_PAPELEIRAS':
        return 'Papeleiras';
      case 'VARRIACAO_VIAS':
        return 'Varrição';
      default:
        return codigo || 'Varrição';
    }
  }

  nomesColaboradores(escala: Escala): string {
    if (escala.moduloCodigo === 'COLETA_PAPELEIRAS' && escala.colaboradores.length === 0) {
      if (escala.papeleiraServicos?.length) {
        return escala.papeleiraServicos
          .map((s) => this.tipoServicoPapLabels[s.tipoServico])
          .join(' + ');
      }
      return 'Supervisor em campo (celular/GPS)';
    }
    return escala.colaboradores.map((c) => c.nome).join(', ') || '—';
  }

  codigosLutocar(escala: Escala): string {
    if (escala.moduloCodigo === 'COLETA_PAPELEIRAS') {
      if (escala.papeleiraModoSelecao) {
        return this.modoSelecaoPapLabels[escala.papeleiraModoSelecao];
      }
      return 'Sem Lutocar';
    }
    return [...new Set(escala.colaboradores.map((c) => c.equipamentoCodigo).filter(Boolean))].join(', ') || '—';
  }

  rotuloDias(escala: Escala): string {
    if (!escala.diasSemana?.length) {
      return '—';
    }
    const labels = new Map(this.diaSemanaOpcoes.map((d) => [d.valor, d.label]));
    return escala.diasSemana.map((dia) => labels.get(dia) ?? dia).join(', ');
  }

  classeSituacaoPrazo(situacao: SituacaoPrazoPapeleira): string {
    switch (situacao) {
      case 'VENCIDA':
        return 'border-rose-200 bg-rose-50 text-rose-700';
      case 'A_VENCER':
        return 'border-amber-200 bg-amber-50 text-amber-800';
      default:
        return 'border-slate-200 bg-slate-100 text-slate-600';
    }
  }

  criar(): void {
    this.erro.set(null);
    this.ok.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    const frequencia = raw.tipo === 'FREQUENCIA';
    const ehPap = this.formEhPapeleiras();

    let papeleiraServicos: EscalaPapeleiraServicoRequest[] | null = null;
    let papeleiraModoSelecao: ModoSelecaoPapeleira | null = null;
    let papeleiraIds: number[] | null = null;

    if (ehPap) {
      const selecionados = this.servicosPapSelecionados();
      const checklists = this.checklistPorServico();
      papeleiraServicos = this.tiposServicoPap
        .filter((t) => selecionados[t])
        .map((t) => ({
          tipoServico: t,
          checklistVersaoId: checklists[t] || null,
        }));
      if (papeleiraServicos.length === 0) {
        this.erro.set('Selecione ao menos um serviço de Papeleiras com checklist publicado.');
        return;
      }
      if (papeleiraServicos.some((s) => !s.checklistVersaoId)) {
        this.erro.set('Selecione uma versão publicada de checklist para cada serviço marcado.');
        return;
      }
      papeleiraModoSelecao = this.modoSelecaoPap();
      if (papeleiraModoSelecao === 'MANUAL') {
        papeleiraIds = this.papeleiraIdsSelecionadas();
        if (papeleiraIds.length === 0) {
          this.erro.set('Selecione ao menos uma papeleira no modo de seleção manual.');
          return;
        }
      }
    }

    this.salvando.set(true);
    this.api
      .criarEscala({
        tipo: raw.tipo,
        data: frequencia ? null : raw.data,
        diasSemana: frequencia ? raw.diasSemana : [],
        turno: raw.turno,
        setorId: Number(raw.setorId),
        colaboradorIds: ehPap ? [] : raw.colaboradorIds,
        trechoIds: ehPap ? [] : raw.trechoIds,
        supervisorUsuarioId: Number(raw.supervisorUsuarioId),
        ativo: true,
        papeleiraModoSelecao,
        papeleiraServicos,
        papeleiraIds,
        publicarImediatamente: frequencia ? true : raw.publicarImediatamente,
      })
      .subscribe({
        next: (escala) => {
          this.salvando.set(false);
          this.fecharForm();
          void this.router.navigate(['/org/escalas', escala.id]);
        },
        error: (erro: unknown) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(erro, 'Falha ao criar escala'));
        },
      });
  }

  private aoTrocarServicoForm(moduloCodigo: string): void {
    this.formModuloCodigo.set(moduloCodigo);
    if (moduloCodigo.toUpperCase() === 'COLETA_PAPELEIRAS' && this.checklistsPublicados().length === 0) {
      this.carregarChecklistsEAlertasPapeleiras();
    }
    const setoresDoServico = this.setores().filter(
      (s) => s.moduloCodigo?.toUpperCase() === moduloCodigo.toUpperCase(),
    );
    const proximoSetorId = setoresDoServico[0]?.id ?? 0;
    this.form.controls.setorId.setValue(proximoSetorId, { emitEvent: false });
    this.aoTrocarSetorForm(proximoSetorId);
  }

  private aoTrocarSetorForm(setorId: number): void {
    this.form.controls.trechoIds.setValue([]);
    const ehPap = this.formEhPapeleiras();

    if (ehPap) {
      this.form.controls.colaboradorIds.clearValidators();
      this.form.controls.colaboradorIds.setValue([]);
      this.trechosDoSetor.set([]);
      this.aplicarValidadorTrechos(false);
      this.carregarPapeleirasDoSetor(setorId);
    } else {
      this.form.controls.colaboradorIds.setValidators(minLengthArray(1));
      this.papeleirasDoSetor.set([]);
      this.papeleiraIdsSelecionadas.set([]);
      if (!setorId) {
        this.trechosDoSetor.set([]);
        this.aplicarValidadorTrechos(false);
      } else {
        this.api.listarTrechos(setorId).subscribe({
          next: (lista) => {
            const ativos = lista.filter((t) => t.ativo);
            this.trechosDoSetor.set(ativos);
            this.aplicarValidadorTrechos(ativos.length > 0);
          },
          error: () => {
            this.trechosDoSetor.set([]);
            this.aplicarValidadorTrechos(false);
          },
        });
      }
    }
    this.form.controls.colaboradorIds.updateValueAndValidity({ emitEvent: false });
  }

  private carregarPapeleirasDoSetor(setorId: number): void {
    this.papeleiraIdsSelecionadas.set([]);
    if (!setorId) {
      this.papeleirasDoSetor.set([]);
      return;
    }
    this.papeleiraApi.listar({ setorId, ativo: true, page: 0, size: 500 }).subscribe({
      next: (res) => this.papeleirasDoSetor.set(res.itens),
      error: () => this.papeleirasDoSetor.set([]),
    });
  }

  private ajustarChecklistsPadrao(): void {
    const mapaChecklist: Record<TipoServicoPapeleira, number> = {
      ...this.checklistPorServico(),
    };
    const selecionados: Record<TipoServicoPapeleira, boolean> = {
      ...this.servicosPapSelecionados(),
    };
    let algumMarcado = false;
    for (const tipo of this.tiposServicoPap) {
      const opcoes = this.checklistsDoServico(tipo);
      if (opcoes.length === 0) {
        mapaChecklist[tipo] = 0;
        selecionados[tipo] = false;
      } else {
        if (!opcoes.some((c) => c.versaoId === mapaChecklist[tipo])) {
          mapaChecklist[tipo] = opcoes[0].versaoId;
        }
        if (selecionados[tipo]) {
          algumMarcado = true;
        }
      }
    }
    if (!algumMarcado) {
      for (const tipo of this.tiposServicoPap) {
        if (this.checklistsDoServico(tipo).length > 0) {
          selecionados[tipo] = true;
        }
      }
    }
    this.checklistPorServico.set(mapaChecklist);
    this.servicosPapSelecionados.set(selecionados);
  }

  private aplicarValidadoresTipo(tipo: TipoEscala): void {
    if (tipo === 'FREQUENCIA') {
      this.form.controls.data.clearValidators();
      this.form.controls.diasSemana.setValidators(minLengthArray(1));
    } else {
      this.form.controls.data.setValidators([Validators.required]);
      this.form.controls.diasSemana.clearValidators();
    }
    this.form.controls.data.updateValueAndValidity({ emitEvent: false });
    this.form.controls.diasSemana.updateValueAndValidity({ emitEvent: false });
  }

  private aplicarValidadorTrechos(obrigatorio: boolean): void {
    if (obrigatorio) {
      this.form.controls.trechoIds.setValidators(minLengthArray(1));
    } else {
      this.form.controls.trechoIds.clearValidators();
    }
    this.form.controls.trechoIds.updateValueAndValidity({ emitEvent: false });
  }
}
