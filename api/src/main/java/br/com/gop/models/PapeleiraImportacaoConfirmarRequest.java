package br.com.gop.models;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PapeleiraImportacaoConfirmarRequest(
	@NotNull Long setorId,
	Boolean atualizarExistentes,
	@NotEmpty List<@Valid Item> itens
) {
	public record Item(
		int indice,
		@NotBlank @Size(max = 80) String codigo,
		@Size(max = 160) String qrCode,
		@NotNull Double latitude,
		@NotNull Double longitude,
		@Size(max = 255) String endereco,
		@Size(max = 120) String bairro,
		@Size(max = 60) String lote,
		@Size(max = 60) String rpa,
		@Size(max = 80) String codigoContrato,
		@Size(max = 500) String observacoes
	) {
	}
}
