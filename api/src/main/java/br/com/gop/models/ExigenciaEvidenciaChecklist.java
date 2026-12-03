package br.com.gop.models;

/** Regra de exigência de foto/evidência em um item do checklist (PAP-001 WEB-08). */
public enum ExigenciaEvidenciaChecklist {
	NENHUMA,
	SEMPRE,
	QUANDO_SIM,
	QUANDO_NAO_CONFORME,
	QUANDO_DANO
}
