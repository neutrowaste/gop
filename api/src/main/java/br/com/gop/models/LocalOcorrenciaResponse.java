package br.com.gop.models;

import java.util.List;

/**
 * Recorte de campo de uma ocorrência de varrição: plano de trechos da escala
 * da ocorrência e a última posição só do ativo que gerou o registro.
 * O mapa operacional completo da empresa continua no painel web.
 */
public record LocalOcorrenciaResponse(
	Long trechoDestaqueId,
	MapaAtivoResponse ativo,
	List<MapaTrechoResponse> trechos
) {
}
