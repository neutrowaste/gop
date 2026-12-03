package br.com.gop.models;

import java.util.List;

public record PapeleiraImportacaoItemPreviewResponse(
	int indice,
	String codigo,
	String qrCode,
	String endereco,
	String bairro,
	String lote,
	String rpa,
	String codigoContrato,
	Double latitude,
	Double longitude,
	String geomWkt,
	String status,
	boolean foraDoSetor,
	List<String> alertas,
	String erro,
	Long papeleiraExistenteId
) {
}
