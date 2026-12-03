package br.com.gop.models;

import java.util.List;

public record ChecklistModeloResponse(
	Long id,
	String codigo,
	String nome,
	String descricao,
	TipoServicoPapeleira tipoServico,
	String codigoContrato,
	boolean ativo,
	Integer versaoPublicadaNumero,
	Long versaoPublicadaId,
	List<ChecklistVersaoResponse> versoes
) {
}
