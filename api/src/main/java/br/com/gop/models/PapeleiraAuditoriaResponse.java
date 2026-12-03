package br.com.gop.models;

import java.time.Instant;
import java.util.Map;

public record PapeleiraAuditoriaResponse(
	Long id,
	String acao,
	Instant ocorridoEm,
	Long usuarioId,
	String usuarioNome,
	Map<String, Object> payload
) {
}
