package br.com.gop.models;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/**
 * {@code colaboradorIds} é obrigatório para escalas de Varrição (validado no serviço)
 * e opcional para escalas de Papeleiras (operadas por supervisores via celular/GPS, sem Lutocar).
 * Para escalas de Papeleiras (Avulsa ou Frequência), {@code papeleiraServicos}, {@code papeleiraModoSelecao}
 * e {@code papeleiraIds} definem os serviços/checklists publicados e o critério de seleção de pontos.
 */
public record EscalaRequest(
	TipoEscala tipo,
	LocalDate data,
	List<DayOfWeek> diasSemana,
	@NotNull Turno turno,
	@NotNull Long setorId,
	List<@NotNull Long> colaboradorIds,
	@NotNull Long supervisorUsuarioId,
	List<@NotNull Long> trechoIds,
	Boolean ativo,
	ModoSelecaoPapeleira papeleiraModoSelecao,
	List<PlanejamentoServicoItemRequest> papeleiraServicos,
	List<@NotNull Long> papeleiraIds,
	Boolean publicarImediatamente
) {
	public EscalaRequest(
		TipoEscala tipo,
		LocalDate data,
		List<DayOfWeek> diasSemana,
		Turno turno,
		Long setorId,
		List<Long> colaboradorIds,
		Long supervisorUsuarioId,
		List<Long> trechoIds,
		Boolean ativo
	) {
		this(tipo, data, diasSemana, turno, setorId, colaboradorIds, supervisorUsuarioId, trechoIds, ativo, null, null, null, null);
	}
}
