package br.com.gop.models;

import java.util.List;

public record PapeleiraPaginaResponse(
	List<PapeleiraResponse> itens,
	int pagina,
	int tamanho,
	long totalElementos,
	int totalPaginas
) {
}
