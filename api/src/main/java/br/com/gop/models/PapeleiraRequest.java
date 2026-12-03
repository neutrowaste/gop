package br.com.gop.models;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PapeleiraRequest(
	@NotNull Long setorId,
	@NotBlank @Size(max = 80) String codigo,
	@Size(max = 160) String qrCode,
	Double latitude,
	Double longitude,
	String geomWkt,
	@Size(max = 255) String endereco,
	@Size(max = 120) String bairro,
	@Size(max = 60) String lote,
	@Size(max = 60) String rpa,
	@Size(max = 80) String codigoContrato,
	LocalDate dataInstalacao,
	@Size(max = 500) String observacoes,
	Boolean ativo,
	@Size(max = 300) String motivoInativacao
) {
}
