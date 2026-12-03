package br.com.gop.models;

/** Ciclo de vida de uma versão de checklist (PAP-001 WEB-09). Versões PUBLICADA/ARQUIVADA são imutáveis. */
public enum StatusVersaoChecklist {
	RASCUNHO,
	PUBLICADA,
	ARQUIVADA
}
