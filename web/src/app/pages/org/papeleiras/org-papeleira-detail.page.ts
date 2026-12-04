import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { EditorPontoPapeleiraComponent } from '../../../components/editor-ponto-papeleira/editor-ponto-papeleira.component';
import { Setor, rotuloSetor } from '../../../models/cadastros-operacionais';
import {
  CONDICAO_FISICA_LABELS,
  Papeleira,
  PapeleiraAuditoria,
  PapeleiraPlano,
  PapeleiraRequest,
  REGRA_CICLO_LABELS,
  RegraCicloPapeleira,
  SITUACAO_PRAZO_LABELS,
  SituacaoPrazoPapeleira,
  TIPO_SERVICO_PAPELEIRA_LABELS,
  TipoServicoPapeleira,
} from '../../../models/papeleira';
import { CadastrosOperacionaisApiService } from '../../../services/cadastros-operacionais-api.service';
import { hojeIso } from '../../../services/data-local';
import { mensagemHttp } from '../../../services/http-erro';
import { PapeleiraApiService } from '../../../services/papeleira-api.service';

@Component({
  selector: 'app-org-papeleira-detail-page',
  imports: [
    DatePipe,
    DecimalPipe,
    FormsModule,
    ReactiveFormsModule,
    RouterLink,
    EditorPontoPapeleiraComponent,
  ],
  templateUrl: './org-papeleira-detail.page.html',
})
export class OrgPapeleiraDetailPage implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly papeleiraApi = inject(PapeleiraApiService);
  private readonly cadastrosApi = inject(CadastrosOperacionaisApiService);
  private readonly fb = inject(FormBuilder);

  readonly rotuloSetor = rotuloSetor;
  readonly condicaoLabels = CONDICAO_FISICA_LABELS;
  readonly tipoServicoLabels = TIPO_SERVICO_PAPELEIRA_LABELS;
  readonly regraCicloLabels = REGRA_CICLO_LABELS;
  readonly situacaoPrazoLabels = SITUACAO_PRAZO_LABELS;
  readonly tiposServico: TipoServicoPapeleira[] = [
    'HIGIENIZACAO',
    'VISTORIA',
    'MANUTENCAO_PREVENTIVA',
  ];
  readonly regrasCiclo: RegraCicloPapeleira[] = ['INTERVALO_EXECUCAO', 'CICLO_FIXO'];

  readonly carregando = signal(true);
  readonly salvando = signal(false);
  readonly editando = signal(false);
  readonly erro = signal<string | null>(null);
  readonly ok = signal<string | null>(null);

  readonly papeleira = signal<Papeleira | null>(null);
  readonly setores = signal<Setor[]>([]);
  readonly auditoria = signal<PapeleiraAuditoria[]>([]);
  readonly planos = signal<PapeleiraPlano[]>([]);
  readonly mostrarFormPlano = signal(false);
  readonly latEdit = signal<number | null>(null);
  readonly lngEdit = signal<number | null>(null);
  readonly motivoInativacao = signal('');
  readonly mostrarInativar = signal(false);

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

  readonly formPlano = this.fb.nonNullable.group({
    tipoServico: ['HIGIENIZACAO' as TipoServicoPapeleira, Validators.required],
    regraCiclo: ['INTERVALO_EXECUCAO' as RegraCicloPapeleira, Validators.required],
    periodicidadeDias: [15, [Validators.required, Validators.min(1), Validators.max(365)]],
    vigenciaInicio: [hojeIso(), Validators.required],
    diasAvisoPrevio: [3, [Validators.min(0), Validators.max(60)]],
  });

  private id = 0;

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    this.cadastrosApi.listarSetores().subscribe({
      next: (lista) =>
        this.setores.set(
          lista.filter((s) => s.moduloCodigo?.toUpperCase() === 'COLETA_PAPELEIRAS'),
        ),
    });
    this.carregar();
  }

  carregar(): void {
    this.carregando.set(true);
    this.erro.set(null);
    this.papeleiraApi.buscar(this.id).subscribe({
      next: (item) => {
        this.papeleira.set(item);
        this.preencherFormulario(item);
        this.carregando.set(false);
      },
      error: (err: unknown) => {
        this.erro.set(mensagemHttp(err, 'Falha ao carregar papeleira'));
        this.carregando.set(false);
      },
    });
    this.papeleiraApi.listarAuditoria(this.id).subscribe({
      next: (lista) => this.auditoria.set(lista),
      error: () => this.auditoria.set([]),
    });
    this.carregarPlanos();
  }

  carregarPlanos(): void {
    this.papeleiraApi.listarPlanos({ papeleiraId: this.id, somenteAtivos: true }).subscribe({
      next: (lista) => this.planos.set(lista),
      error: () => this.planos.set([]),
    });
  }

  abrirNovoPlano(plano?: PapeleiraPlano): void {
    if (plano) {
      this.formPlano.reset({
        tipoServico: plano.tipoServico,
        regraCiclo: plano.regraCiclo,
        periodicidadeDias: plano.periodicidadeDias,
        vigenciaInicio: plano.vigenciaInicio,
        diasAvisoPrevio: plano.diasAvisoPrevio,
      });
    } else {
      this.formPlano.reset({
        tipoServico: 'HIGIENIZACAO',
        regraCiclo: 'INTERVALO_EXECUCAO',
        periodicidadeDias: 15,
        vigenciaInicio: hojeIso(),
        diasAvisoPrevio: 3,
      });
    }
    this.mostrarFormPlano.set(true);
  }

  salvarPlano(): void {
    if (this.formPlano.invalid) {
      this.formPlano.markAllAsTouched();
      return;
    }
    const v = this.formPlano.getRawValue();
    this.salvando.set(true);
    this.erro.set(null);
    this.ok.set(null);
    this.papeleiraApi
      .salvarPlano({
        papeleiraId: this.id,
        tipoServico: v.tipoServico,
        regraCiclo: v.regraCiclo,
        periodicidadeDias: Number(v.periodicidadeDias),
        vigenciaInicio: v.vigenciaInicio,
        diasAvisoPrevio: Number(v.diasAvisoPrevio),
        ativo: true,
      })
      .subscribe({
        next: (salvo) => {
          this.salvando.set(false);
          this.mostrarFormPlano.set(false);
          this.ok.set(
            `Periodicidade de ${this.tipoServicoLabels[salvo.tipoServico]} salva (próximo vencimento: ${salvo.proximoVencimento}).`,
          );
          this.carregarPlanos();
        },
        error: (err: unknown) => {
          this.salvando.set(false);
          this.erro.set(mensagemHttp(err, 'Falha ao salvar periodicidade da papeleira'));
        },
      });
  }

  desativarPlano(plano: PapeleiraPlano): void {
    this.salvando.set(true);
    this.erro.set(null);
    this.papeleiraApi.desativarPlano(plano.id).subscribe({
      next: () => {
        this.salvando.set(false);
        this.ok.set(`Periodicidade de ${this.tipoServicoLabels[plano.tipoServico]} desativada.`);
        this.carregarPlanos();
      },
      error: (err: unknown) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao desativar periodicidade'));
      },
    });
  }

  classeSituacaoPrazo(situacao: SituacaoPrazoPapeleira): string {
    switch (situacao) {
      case 'VENCIDA':
        return 'border-rose-200 bg-rose-50 text-rose-700';
      case 'A_VENCER':
        return 'border-amber-200 bg-amber-50 text-amber-800';
      case 'NO_PRAZO':
        return 'border-emerald-200 bg-emerald-50 text-emerald-700';
      default:
        return 'border-slate-200 bg-slate-100 text-slate-600';
    }
  }

  setorAtual(): Setor | null {
    const setorId = this.editando()
      ? Number(this.form.controls.setorId.value)
      : this.papeleira()?.setorId;
    return this.setores().find((s) => s.id === setorId) ?? null;
  }

  iniciarEdicao(): void {
    const item = this.papeleira();
    if (!item) {
      return;
    }
    this.preencherFormulario(item);
    this.editando.set(true);
    this.erro.set(null);
    this.ok.set(null);
  }

  cancelarEdicao(): void {
    const item = this.papeleira();
    if (item) {
      this.preencherFormulario(item);
    }
    this.editando.set(false);
  }

  onPontoSelecionado(evento: { latitude: number; longitude: number }): void {
    this.latEdit.set(evento.latitude);
    this.lngEdit.set(evento.longitude);
  }

  salvar(): void {
    if (this.form.invalid || this.latEdit() == null || this.lngEdit() == null) {
      this.form.markAllAsTouched();
      return;
    }
    this.salvando.set(true);
    this.erro.set(null);
    const raw = this.form.getRawValue();
    const request: PapeleiraRequest = {
      setorId: Number(raw.setorId),
      codigo: raw.codigo.trim(),
      qrCode: raw.qrCode.trim() || null,
      latitude: this.latEdit(),
      longitude: this.lngEdit(),
      endereco: raw.endereco.trim() || null,
      bairro: raw.bairro.trim() || null,
      lote: raw.lote.trim() || null,
      rpa: raw.rpa.trim() || null,
      codigoContrato: raw.codigoContrato.trim() || null,
      dataInstalacao: raw.dataInstalacao || null,
      observacoes: raw.observacoes.trim() || null,
    };
    this.papeleiraApi.atualizar(this.id, request).subscribe({
      next: () => {
        this.salvando.set(false);
        this.editando.set(false);
        this.ok.set('Alterações salvas e registradas na trilha de auditoria.');
        this.carregar();
      },
      error: (err: unknown) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao salvar alterações'));
      },
    });
  }

  confirmarInativacao(): void {
    this.salvando.set(true);
    this.erro.set(null);
    this.papeleiraApi.inativar(this.id, this.motivoInativacao()).subscribe({
      next: () => {
        this.salvando.set(false);
        this.mostrarInativar.set(false);
        this.motivoInativacao.set('');
        this.ok.set('Papeleira inativada preservando o histórico.');
        this.carregar();
      },
      error: (err: unknown) => {
        this.salvando.set(false);
        this.erro.set(mensagemHttp(err, 'Falha ao inativar papeleira'));
      },
    });
  }

  resumoLoteRpa(item: Papeleira): string {
    return [item.lote, item.rpa].filter((v): v is string => !!v).join(' · ') || '—';
  }

  resumoAuditoria(item: PapeleiraAuditoria): string {
    const p = item.payload ?? {};
    const partes: string[] = [];
    if (p['qrCodeAnterior'] !== undefined && p['qrCodeAnterior'] !== p['qrCode']) {
      partes.push(`QR: ${p['qrCodeAnterior'] || '—'} → ${p['qrCode'] || '—'}`);
    }
    if (
      p['latitudeAnterior'] !== undefined &&
      (p['latitudeAnterior'] !== p['latitude'] || p['longitudeAnterior'] !== p['longitude'])
    ) {
      partes.push(`Coordenada reposicionada`);
    }
    if (p['motivo']) {
      partes.push(`Motivo: ${p['motivo']}`);
    }
    if (p['origem']) {
      partes.push(`Origem: ${p['origem']}`);
    }
    return partes.join(' · ') || 'Registro auditado';
  }

  private preencherFormulario(item: Papeleira): void {
    this.form.reset({
      setorId: item.setorId,
      codigo: item.codigo,
      qrCode: item.qrCode ?? '',
      endereco: item.endereco ?? '',
      bairro: item.bairro ?? '',
      lote: item.lote ?? '',
      rpa: item.rpa ?? '',
      codigoContrato: item.codigoContrato ?? '',
      dataInstalacao: item.dataInstalacao ?? '',
      observacoes: item.observacoes ?? '',
    });
    this.latEdit.set(item.latitude);
    this.lngEdit.set(item.longitude);
  }
}
