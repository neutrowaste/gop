package br.com.gop.models;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ChecklistVersaoResponse(
	Long id,
	Long modeloId,
	int numeroVersao,
	StatusVersaoChecklist status,
	LocalDate vigenciaInicio,
	LocalDate vigenciaFim,
	Instant publicadaEm,
	Long publicadaPorUsuarioId,
	String observacoes,
	List<ChecklistItemResponse> itens
) {
}
