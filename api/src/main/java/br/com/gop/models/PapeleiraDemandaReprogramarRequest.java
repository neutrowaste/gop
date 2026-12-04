package br.com.gop.models;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record PapeleiraDemandaReprogramarRequest(
	@NotNull LocalDate dataPrevista,
	@NotNull Turno turno,
	@NotNull Long supervisorUsuarioId,
	@NotBlank String motivo
) {
}
