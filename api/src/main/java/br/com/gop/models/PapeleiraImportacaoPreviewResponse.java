package br.com.gop.models;

import java.util.List;

public record PapeleiraImportacaoPreviewResponse(
	String srcDetectado,
	List<String> atributosDisponiveis,
	Long setorId,
	String setorNome,
	int lidos,
	int validos,
	int atualizaveis,
	int duplicados,
	int invalidos,
	int foraDoSetor,
	List<PapeleiraImportacaoItemPreviewResponse> itens
) {
}
