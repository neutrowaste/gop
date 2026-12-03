import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { Setor, rotuloSetor } from '../../../models/cadastros-operacionais';
import {
  ChecklistItemRequest,
  ChecklistModelo,
  ChecklistVersao,
  EXIGENCIA_EVIDENCIA_LABELS,
  ExigenciaEvidenciaChecklist,
  Papeleira,
  PapeleiraAlerta,
  PapeleiraPlano,
  PapeleiraPlanoLoteResponse,
  ParametroPapeleira,
  REGRA_CICLO_LABELS,
  RegraCicloPapeleira,
  SITUACAO_PRAZO_LABELS,
  STATUS_VERSAO_CHECKLIST_LABELS,
  SituacaoPrazoPapeleira,
  TIPO_RESPOSTA_CHECKLIST_LABELS,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoRespostaChecklist,
  TipoServicoPapeleira,
} from '../../../models/papeleira';
import { AutenticacaoService } from '../../../services/autenticacao.service';
import { CadastrosOperacionaisApiService } from '../../../services/cadastros-operacionais-api.service';
import { mensagemHttp } from '../../../services/http-erro';
import { PapeleiraApiService } from '../../../services/papeleira-api.service';

type AbaConfig = 'checklists' | 'frequencias' | 'parametros';

interface ItemEditavelChecklist extends ChecklistItemRequest {
  uid: number;
}

const ROTULOS_PARAMETRO: Record<string, { titulo: string; unidade?: string }> = {
  papeleira_raio_proximidade_metros: {
    titulo: 'Raio de proximidade GPS',
    unidade: 'metros',
  },
  papeleira_precisao_maxima_gps_metros: {
    titulo: 'Precisão máxima aceita do GPS',
    unidade: 'metros',
  },
  papeleira_bloquear_fora_raio: {
    titulo: 'Bloquear execução fora do raio',
  },
  papeleira_exigir_qr_code: {
    titulo: 'Exigir leitura de QR Code em campo',
  },
  papeleira_dias_aviso_vencimento: {
    titulo: 'Antecedência padrão de aviso de vencimento',
    unidade: 'dias',
  },
  papeleira_destinatarios_alerta: {
    titulo: 'Destinatários dos alertas de vencimento',
  },
};

@Component({
  selector: 'app-org-papeleiras-config-page',
  imports: [DatePipe, FormsModule, ReactiveFormsModule, RouterLink, RouterLinkActive],
  templateUrl: './org-papeleiras-config.page.html',
})
export class OrgPapeleirasConfigPage implements OnInit {
  private readonly papeleiraApi = inject(PapeleiraApiService);
  private readonly cadastrosApi = inject(CadastrosOperacionaisApiService);
  private readonly auth = inject(AutenticacaoService);
  private readonly fb = inject(FormBuilder);

  readonly rotuloSetor = rotuloSetor;
  readonly ehAdminEmpresa = this.auth.ehAdminEmpresa;

  readonly tipoServicoLabels = TIPO_SERVICO_PAPELEIRA_LABELS;
  readonly regraCicloLabels = REGRA_CICLO_LABELS;
  readonly situacaoPrazoLabels = SITUACAO_PRAZO_LABELS;
  readonly tipoRespostaLabels = TIPO_RESPOSTA_CHECKLIST_LABELS;
  readonly exigenciaEvidenciaLabels = EXIGENCIA_EVIDENCIA_LABELS;
  readonly statusVersaoLabels = STATUS_VERSAO_CHECKLIST_LABELS;

  readonly tiposServico: TipoServicoPapeleira[] = [
    'HIGIENIZACAO',
    'VISTORIA',
    'MANUTENCAO_PREVENTIVA',
  ];
  readonly regrasCiclo: RegraCicloPapeleira[] = ['INTERVALO_EXECUCAO', 'CICLO_FIXO'];
  readonly tiposResposta: TipoRespostaChecklist[] = [
    'SIM_NAO_NA',
    'CONFORME_NAO_CONFORME',
    'REPARO_TROCA',
    'TEXTO',
    'NUMERO',
  ];
  readonly exigenciasEvidencia: ExigenciaEvidenciaChecklist[] = [
    'NENHUMA',
    'SEMPRE',
    'QUANDO_SIM',
    'QUANDO_NAO_CONFORME',
    'QUANDO_DANO',
  ];

  readonly aba = signal<AbaConfig>('checklists');
  readonly erro = signal<string | null>(null);
  readonly ok = signal<string | null>(null);
  readonly salvando = signal(false);

  // Dados auxiliares
  readonly setores = signal<Setor[]>([]);
  readonly papeleirasAtivas = signal<Papeleira[]>([]);

  // --- Aba 1: Checklists Versionados (WEB-08 / WEB-09) ---
  readonly checklists = signal<ChecklistModelo[]>([]);
  readonly carregandoChecklists = signal(true);
  readonly criandoModelo = signal(false);
  readonly modeloSelecionadoId = signal<number | null>(null);
  readonly versaoSelecionadaId = signal<number | null>(null);
  readonly vigenciaInicioEdit = signal<string>('');
  readonly vigenciaFimEdit = signal<string>('');
  readonly observacoesVersaoEdit = signal<string>('');
  readonly itensEditaveis = signal<ItemEditavelChecklist[]>([]);
  private proximoUidItem = 1;

  readonly modeloSelecionado = computed(
    () => this.checklists().find((m) => m.id === this.modeloSelecionadoId()) ?? null,
  );
  readonly versaoSelecionada = computed(() => {
    const modelo = this.modeloSelecionado();
    if (!modelo) {
      return null;
    }
    return modelo.versoes.find((v) => v.id === this.versaoSelecionadaId()) ?? modelo.versoes[0] ?? null;
  });
  readonly versaoEditavel = computed(() => this.versaoSelecionada()?.status === 'RASCUNHO');

  readonly formNovoModelo = this.fb.nonNullable.group({
    codigo: ['', [Validators.required, Validators.maxLength(40)]],
    nome: ['', [Validators.required, Validators.maxLength(160)]],
    descricao: [''],
    tipoServico: ['HIGIENIZACAO' as TipoServicoPapeleira, Validators.required],
    codigoContrato: [''],
    preencherItensPadrao: [true],
  });

  // --- Aba 2: Frequências e Alertas (WEB-06 / WEB-10) ---
  readonly planos = signal<PapeleiraPlano[]>([]);
  readonly alertas = signal<PapeleiraAlerta[]>([]);
  readonly carregandoPlanos = signal(false);
  readonly filtroPlanoSetorId = signal<number | null>(null);
  readonly filtroPlanoServico = signal<TipoServicoPapeleira | ''>('');
  readonly filtroPlanoSituacao = signal<SituacaoPrazoPapeleira | ''>('');
  readonly ultimoResultadoLote = signal<PapeleiraPlanoLoteResponse | null>(null);

  readonly formPlanoLote = this.fb.nonNullable.group({
    setorId: [0, [Validators.required, Validators.min(1)]],
    tipoServico: ['HIGIENIZACAO' as TipoServicoPapeleira, Validators.required],
    regraCiclo: ['INTERVALO_EXECUCAO' as RegraCicloPapeleira, Validators.required],
    periodicidadeDias: [15, [Validators.required, Validators.min(1), Validators.max(365)]],
    inicioVigencia: [this.hojeIso()],
    diasAvisoPrevio: [3, [Validators.min(0), Validators.max(90)]],
    sobrescreverExistentes: [false],
  });

  readonly formPlanoIndividual = this.fb.nonNullable.group({
    papeleiraId: [0, [Validators.required, Validators.min(1)]],
    tipoServico: ['HIGIENIZACAO' as TipoServicoPapeleira, Validators.required],
    regraCiclo: ['INTERVALO_EXECUCAO' as RegraCicloPapeleira, Validators.required],
    periodicidadeDias: [15, [Validators.required, Validators.min(1), Validators.max(365)]],
    inicioVigencia: [this.hojeIso()],
    diasAvisoPrevio: [3, [Validators.min(0), Validators.max(90)]],
  });

  readonly resumoAlertas = computed(() => {
    const lista = this.alertas();
    return {
      total: lista.length,
      vencidas: lista.filter((a) => a.situacaoPrazo === 'VENCIDA').length,
      aVencer: lista.filter((a) => a.situacaoPrazo === 'A_VENCER').length,
    };
  });

  // --- Aba 3: Parâmetros Operacionais (WEB-07) ---
  readonly parametros = signal<ParametroPapeleira[]>([]);
  readonly carregandoParametros = signal(false);
  readonly rascunhoParametros = signal<Record<string, string>>({});

  ngOnInit(): void {
    this.carregarAuxiliares();
    this.carregarChecklists();
    this.carregarPlanosEAlertas();
    this.carregarParametros();
  }

  selecionarAba(aba: AbaConfig): void {
    this.aba.set(aba);
    this.erro.set(null);
    this.ok.set(null);
  }

  // ==================== AUXILIARES ====================

  private carregarAuxiliares(): void {
    this.cadastrosApi.listarSetores().subscribe({
      next: (todos) => {
        const setores = todos.filter(
          (setor) => setor.ativo && setor.moduloCodigo?.toUpperCase() === 'COLETA_PAPELEIRAS',
        );
        this.setores.set(setores);
        if (setores.length > 0 && this.formPlanoLote.controls.setorId.value === 0) {
          this.formPlanoLote.controls.setorId.setValue(setores[0].id);
        }
      },
      error: (err) => this.erro.set(mensagemHttp(err, 'Falha ao carregar setores de papeleiras.')),
    });

    this.papeleiraApi.listar({ ativo: true, page: 0, size: 200 }).subscribe({
      next: (pagina) => {
        this.papeleirasAtivas.set(pagina.itens);
        if (pagina.itens.length > 0 && this.formPlanoIndividual.controls.papeleiraId.value === 0) {
          this.formPlanoIndividual.controls.papeleiraId.setValue(pagina.itens[0].id);
        }
      },
      error: () => {
        // Lista de papeleiras auxiliares é opcional para as abas de checklists/parâmetros
      },
    });
  }

  // ==================== CHECKLISTS ====================

  carregarChecklists(selecionarModeloId?: number, selecionarVersaoId?: number): void {
    this.carregandoChecklists.set(true);
    this.papeleiraApi.listarChecklists().subscribe({
      next: (lista) => {
        this.checklists.set(lista);
        this.carregandoChecklists.set(false);
        const alvoModelo =
          (selecionarModeloId && lista.find((m) => m.id === selecionarModeloId)) ||
          lista.find((m) => m.id === this.modeloSelecionadoId()) ||
          lista[0] ||
          null;
        if (alvoModelo) {
          this.selecionarModelo(alvoModelo, selecionarVersaoId);
        } else {
          this.modeloSelecionadoId.set(null);
          this.versaoSelecionadaId.set(null);
          this.itensEditaveis.set([]);
        }
      },
      error: (err) => {
        this.carregandoChecklists.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao carregar modelos de checklist.'));
      },
    });
  }

  selecionarModelo(modelo: ChecklistModelo, versaoIdPreferida?: number): void {
    this.modeloSelecionadoId.set(modelo.id);
    const versao =
      (versaoIdPreferida && modelo.versoes.find((v) => v.id === versaoIdPreferida)) ||
      modelo.versoes[0] ||
      null;
    if (versao) {
      this.selecionarVersao(versao);
    } else {
      this.versaoSelecionadaId.set(null);
      this.itensEditaveis.set([]);
    }
  }

  selecionarVersao(versao: ChecklistVersao): void {
    this.versaoSelecionadaId.set(versao.id);
    this.vigenciaInicioEdit.set(versao.vigenciaInicio ?? '');
    this.vigenciaFimEdit.set(versao.vigenciaFim ?? '');
    this.observacoesVersaoEdit.set(versao.observacoes ?? '');
    this.itensEditaveis.set(
      versao.itens.map((item, idx) => ({
        uid: this.proximoUidItem++,
        ordem: item.ordem ?? idx + 1,
        codigo: item.codigo,
        titulo: item.titulo,
        tipoResposta: item.tipoResposta,
        obrigatorio: item.obrigatorio,
        exigenciaEvidencia: item.exigenciaEvidencia,
        geraManutencaoSeDano: item.geraManutencaoSeDano,
        instrucoes: item.instrucoes ?? '',
      })),
    );
  }

  criarModeloChecklist(): void {
    this.erro.set(null);
    this.ok.set(null);
    if (this.formNovoModelo.invalid) {
      this.formNovoModelo.markAllAsTouched();
      this.erro.set('Preencha código e nome do modelo de checklist.');
      return;
    }
    const v = this.formNovoModelo.getRawValue();
    this.salvando.set(true);
    this.papeleiraApi
      .criarChecklistModelo({
        codigo: v.codigo.trim().toUpperCase(),
        nome: v.nome.trim(),
        descricao: v.descricao.trim() || null,
        tipoServico: v.tipoServico,
        codigoContrato: v.codigoContrato.trim() || null,
        ativo: true,
        preencherItensPadrao: v.preencherItensPadrao,
      })
      .subscribe({
        next: (criado) => {
          this.salvando.set(false);
          this.criandoModelo.set(false);
          this.formNovoModelo.reset({
            codigo: '',
            nome: '',
            descricao: '',
            tipoServico: 'HIGIENIZACAO',
            codigoContrato: '',
            preencherItensPadrao: true,
          });
          this.ok.set(`Modelo ${criado.codigo} criado em rascunho (v1).`);
          this.carregarChecklists(criado.id, criado.versoes[0]?.id);
        },
        error: (err) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao criar modelo de checklist.'));
        },
      });
  }

  adicionarItemChecklist(): void {
    if (!this.versaoEditavel()) {
      return;
    }
    const atual = this.itensEditaveis();
    const ordem = atual.length + 1;
    this.itensEditaveis.set([
      ...atual,
      {
        uid: this.proximoUidItem++,
        ordem,
        codigo: `ITEM_${ordem}`,
        titulo: '',
        tipoResposta: 'CONFORME_NAO_CONFORME',
        obrigatorio: true,
        exigenciaEvidencia: 'QUANDO_NAO_CONFORME',
        geraManutencaoSeDano: false,
        instrucoes: '',
      },
    ]);
  }

  removerItemChecklist(uid: number): void {
    if (!this.versaoEditavel()) {
      return;
    }
    const filtrado = this.itensEditaveis()
      .filter((i) => i.uid !== uid)
      .map((i, idx) => ({ ...i, ordem: idx + 1 }));
    this.itensEditaveis.set(filtrado);
  }

  moverItemChecklist(indice: number, direcao: -1 | 1): void {
    if (!this.versaoEditavel()) {
      return;
    }
    const lista = [...this.itensEditaveis()];
    const destino = indice + direcao;
    if (destino < 0 || destino >= lista.length) {
      return;
    }
    [lista[indice], lista[destino]] = [lista[destino], lista[indice]];
    this.itensEditaveis.set(lista.map((item, idx) => ({ ...item, ordem: idx + 1 })));
  }

  atualizarCampoItem<K extends keyof ItemEditavelChecklist>(
    uid: number,
    campo: K,
    valor: ItemEditavelChecklist[K],
  ): void {
    this.itensEditaveis.set(
      this.itensEditaveis().map((item) => (item.uid === uid ? { ...item, [campo]: valor } : item)),
    );
  }

  salvarVersaoRascunho(): void {
    const modelo = this.modeloSelecionado();
    const versao = this.versaoSelecionada();
    if (!modelo || !versao || versao.status !== 'RASCUNHO') {
      return;
    }
    this.erro.set(null);
    this.ok.set(null);
    const itens = this.itensEditaveis();
    if (itens.length === 0) {
      this.erro.set('Adicione pelo menos um item antes de salvar.');
      return;
    }
    if (itens.some((i) => !i.codigo.trim() || !i.titulo.trim())) {
      this.erro.set('Todos os itens precisam de código e título.');
      return;
    }

    this.salvando.set(true);
    this.papeleiraApi
      .atualizarVersaoRascunho(modelo.id, versao.id, {
        vigenciaInicio: this.vigenciaInicioEdit() || null,
        vigenciaFim: this.vigenciaFimEdit() || null,
        observacoes: this.observacoesVersaoEdit().trim() || null,
        itens: itens.map((item, idx) => ({
          ordem: idx + 1,
          codigo: item.codigo.trim().toUpperCase(),
          titulo: item.titulo.trim(),
          tipoResposta: item.tipoResposta,
          obrigatorio: item.obrigatorio,
          exigenciaEvidencia: item.exigenciaEvidencia,
          geraManutencaoSeDano: item.geraManutencaoSeDano,
          instrucoes: item.instrucoes?.trim() || null,
        })),
      })
      .subscribe({
        next: (salva) => {
          this.salvando.set(false);
          this.ok.set(`Rascunho v${salva.numeroVersao} salvo com ${salva.itens.length} item(ns).`);
          this.carregarChecklists(modelo.id, salva.id);
        },
        error: (err) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao salvar rascunho do checklist.'));
        },
      });
  }

  publicarVersaoAtual(): void {
    const modelo = this.modeloSelecionado();
    const versao = this.versaoSelecionada();
    if (!modelo || !versao || versao.status !== 'RASCUNHO') {
      return;
    }
    this.erro.set(null);
    this.ok.set(null);
    this.salvando.set(true);
    this.papeleiraApi.publicarVersaoChecklist(modelo.id, versao.id).subscribe({
      next: (publicada) => {
        this.salvando.set(false);
        this.ok.set(
          `Versão v${publicada.numeroVersao} publicada. A partir de agora ela é imutável para preservar o histórico.`,
        );
        this.carregarChecklists(modelo.id, publicada.id);
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao publicar versão do checklist.'));
      },
    });
  }

  criarNovaVersao(): void {
    const modelo = this.modeloSelecionado();
    if (!modelo) {
      return;
    }
    this.erro.set(null);
    this.ok.set(null);
    this.salvando.set(true);
    this.papeleiraApi.criarNovaVersaoChecklist(modelo.id).subscribe({
      next: (nova) => {
        this.salvando.set(false);
        this.ok.set(
          `Nova versão v${nova.numeroVersao} criada em rascunho clonando os itens da versão anterior.`,
        );
        this.carregarChecklists(modelo.id, nova.id);
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao criar nova versão.'));
      },
    });
  }

  classeStatusVersao(status: ChecklistVersao['status']): string {
    switch (status) {
      case 'PUBLICADA':
        return 'border-emerald-200 bg-emerald-50 text-emerald-800';
      case 'RASCUNHO':
        return 'border-amber-200 bg-amber-50 text-amber-800';
      default:
        return 'border-slate-200 bg-slate-100 text-slate-600';
    }
  }

  // ==================== FREQUÊNCIAS E ALERTAS ====================

  carregarPlanosEAlertas(): void {
    this.carregandoPlanos.set(true);
    const setorId = this.filtroPlanoSetorId();
    const tipoServico = this.filtroPlanoServico() || null;
    const situacao = this.filtroPlanoSituacao() || null;

    this.papeleiraApi
      .listarPlanos({ setorId, tipoServico, situacao, ativo: true })
      .subscribe({
        next: (planos) => {
          this.planos.set(planos);
          this.carregandoPlanos.set(false);
        },
        error: (err) => {
          this.carregandoPlanos.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao carregar planos de serviço.'));
        },
      });

    this.papeleiraApi.listarAlertas(setorId).subscribe({
      next: (alertas) => this.alertas.set(alertas),
      error: () => this.alertas.set([]),
    });
  }

  aplicarPlanoLote(): void {
    this.erro.set(null);
    this.ok.set(null);
    if (this.formPlanoLote.invalid) {
      this.formPlanoLote.markAllAsTouched();
      this.erro.set('Preencha setor e periodicidade válida (em dias).');
      return;
    }
    const v = this.formPlanoLote.getRawValue();
    this.salvando.set(true);
    this.papeleiraApi
      .aplicarPlanoEmLotePorSetor({
        setorId: Number(v.setorId),
        tipoServico: v.tipoServico,
        regraCiclo: v.regraCiclo,
        periodicidadeDias: Number(v.periodicidadeDias),
        inicioVigencia: v.inicioVigencia || null,
        diasAvisoPrevio: Number(v.diasAvisoPrevio),
        sobrescreverExistentes: v.sobrescreverExistentes,
      })
      .subscribe({
        next: (res) => {
          this.salvando.set(false);
          this.ultimoResultadoLote.set(res);
          this.ok.set(
            `Setor ${res.setorNome}: ${res.planosCriados} criado(s), ${res.planosAtualizados} atualizado(s), ${res.planosIgnorados} mantido(s).`,
          );
          this.carregarPlanosEAlertas();
        },
        error: (err) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao aplicar frequência em lote.'));
        },
      });
  }

  salvarPlanoIndividual(): void {
    this.erro.set(null);
    this.ok.set(null);
    if (this.formPlanoIndividual.invalid) {
      this.formPlanoIndividual.markAllAsTouched();
      this.erro.set('Selecione a papeleira e informe uma periodicidade válida.');
      return;
    }
    const v = this.formPlanoIndividual.getRawValue();
    this.salvando.set(true);
    this.papeleiraApi
      .salvarPlano({
        papeleiraId: Number(v.papeleiraId),
        tipoServico: v.tipoServico,
        regraCiclo: v.regraCiclo,
        periodicidadeDias: Number(v.periodicidadeDias),
        inicioVigencia: v.inicioVigencia || null,
        diasAvisoPrevio: Number(v.diasAvisoPrevio),
        ativo: true,
      })
      .subscribe({
        next: (salvo) => {
          this.salvando.set(false);
          this.ok.set(
            `Plano de ${this.tipoServicoLabels[salvo.tipoServico]} salvo para ${salvo.papeleiraCodigo} (próximo vencimento: ${salvo.proximoVencimento}).`,
          );
          this.carregarPlanosEAlertas();
        },
        error: (err) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao salvar plano individual.'));
        },
      });
  }

  carregarPlanoParaEdicao(plano: PapeleiraPlano): void {
    this.formPlanoIndividual.setValue({
      papeleiraId: plano.papeleiraId,
      tipoServico: plano.tipoServico,
      regraCiclo: plano.regraCiclo,
      periodicidadeDias: plano.periodicidadeDias,
      inicioVigencia: plano.inicioVigencia,
      diasAvisoPrevio: plano.diasAvisoPrevio,
    });
    this.ok.set(`Plano de ${plano.papeleiraCodigo} carregado no formulário individual.`);
  }

  desativarPlano(plano: PapeleiraPlano): void {
    this.erro.set(null);
    this.ok.set(null);
    this.salvando.set(true);
    this.papeleiraApi.desativarPlano(plano.id).subscribe({
      next: () => {
        this.salvando.set(false);
        this.ok.set(`Plano de ${plano.papeleiraCodigo} desativado.`);
        this.carregarPlanosEAlertas();
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao desativar plano.'));
      },
    });
  }

  registrarAviso(alerta: PapeleiraAlerta): void {
    this.erro.set(null);
    this.ok.set(null);
    this.salvando.set(true);
    this.papeleiraApi.registrarEnvioAviso(alerta.planoId).subscribe({
      next: () => {
        this.salvando.set(false);
        this.ok.set(
          `Aviso registrado para ${alerta.papeleiraCodigo} (ciclo ${alerta.proximoVencimento}) sem duplicidade.`,
        );
        this.carregarPlanosEAlertas();
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao registrar aviso de vencimento.'));
      },
    });
  }

  classeSituacaoPrazo(situacao: SituacaoPrazoPapeleira): string {
    switch (situacao) {
      case 'VENCIDA':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      case 'A_VENCER':
        return 'bg-amber-50 text-amber-800 border-amber-200';
      case 'NO_PRAZO':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      default:
        return 'bg-slate-100 text-slate-600 border-slate-200';
    }
  }

  // ==================== PARÂMETROS ====================

  carregarParametros(): void {
    this.carregandoParametros.set(true);
    this.papeleiraApi.listarParametros().subscribe({
      next: (lista) => {
        this.parametros.set(lista);
        const mapa: Record<string, string> = {};
        for (const p of lista) {
          mapa[p.chave] = p.valor;
        }
        this.rascunhoParametros.set(mapa);
        this.carregandoParametros.set(false);
      },
      error: (err) => {
        this.carregandoParametros.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao carregar parâmetros de papeleiras.'));
      },
    });
  }

  tituloParametro(chave: string): string {
    return ROTULOS_PARAMETRO[chave]?.titulo ?? chave;
  }

  unidadeParametro(chave: string): string | null {
    return ROTULOS_PARAMETRO[chave]?.unidade ?? null;
  }

  atualizarRascunhoParametro(chave: string, valor: string): void {
    this.rascunhoParametros.set({
      ...this.rascunhoParametros(),
      [chave]: valor,
    });
  }

  salvarParametro(param: ParametroPapeleira): void {
    if (!this.ehAdminEmpresa()) {
      return;
    }
    this.erro.set(null);
    this.ok.set(null);
    const valor = this.rascunhoParametros()[param.chave] ?? param.valor;
    this.salvando.set(true);
    this.papeleiraApi.definirParametro(param.chave, String(valor)).subscribe({
      next: () => {
        this.salvando.set(false);
        this.ok.set(`Parâmetro "${this.tituloParametro(param.chave)}" salvo.`);
        this.carregarParametros();
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao salvar parâmetro.'));
      },
    });
  }

  restaurarParametro(param: ParametroPapeleira): void {
    if (!this.ehAdminEmpresa()) {
      return;
    }
    this.erro.set(null);
    this.ok.set(null);
    this.salvando.set(true);
    this.papeleiraApi.restaurarParametro(param.chave).subscribe({
      next: () => {
        this.salvando.set(false);
        this.ok.set(`Parâmetro "${this.tituloParametro(param.chave)}" restaurado para o padrão.`);
        this.carregarParametros();
      },
      error: (err) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao restaurar parâmetro.'));
      },
    });
  }

  private hojeIso(): string {
    const d = new Date();
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }
}
