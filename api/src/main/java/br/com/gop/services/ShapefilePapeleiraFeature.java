package br.com.gop.services;

import org.locationtech.jts.geom.Point;

import java.util.List;

public record ShapefilePapeleiraFeature(
	int indice,
	String codigo,
	String qrCode,
	String endereco,
	String bairro,
	String lote,
	String rpa,
	String codigoContrato,
	Point geom,
	String erroGeometria
) {
	public record Leitura(
		String srcDetectado,
		List<String> atributosDisponiveis,
		List<ShapefilePapeleiraFeature> features
	) {
	}

	public record MapeamentoAtributos(
		String codigo,
		String qrCode,
		String endereco,
		String bairro,
		String lote,
		String rpa,
		String codigoContrato
	) {
		public static MapeamentoAtributos padrao() {
			return new MapeamentoAtributos(null, null, null, null, null, null, null);
		}
	}
}
