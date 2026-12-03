package br.com.gop.models;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChecklistModeloRequest(
	@NotBlank @Size(max = 60) String codigo,
	@NotBlank @Size(max = 160) String nome,
	@Size(max = 400) String descricao,
	@NotNull TipoServicoPapeleira tipoServico,
	@Size(max = 80) String codigoContrato,
	Boolean ativo,
	Boolean preencherItensPadrao
) {
}
