package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;

public record PapeleiraResponse(
	Long id,
	Long setorId,
	String setorNome,
	String setorCodigo,
	String codigo,
	String qrCode,
	double latitude,
	double longitude,
	String geomWkt,
	GeoJsonGeometry geomGeoJson,
	boolean foraDoSetor,
	String endereco,
	String bairro,
	String lote,
	String rpa,
	String codigoContrato,
	LocalDate dataInstalacao,
	CondicaoFisicaPapeleira condicaoFisica,
	String observacoes,
	boolean ativo,
	String motivoInativacao,
	Instant inativadaEm,
	Instant criadoEm,
	Instant atualizadoEm
) {
}
