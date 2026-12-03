import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

import {
  ChecklistModelo,
  ChecklistModeloRequest,
  ChecklistVersao,
  ChecklistVersaoRequest,
  Papeleira,
  PapeleiraAlerta,
  PapeleiraAuditoria,
  PapeleiraImportacaoConfirmarRequest,
  PapeleiraImportacaoPreview,
  PapeleiraImportacaoResultado,
  PapeleiraPagina,
  PapeleiraPlano,
  PapeleiraPlanoLoteResponse,
  PapeleiraPlanoLoteSetorRequest,
  PapeleiraPlanoRequest,
  PapeleiraRequest,
  ParametroPapeleira,
  SituacaoPrazoPapeleira,
  TipoServicoPapeleira,
} from '../models/papeleira';
import { ApiService } from './api.service';

export interface PapeleiraFiltro {
  busca?: string | null;
  codigo?: string | null;
  qrCode?: string | null;
  setorId?: number | null;
  ativo?: boolean | null;
  codigoContrato?: string | null;
  page?: number;
  size?: number;
}

export interface PapeleiraMapeamentoShapefile {
  atributoCodigo?: string | null;
  atributoQr?: string | null;
  atributoEndereco?: string | null;
  atributoBairro?: string | null;
  atributoLote?: string | null;
  atributoRpa?: string | null;
  atributoContrato?: string | null;
  charset?: string | null;
}

@Injectable({ providedIn: 'root' })
export class PapeleiraApiService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(ApiService);

  private get base(): string {
    return `${this.api.baseUrl}/v1/org/papeleiras`;
  }

  listar(filtro: PapeleiraFiltro = {}): Observable<PapeleiraPagina> {
    let params = new HttpParams();
    if (filtro.busca?.trim()) {
      params = params.set('busca', filtro.busca.trim());
    }
    if (filtro.codigo?.trim()) {
      params = params.set('codigo', filtro.codigo.trim());
    }
    if (filtro.qrCode?.trim()) {
      params = params.set('qrCode', filtro.qrCode.trim());
    }
    if (filtro.setorId != null) {
      params = params.set('setorId', filtro.setorId);
    }
    if (filtro.ativo != null) {
      params = params.set('ativo', filtro.ativo);
    }
    if (filtro.codigoContrato?.trim()) {
      params = params.set('codigoContrato', filtro.codigoContrato.trim());
    }
    if (filtro.page != null) {
      params = params.set('page', filtro.page);
    }
    if (filtro.size != null) {
      params = params.set('size', filtro.size);
    }
    return this.http.get<PapeleiraPagina>(this.base, { params });
  }

  buscar(id: number): Observable<Papeleira> {
    return this.http.get<Papeleira>(`${this.base}/${id}`);
  }

  listarAuditoria(id: number): Observable<PapeleiraAuditoria[]> {
    return this.http.get<PapeleiraAuditoria[]>(`${this.base}/${id}/auditoria`);
  }

  criar(request: PapeleiraRequest): Observable<Papeleira> {
    return this.http.post<Papeleira>(this.base, request);
  }

  atualizar(id: number, request: PapeleiraRequest): Observable<Papeleira> {
    return this.http.put<Papeleira>(`${this.base}/${id}`, request);
  }

  inativar(id: number, motivo?: string | null): Observable<Papeleira> {
    return this.http.post<Papeleira>(`${this.base}/${id}/inativar`, {
      motivo: motivo?.trim() || null,
    });
  }

  preVisualizarImportacao(
    setorId: number,
    arquivo: File,
    mapeamento: PapeleiraMapeamentoShapefile = {},
  ): Observable<PapeleiraImportacaoPreview> {
    const body = new FormData();
    body.append('setorId', String(setorId));
    body.append('arquivo', arquivo);
    if (mapeamento.atributoCodigo?.trim()) {
      body.append('atributoCodigo', mapeamento.atributoCodigo.trim());
    }
    if (mapeamento.atributoQr?.trim()) {
      body.append('atributoQr', mapeamento.atributoQr.trim());
    }
    if (mapeamento.atributoEndereco?.trim()) {
      body.append('atributoEndereco', mapeamento.atributoEndereco.trim());
    }
    if (mapeamento.atributoBairro?.trim()) {
      body.append('atributoBairro', mapeamento.atributoBairro.trim());
    }
    if (mapeamento.atributoLote?.trim()) {
      body.append('atributoLote', mapeamento.atributoLote.trim());
    }
    if (mapeamento.atributoRpa?.trim()) {
      body.append('atributoRpa', mapeamento.atributoRpa.trim());
    }
    if (mapeamento.atributoContrato?.trim()) {
      body.append('atributoContrato', mapeamento.atributoContrato.trim());
    }
    if (mapeamento.charset?.trim()) {
      body.append('charset', mapeamento.charset.trim());
    }
    return this.http.post<PapeleiraImportacaoPreview>(`${this.base}/importacoes/preview`, body);
  }

  confirmarImportacao(
    request: PapeleiraImportacaoConfirmarRequest,
  ): Observable<PapeleiraImportacaoResultado> {
    return this.http.post<PapeleiraImportacaoResultado>(`${this.base}/importacoes/confirmar`, request);
  }

  // ---------- Planos de Frequência e Alertas (WEB-06 / WEB-10) ----------

  listarPlanos(filtro: {
    setorId?: number | null;
    papeleiraId?: number | null;
    tipoServico?: TipoServicoPapeleira | null;
    situacao?: SituacaoPrazoPapeleira | null;
    ativo?: boolean | null;
  } = {}): Observable<PapeleiraPlano[]> {
    let params = new HttpParams();
    if (filtro.setorId != null) {
      params = params.set('setorId', filtro.setorId);
    }
    if (filtro.papeleiraId != null) {
      params = params.set('papeleiraId', filtro.papeleiraId);
    }
    if (filtro.tipoServico) {
      params = params.set('tipoServico', filtro.tipoServico);
    }
    if (filtro.situacao) {
      params = params.set('situacao', filtro.situacao);
    }
    if (filtro.ativo != null) {
      params = params.set('ativo', filtro.ativo);
    }
    return this.http.get<PapeleiraPlano[]>(`${this.base}/planos`, { params });
  }

  salvarPlano(request: PapeleiraPlanoRequest): Observable<PapeleiraPlano> {
    return this.http.post<PapeleiraPlano>(`${this.base}/planos`, request);
  }

  aplicarPlanoEmLotePorSetor(
    request: PapeleiraPlanoLoteSetorRequest,
  ): Observable<PapeleiraPlanoLoteResponse> {
    return this.http.post<PapeleiraPlanoLoteResponse>(`${this.base}/planos/aplicar-setor`, request);
  }

  desativarPlano(planoId: number): Observable<PapeleiraPlano> {
    return this.http.post<PapeleiraPlano>(`${this.base}/planos/${planoId}/desativar`, {});
  }

  listarAlertas(setorId?: number | null): Observable<PapeleiraAlerta[]> {
    let params = new HttpParams();
    if (setorId != null) {
      params = params.set('setorId', setorId);
    }
    return this.http.get<PapeleiraAlerta[]>(`${this.base}/planos/alertas`, { params });
  }

  registrarEnvioAviso(planoId: number): Observable<PapeleiraAlerta> {
    return this.http.post<PapeleiraAlerta>(`${this.base}/planos/${planoId}/registrar-aviso`, {});
  }

  // ---------- Checklists Versionados (WEB-08 / WEB-09) ----------

  listarChecklists(filtro: {
    tipoServico?: TipoServicoPapeleira | null;
    ativo?: boolean | null;
  } = {}): Observable<ChecklistModelo[]> {
    let params = new HttpParams();
    if (filtro.tipoServico) {
      params = params.set('tipoServico', filtro.tipoServico);
    }
    if (filtro.ativo != null) {
      params = params.set('ativo', filtro.ativo);
    }
    return this.http.get<ChecklistModelo[]>(`${this.base}/checklists`, { params });
  }

  buscarChecklist(modeloId: number): Observable<ChecklistModelo> {
    return this.http.get<ChecklistModelo>(`${this.base}/checklists/${modeloId}`);
  }

  criarChecklistModelo(request: ChecklistModeloRequest): Observable<ChecklistModelo> {
    return this.http.post<ChecklistModelo>(`${this.base}/checklists`, request);
  }

  atualizarChecklistModelo(
    modeloId: number,
    request: ChecklistModeloRequest,
  ): Observable<ChecklistModelo> {
    return this.http.put<ChecklistModelo>(`${this.base}/checklists/${modeloId}`, request);
  }

  criarNovaVersaoChecklist(modeloId: number): Observable<ChecklistVersao> {
    return this.http.post<ChecklistVersao>(`${this.base}/checklists/${modeloId}/versoes`, {});
  }

  atualizarVersaoRascunho(
    modeloId: number,
    versaoId: number,
    request: ChecklistVersaoRequest,
  ): Observable<ChecklistVersao> {
    return this.http.put<ChecklistVersao>(
      `${this.base}/checklists/${modeloId}/versoes/${versaoId}`,
      request,
    );
  }

  publicarVersaoChecklist(modeloId: number, versaoId: number): Observable<ChecklistVersao> {
    return this.http.post<ChecklistVersao>(
      `${this.base}/checklists/${modeloId}/versoes/${versaoId}/publicar`,
      {},
    );
  }

  // ---------- Parâmetros Operacionais de Papeleiras (WEB-07) ----------

  listarParametros(): Observable<ParametroPapeleira[]> {
    return this.http.get<ParametroPapeleira[]>(`${this.base}/parametros`);
  }

  definirParametro(chave: string, valor: string): Observable<ParametroPapeleira> {
    return this.http.put<ParametroPapeleira>(`${this.base}/parametros/${encodeURIComponent(chave)}`, {
      valor,
    });
  }

  restaurarParametro(chave: string): Observable<ParametroPapeleira> {
    return this.http.delete<ParametroPapeleira>(
      `${this.base}/parametros/${encodeURIComponent(chave)}`,
    );
  }
}
