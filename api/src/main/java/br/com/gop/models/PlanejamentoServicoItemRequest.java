package br.com.gop.models;

import jakarta.validation.constraints.NotNull;

public record PlanejamentoServicoItemRequest(
	@NotNull TipoServicoPapeleira tipoServico,
	Long checklistVersaoId
) {
}
