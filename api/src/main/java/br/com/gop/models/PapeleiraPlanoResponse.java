package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;

public record PapeleiraPlanoResponse(
	Long id,
	Long papeleiraId,
	String papeleiraCodigo,
	Long setorId,
	String setorNome,
	String setorCodigo,
	TipoServicoPapeleira tipoServico,
	RegraCicloPapeleira regraCiclo,
	int periodicidadeDias,
	LocalDate vigenciaInicio,
	LocalDate vigenciaFim,
	int diasAvisoPrevio,
	String origemConfiguracao,
	LocalDate ultimaExecucaoValidaEm,
	LocalDate proximoVencimento,
	SituacaoPrazoPapeleira situacaoPrazo,
	long diasParaVencimento,
	Instant ultimoAvisoEnviadoEm,
	boolean ativo
) {
}
