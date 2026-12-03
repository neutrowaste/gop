package br.com.gop.models;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record ChecklistVersaoRequest(
	LocalDate vigenciaInicio,
	LocalDate vigenciaFim,
	@Size(max = 400) String observacoes,
	List<@Valid ChecklistItemRequest> itens
) {
}
