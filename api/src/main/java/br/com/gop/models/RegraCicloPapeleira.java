package br.com.gop.models;

/** Política de cálculo do próximo vencimento (PAP-001 WEB-07). */
public enum RegraCicloPapeleira {
	/** Conta periodicidadeDias a partir da última execução válida (tentativa não realizada não renova). */
	INTERVALO_EXECUCAO,
	/** Calendário fixo de ciclos a partir de vigenciaInicio avançando de periodicidadeDias em periodicidadeDias. */
	CICLO_FIXO
}
