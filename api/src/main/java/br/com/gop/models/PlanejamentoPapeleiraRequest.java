package br.com.gop.models;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Permite informar múltiplos serviços/checklists em {@code servicos} (ex.: Higienização + Vistoria
 * na mesma visita) ou manter o par simples {@code tipoServico} + {@code checklistVersaoId}.
 */
public record PlanejamentoPapeleiraRequest(
	@NotBlank @Size(max = 160) String titulo,
	@NotNull Long setorId,
	Long escalaId,
	Boolean criarEscalaAutomatica,
	TipoServicoPapeleira tipoServico,
	Long checklistVersaoId,
	@Valid List<PlanejamentoServicoItemRequest> servicos,
	@NotNull Long supervisorUsuarioId,
	@NotNull LocalDate dataPrevista,
	@NotNull Turno turno,
	@Size(max = 60) String loteReferencia,
	String observacoes,
	Boolean incluirTodasAtivasDoSetor,
	Boolean somenteVencidasOuAVencer,
	List<@NotNull Long> papeleiraIds,
	Boolean publicarImediatamente
) {
}
