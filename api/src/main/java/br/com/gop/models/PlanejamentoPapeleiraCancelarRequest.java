package br.com.gop.models;

import jakarta.validation.constraints.NotBlank;

public record PlanejamentoPapeleiraCancelarRequest(
	@NotBlank String motivo
) {
}
