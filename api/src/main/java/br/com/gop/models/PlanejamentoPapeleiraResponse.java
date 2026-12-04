package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PlanejamentoPapeleiraResponse(
	Long id,
	String titulo,
	Long setorId,
	String setorNome,
	String setorCodigo,
	Long escalaId,
	TipoServicoPapeleira tipoServico,
	Long checklistVersaoId,
	Long checklistModeloId,
	String checklistModeloCodigo,
	String checklistModeloNome,
	int checklistNumeroVersao,
	List<PlanejamentoServicoItemResponse> servicos,
	Long supervisorUsuarioId,
	String supervisorNome,
	LocalDate dataPrevista,
	Turno turno,
	String loteReferencia,
	String observacoes,
	StatusPlanejamentoPapeleira status,
	Instant publicadoEm,
	Long publicadoPorUsuarioId,
	String motivoCancelamento,
	Instant canceladoEm,
	int totalDemandas,
	int demandasPendentes,
	int demandasProgramadas,
	int demandasEmExecucao,
	int demandasConcluidas,
	int demandasNaoRealizadas,
	int demandasCanceladas,
	int papeleirasIgnoradasPorDuplicidade,
	List<PapeleiraDemandaResponse> demandas
) {
}
