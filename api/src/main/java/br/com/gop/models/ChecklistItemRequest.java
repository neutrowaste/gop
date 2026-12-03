package br.com.gop.models;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChecklistItemRequest(
	@NotNull @Min(1) Integer ordem,
	@NotBlank @Size(max = 60) String codigo,
	@NotBlank @Size(max = 220) String titulo,
	@NotNull TipoRespostaChecklist tipoResposta,
	Boolean obrigatorio,
	ExigenciaEvidenciaChecklist exigenciaEvidencia,
	Boolean geraManutencaoSeNaoConforme,
	@Size(max = 300) String ajuda
) {
}
