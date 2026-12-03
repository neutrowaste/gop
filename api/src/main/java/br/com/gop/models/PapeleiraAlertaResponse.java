package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;

public record PapeleiraAlertaResponse(
	Long planoId,
	Long papeleiraId,
	String papeleiraCodigo,
	Long setorId,
	String setorNome,
	TipoServicoPapeleira tipoServico,
	LocalDate proximoVencimento,
	SituacaoPrazoPapeleira situacaoPrazo,
	long diasParaVencimento,
	boolean avisoJaRegistradoNesteCiclo,
	Instant ultimoAvisoEnviadoEm,
	String destinatariosConfigurados
) {
}
