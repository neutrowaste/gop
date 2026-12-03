package br.com.gop.models;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record PapeleiraPlanoLoteSetorRequest(
	@NotNull Long setorId,
	@NotNull TipoServicoPapeleira tipoServico,
	@NotNull RegraCicloPapeleira regraCiclo,
	@NotNull @Min(1) @Max(365) Integer periodicidadeDias,
	@NotNull LocalDate vigenciaInicio,
	LocalDate vigenciaFim,
	@Min(0) @Max(60) Integer diasAvisoPrevio,
	Boolean sobrescreverExistentes
) {
}
