package br.com.gop.models;

/**
 * Critério de seleção de papeleiras em uma escala do módulo Coleta de Papeleiras
 * (tanto avulsa quanto modelo recorrente de frequência).
 */
public enum ModoSelecaoPapeleira {
	TODAS_ATIVAS,
	VENCIDAS_A_VENCER,
	MANUAL
}
