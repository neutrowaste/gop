export type CondicaoFisicaPapeleira =
  | 'NAO_AVALIADA'
  | 'BOA'
  | 'REPARO_NECESSARIO'
  | 'TROCA_NECESSARIA';

export const CONDICAO_FISICA_LABELS: Record<CondicaoFisicaPapeleira, string> = {
  NAO_AVALIADA: 'Não avaliada',
  BOA: 'Boa',
  REPARO_NECESSARIO: 'Reparo necessário',
  TROCA_NECESSARIA: 'Troca necessária',
};

export interface Papeleira {
  id: number;
  setorId: number;
  setorNome: string;
  setorCodigo: string | null;
  codigo: string;
  qrCode: string | null;
  latitude: number;
  longitude: number;
  geomWkt: string;
  geomGeoJson: { type: string; coordinates: [number, number] } | null;
  foraDoSetor: boolean;
  endereco: string | null;
  bairro: string | null;
  lote: string | null;
  rpa: string | null;
  codigoContrato: string | null;
  dataInstalacao: string | null;
  condicaoFisica: CondicaoFisicaPapeleira;
  observacoes: string | null;
  ativo: boolean;
  motivoInativacao: string | null;
  inativadaEm: string | null;
  criadoEm: string;
  atualizadoEm: string;
}

export interface PapeleiraPagina {
  itens: Papeleira[];
  pagina: number;
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface PapeleiraRequest {
  setorId: number;
  codigo: string;
  qrCode?: string | null;
  latitude?: number | null;
  longitude?: number | null;
  geomWkt?: string | null;
  endereco?: string | null;
  bairro?: string | null;
  lote?: string | null;
  rpa?: string | null;
  codigoContrato?: string | null;
  dataInstalacao?: string | null;
  observacoes?: string | null;
  ativo?: boolean | null;
  motivoInativacao?: string | null;
}

export interface PapeleiraAuditoria {
  id: number;
  acao: string;
  ocorridoEm: string;
  usuarioId: number | null;
  usuarioNome: string | null;
  payload: Record<string, unknown> | null;
}

export type StatusPreviewImportacao = 'VALIDO' | 'ATUALIZAVEL' | 'DUPLICADO' | 'INVALIDO';

export interface PapeleiraImportacaoItemPreview {
  indice: number;
  codigo: string | null;
  qrCode: string | null;
  endereco: string | null;
  bairro: string | null;
  lote: string | null;
  rpa: string | null;
  codigoContrato: string | null;
  latitude: number | null;
  longitude: number | null;
  geomWkt: string | null;
  status: StatusPreviewImportacao;
  foraDoSetor: boolean;
  alertas: string[];
  erro: string | null;
  papeleiraExistenteId: number | null;
}

export interface PapeleiraImportacaoPreview {
  srcDetectado: string;
  atributosDisponiveis: string[];
  setorId: number;
  setorNome: string;
  lidos: number;
  validos: number;
  atualizaveis: number;
  duplicados: number;
  invalidos: number;
  foraDoSetor: number;
  itens: PapeleiraImportacaoItemPreview[];
}

export interface PapeleiraImportacaoConfirmarItem {
  indice: number;
  codigo: string;
  qrCode?: string | null;
  latitude: number;
  longitude: number;
  endereco?: string | null;
  bairro?: string | null;
  lote?: string | null;
  rpa?: string | null;
  codigoContrato?: string | null;
  observacoes?: string | null;
}

export interface PapeleiraImportacaoConfirmarRequest {
  setorId: number;
  atualizarExistentes: boolean;
  itens: PapeleiraImportacaoConfirmarItem[];
}

export interface PapeleiraImportacaoResultado {
  recebidos: number;
  incluidos: number;
  atualizados: number;
  rejeitados: number;
  itens: {
    indice: number;
    codigo: string | null;
    qrCode: string | null;
    status: 'INCLUIDO' | 'ATUALIZADO' | 'REJEITADO';
    papeleiraId: number | null;
    detalhe: string | null;
  }[];
}

// ---------- Etapa 2: Planos de frequência, Alertas, Checklists versionados e Parâmetros ----------

export type TipoServicoPapeleira = 'HIGIENIZACAO' | 'VISTORIA' | 'MANUTENCAO_PREVENTIVA';
export type RegraCicloPapeleira = 'INTERVALO_EXECUCAO' | 'CICLO_FIXO';
export type SituacaoPrazoPapeleira = 'NO_PRAZO' | 'A_VENCER' | 'VENCIDA' | 'SEM_PROGRAMACAO';

export const TIPO_SERVICO_PAPELEIRA_LABELS: Record<TipoServicoPapeleira, string> = {
  HIGIENIZACAO: 'Higienização',
  VISTORIA: 'Vistoria',
  MANUTENCAO_PREVENTIVA: 'Manutenção preventiva',
};

export const REGRA_CICLO_LABELS: Record<RegraCicloPapeleira, string> = {
  INTERVALO_EXECUCAO: 'Intervalo após execução válida',
  CICLO_FIXO: 'Ciclo fixo de calendário',
};

export const SITUACAO_PRAZO_LABELS: Record<SituacaoPrazoPapeleira, string> = {
  NO_PRAZO: 'No prazo',
  A_VENCER: 'A vencer',
  VENCIDA: 'Vencida',
  SEM_PROGRAMACAO: 'Sem programação',
};

export interface PapeleiraPlano {
  id: number;
  papeleiraId: number;
  papeleiraCodigo: string;
  setorId: number;
  setorNome: string;
  setorCodigo: string | null;
  tipoServico: TipoServicoPapeleira;
  regraCiclo: RegraCicloPapeleira;
  periodicidadeDias: number;
  vigenciaInicio: string;
  vigenciaFim: string | null;
  diasAvisoPrevio: number;
  origemConfiguracao: string;
  ultimaExecucaoValidaEm: string | null;
  proximoVencimento: string;
  diasParaVencimento: number;
  situacaoPrazo: SituacaoPrazoPapeleira;
  ultimoAvisoEnviadoEm: string | null;
  ativo: boolean;
}

export interface PapeleiraPlanoRequest {
  papeleiraId: number;
  tipoServico: TipoServicoPapeleira;
  regraCiclo: RegraCicloPapeleira;
  periodicidadeDias: number;
  vigenciaInicio: string;
  vigenciaFim?: string | null;
  diasAvisoPrevio?: number | null;
  ativo?: boolean | null;
}

export interface PapeleiraPlanoLoteSetorRequest {
  setorId: number;
  tipoServico: TipoServicoPapeleira;
  regraCiclo: RegraCicloPapeleira;
  periodicidadeDias: number;
  vigenciaInicio: string;
  vigenciaFim?: string | null;
  diasAvisoPrevio?: number | null;
  sobrescreverExistentes?: boolean;
}

export interface PapeleiraPlanoLoteResponse {
  setorId: number;
  setorNome: string;
  papeleirasAtivasNoSetor: number;
  planosCriados: number;
  planosAtualizados: number;
  planosIgnorados: number;
}

export interface PapeleiraAlerta {
  planoId: number;
  papeleiraId: number;
  papeleiraCodigo: string;
  setorId: number;
  setorNome: string;
  tipoServico: TipoServicoPapeleira;
  proximoVencimento: string;
  diasParaVencimento: number;
  situacaoPrazo: SituacaoPrazoPapeleira;
  avisoJaRegistradoNesteCiclo: boolean;
  ultimoAvisoEnviadoEm: string | null;
  destinatariosConfigurados: string;
}

export type TipoRespostaChecklist =
  | 'SIM_NAO_NA'
  | 'CONFORME_NAO_CONFORME'
  | 'REPARO_TROCA'
  | 'TEXTO'
  | 'NUMERO';

export type ExigenciaEvidenciaChecklist =
  | 'NENHUMA'
  | 'SEMPRE'
  | 'QUANDO_SIM'
  | 'QUANDO_NAO_CONFORME'
  | 'QUANDO_DANO';

export type StatusVersaoChecklist = 'RASCUNHO' | 'PUBLICADA' | 'ARQUIVADA';

export const TIPO_RESPOSTA_CHECKLIST_LABELS: Record<TipoRespostaChecklist, string> = {
  SIM_NAO_NA: 'Sim / Não / N/A',
  CONFORME_NAO_CONFORME: 'Conforme / Não conforme',
  REPARO_TROCA: 'Sem dano / Reparo / Troca',
  TEXTO: 'Texto livre',
  NUMERO: 'Numérico',
};

export const EXIGENCIA_EVIDENCIA_LABELS: Record<ExigenciaEvidenciaChecklist, string> = {
  NENHUMA: 'Sem foto obrigatória',
  SEMPRE: 'Foto sempre obrigatória',
  QUANDO_SIM: 'Foto quando "Sim"',
  QUANDO_NAO_CONFORME: 'Foto quando "Não conforme"',
  QUANDO_DANO: 'Foto quando houver dano (Reparo/Troca)',
};

export const STATUS_VERSAO_CHECKLIST_LABELS: Record<StatusVersaoChecklist, string> = {
  RASCUNHO: 'Rascunho (editável)',
  PUBLICADA: 'Publicada (imutável)',
  ARQUIVADA: 'Arquivada (imutável)',
};

export interface ChecklistItem {
  id: number;
  ordem: number;
  codigo: string;
  titulo: string;
  tipoResposta: TipoRespostaChecklist;
  obrigatorio: boolean;
  exigenciaEvidencia: ExigenciaEvidenciaChecklist;
  geraManutencaoSeDano: boolean;
  instrucoes: string | null;
}

export interface ChecklistItemRequest {
  ordem: number;
  codigo: string;
  titulo: string;
  tipoResposta: TipoRespostaChecklist;
  obrigatorio: boolean;
  exigenciaEvidencia: ExigenciaEvidenciaChecklist;
  geraManutencaoSeDano: boolean;
  instrucoes?: string | null;
}

export interface ChecklistVersao {
  id: number;
  modeloId: number;
  numeroVersao: number;
  status: StatusVersaoChecklist;
  vigenciaInicio: string | null;
  vigenciaFim: string | null;
  observacoes: string | null;
  publicadaEm: string | null;
  publicadaPorUsuarioId: number | null;
  criadoEm: string;
  itens: ChecklistItem[];
}

export interface ChecklistVersaoRequest {
  vigenciaInicio?: string | null;
  vigenciaFim?: string | null;
  observacoes?: string | null;
  itens: ChecklistItemRequest[];
}

export interface ChecklistModelo {
  id: number;
  codigo: string;
  nome: string;
  descricao: string | null;
  tipoServico: TipoServicoPapeleira;
  codigoContrato: string | null;
  ativo: boolean;
  criadoEm: string;
  versaoPublicadaNumero: number | null;
  versoes: ChecklistVersao[];
}

export interface ChecklistModeloRequest {
  codigo: string;
  nome: string;
  descricao?: string | null;
  tipoServico: TipoServicoPapeleira;
  codigoContrato?: string | null;
  ativo?: boolean | null;
  preencherItensPadrao?: boolean;
}

export interface ParametroPapeleira {
  chave: string;
  valor: string;
  valorPadrao: string;
  tipo: 'NUMERO' | 'BOOLEANO' | 'TEXTO';
  descricao: string;
  personalizado: boolean;
}

// ---------- Etapa 3: Planejamento e Demandas de Papeleiras (WEB-11 a WEB-15) ----------

export type StatusPlanejamentoPapeleira = 'RASCUNHO' | 'PUBLICADO' | 'ENCERRADO' | 'CANCELADO';

export type StatusDemandaPapeleira =
  | 'PENDENTE'
  | 'PROGRAMADA'
  | 'EM_EXECUCAO'
  | 'CONCLUIDA'
  | 'NAO_REALIZADA'
  | 'CANCELADA';

export const STATUS_PLANEJAMENTO_LABELS: Record<StatusPlanejamentoPapeleira, string> = {
  RASCUNHO: 'Rascunho',
  PUBLICADO: 'Publicado',
  ENCERRADO: 'Encerrado',
  CANCELADO: 'Cancelado',
};

export const STATUS_DEMANDA_LABELS: Record<StatusDemandaPapeleira, string> = {
  PENDENTE: 'Pendente (rascunho)',
  PROGRAMADA: 'Programada',
  EM_EXECUCAO: 'Em execução',
  CONCLUIDA: 'Concluída',
  NAO_REALIZADA: 'Não realizada',
  CANCELADA: 'Cancelada',
};

export interface PapeleiraDemanda {
  id: number;
  planejamentoId: number;
  planejamentoTitulo: string;
  escalaId: number | null;
  papeleiraId: number;
  papeleiraCodigo: string;
  papeleiraEndereco: string | null;
  papeleiraBairro: string | null;
  latitude: number;
  longitude: number;
  condicaoFisica: CondicaoFisicaPapeleira;
  setorId: number;
  setorNome: string;
  planoServicoId: number | null;
  checklistVersaoId: number;
  checklistModeloId: number;
  checklistModeloNome: string;
  checklistNumeroVersao: number;
  supervisorUsuarioId: number;
  supervisorNome: string;
  tipoServico: TipoServicoPapeleira;
  dataPrevista: string;
  dataVencimento: string | null;
  situacaoPrazo: SituacaoPrazoPapeleira;
  turno: 'MANHA' | 'TARDE' | 'NOITE';
  status: StatusDemandaPapeleira;
  motivoReprogramacao: string | null;
  reprogramadaEm: string | null;
  motivoCancelamento: string | null;
  canceladaEm: string | null;
  concluidaEm: string | null;
}

export interface PlanejamentoServicoItemRequest {
  tipoServico: TipoServicoPapeleira;
  checklistVersaoId?: number | null;
}

export interface PlanejamentoServicoItemResponse {
  tipoServico: TipoServicoPapeleira;
  checklistVersaoId: number;
  checklistModeloId: number;
  checklistModeloCodigo: string;
  checklistModeloNome: string;
  checklistNumeroVersao: number;
}

export interface PlanejamentoPapeleira {
  id: number;
  titulo: string;
  setorId: number;
  setorNome: string;
  setorCodigo: string | null;
  escalaId: number | null;
  tipoServico: TipoServicoPapeleira;
  checklistVersaoId: number;
  checklistModeloId: number;
  checklistModeloCodigo: string;
  checklistModeloNome: string;
  checklistNumeroVersao: number;
  servicos: PlanejamentoServicoItemResponse[];
  supervisorUsuarioId: number;
  supervisorNome: string;
  dataPrevista: string;
  turno: 'MANHA' | 'TARDE' | 'NOITE';
  loteReferencia: string | null;
  observacoes: string | null;
  status: StatusPlanejamentoPapeleira;
  publicadoEm: string | null;
  publicadoPorUsuarioId: number | null;
  motivoCancelamento: string | null;
  canceladoEm: string | null;
  totalDemandas: number;
  demandasPendentes: number;
  demandasProgramadas: number;
  demandasEmExecucao: number;
  demandasConcluidas: number;
  demandasNaoRealizadas: number;
  demandasCanceladas: number;
  papeleirasIgnoradasPorDuplicidade: number;
  demandas: PapeleiraDemanda[];
}

export interface PlanejamentoPapeleiraRequest {
  titulo: string;
  setorId: number;
  escalaId?: number | null;
  criarEscalaAutomatica?: boolean;
  tipoServico?: TipoServicoPapeleira | null;
  checklistVersaoId?: number | null;
  servicos?: PlanejamentoServicoItemRequest[];
  supervisorUsuarioId: number;
  dataPrevista: string;
  turno: 'MANHA' | 'TARDE' | 'NOITE';
  loteReferencia?: string | null;
  observacoes?: string | null;
  incluirTodasAtivasDoSetor?: boolean;
  somenteVencidasOuAVencer?: boolean;
  papeleiraIds?: number[] | null;
  publicarImediatamente?: boolean;
}

export interface PapeleiraDemandaReprogramarRequest {
  dataPrevista: string;
  turno: 'MANHA' | 'TARDE' | 'NOITE';
  supervisorUsuarioId: number;
  motivo: string;
}
