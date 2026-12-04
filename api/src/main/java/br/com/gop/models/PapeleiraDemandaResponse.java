package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;

public record PapeleiraDemandaResponse(
	Long id,
	Long planejamentoId,
	String planejamentoTitulo,
	Long escalaId,
	Long papeleiraId,
	String papeleiraCodigo,
	String papeleiraEndereco,
	String papeleiraBairro,
	double latitude,
	double longitude,
	CondicaoFisicaPapeleira condicaoFisica,
	Long setorId,
	String setorNome,
	Long planoServicoId,
	Long checklistVersaoId,
	Long checklistModeloId,
	String checklistModeloNome,
	int checklistNumeroVersao,
	Long supervisorUsuarioId,
	String supervisorNome,
	TipoServicoPapeleira tipoServico,
	LocalDate dataPrevista,
	LocalDate dataVencimento,
	SituacaoPrazoPapeleira situacaoPrazo,
	Turno turno,
	StatusDemandaPapeleira status,
	String motivoReprogramacao,
	Instant reprogramadaEm,
	String motivoCancelamento,
	Instant canceladaEm,
	Instant concluidaEm
) {
}
