import { Component, OnDestroy, OnInit, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { EmpresaModulo } from '../../models/organizacao';
import { AutenticacaoService } from '../../services/autenticacao.service';
import { OrganizacaoApiService } from '../../services/organizacao-api.service';
import { VERSAO_APP } from '../../versao';

const ICONES_SERVICO: Record<string, string> = {
  ESCALA: 'ph-calendar-check',
  VARRIACAO_VIAS: 'ph-broom',
  COLETA_PAPELEIRAS: 'ph-recycle',
  MONITORAMENTO: 'ph-map-pin-line',
  AUDITORIA: 'ph-clipboard-text',
};

@Component({
  selector: 'app-org-shell-page',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  templateUrl: './org-shell.page.html',
})
export class OrgShellPage implements OnInit, OnDestroy {
  private readonly autenticacao = inject(AutenticacaoService);
  private readonly orgApi = inject(OrganizacaoApiService);
  private readonly router = inject(Router);
  private menuTimer: ReturnType<typeof setTimeout> | null = null;

  readonly usuario = this.autenticacao.usuario;
  readonly versaoApp = VERSAO_APP;
  readonly ehAdminEmpresa = this.autenticacao.ehAdminEmpresa;
  readonly servicos = signal<EmpresaModulo[]>([]);
  readonly menuServico = signal<{ codigo: string; top: number; left: number } | null>(null);

  pode(codigo: string): boolean {
    return this.autenticacao.temAcessoMenu(codigo);
  }

  temModulo(codigo: string): boolean {
    return this.autenticacao.temModulo(codigo);
  }

  ngOnInit(): void {
    this.orgApi.listarModulosContratados().subscribe({
      next: (modulos) => this.servicos.set(modulos),
      error: () => this.servicos.set([]),
    });
  }

  ngOnDestroy(): void {
    this.limparTimerMenu();
  }

  iconeServico(codigo: string): string {
    return ICONES_SERVICO[codigo?.toUpperCase()] ?? 'ph-package';
  }

  opcoesMenuServico(codigo: string): { label: string; rota: string; icone: string }[] {
    switch (codigo?.toUpperCase()) {
      case 'MONITORAMENTO':
        return [{ label: 'Mapa operacional', rota: '/org/mapa', icone: 'ph-map-pin-line' }];
      case 'ESCALA':
        return [{ label: 'Escalas', rota: '/org/escalas', icone: 'ph-calendar-check' }];
      default:
        return [
          {
            label: 'Dashboard',
            rota: `/org/servicos/${codigo}/dashboard`,
            icone: 'ph-chart-pie-slice',
          },
        ];
    }
  }

  servicoAtivo(codigo: string): boolean {
    const url = this.router.url.toUpperCase();
    const chave = codigo.toUpperCase();
    return (
      url.includes(`/SERVICOS/${chave}`) ||
      this.opcoesMenuServico(codigo).some((op) => this.rotaOpcaoAtiva(op.rota))
    );
  }

  rotaOpcaoAtiva(rota: string): boolean {
    const url = this.router.url.toUpperCase();
    const alvo = rota.toUpperCase();
    return url === alvo || url.startsWith(`${alvo}/`);
  }

  abrirMenuServico(servico: EmpresaModulo, evento: MouseEvent): void {
    this.limparTimerMenu();
    const ret = (evento.currentTarget as HTMLElement).getBoundingClientRect();
    const alturaMenu = 48;
    this.menuServico.set({
      codigo: servico.codigo,
      top: Math.min(ret.top, window.innerHeight - alturaMenu - 8),
      left: ret.right,
    });
  }

  manterMenuServico(): void {
    this.limparTimerMenu();
  }

  agendarFecharMenuServico(): void {
    this.limparTimerMenu();
    this.menuTimer = setTimeout(() => this.menuServico.set(null), 180);
  }

  sair(): void {
    this.autenticacao.logout();
    void this.router.navigateByUrl('/admin/login');
  }

  private limparTimerMenu(): void {
    if (this.menuTimer) {
      clearTimeout(this.menuTimer);
      this.menuTimer = null;
    }
  }
}
