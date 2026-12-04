package br.com.gop.models;

import jakarta.validation.constraints.NotBlank;

public record PapeleiraDemandaCancelarRequest(
	@NotBlank String motivo
) {
}
