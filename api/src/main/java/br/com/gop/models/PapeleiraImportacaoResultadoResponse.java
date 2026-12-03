package br.com.gop.models;

import java.util.List;

public record PapeleiraImportacaoResultadoResponse(
	int recebidos,
	int incluidos,
	int atualizados,
	int rejeitados,
	List<Item> itens
) {
	public record Item(
		int indice,
		String codigo,
		String qrCode,
		String status,
		Long papeleiraId,
		String detalhe
	) {
	}
}
