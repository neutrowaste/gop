package br.com.gop.models;

import jakarta.validation.constraints.Size;

public record PapeleiraInativarRequest(
	@Size(max = 300) String motivo
) {
}
