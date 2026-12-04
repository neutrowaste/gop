package br.com.gop.models;

public record PlanejamentoServicoItemResponse(
	TipoServicoPapeleira tipoServico,
	Long checklistVersaoId,
	Long checklistModeloId,
	String checklistModeloCodigo,
	String checklistModeloNome,
	int checklistNumeroVersao
) {
}
