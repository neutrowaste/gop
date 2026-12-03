package br.com.gop.models;

/** Condição calculada de prazo (PAP-001 §08); não substitui o estado da demanda. */
public enum SituacaoPrazoPapeleira {
	NO_PRAZO,
	A_VENCER,
	VENCIDA,
	SEM_PROGRAMACAO
}
