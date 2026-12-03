package br.com.gop.models;

public record ChecklistItemResponse(
	Long id,
	int ordem,
	String codigo,
	String titulo,
	TipoRespostaChecklist tipoResposta,
	boolean obrigatorio,
	ExigenciaEvidenciaChecklist exigenciaEvidencia,
	boolean geraManutencaoSeNaoConforme,
	String ajuda
) {
}
