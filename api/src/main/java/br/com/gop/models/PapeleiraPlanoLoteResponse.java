package br.com.gop.models;

public record PapeleiraPlanoLoteResponse(
	Long setorId,
	String setorNome,
	int papeleirasAtivasNoSetor,
	int planosCriados,
	int planosAtualizados,
	int planosIgnorados
) {
}
