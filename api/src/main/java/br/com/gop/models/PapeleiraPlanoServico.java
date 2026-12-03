package br.com.gop.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Regra de frequência e vencimento por papeleira e tipo de serviço (PAP-001 WEB-06/07/10).
 */
@Getter
@Setter
@Entity
@Table(
	name = "papeleira_plano_servico",
	uniqueConstraints = {
		@UniqueConstraint(
			name = "uk_papeleira_plano_empresa_pap_servico",
			columnNames = {"empresa_id", "papeleira_id", "tipo_servico"}
		)
	},
	indexes = {
		@Index(name = "idx_pap_plano_empresa_vencimento", columnList = "empresa_id,ativo,proximo_vencimento"),
		@Index(name = "idx_pap_plano_papeleira", columnList = "papeleira_id")
	}
)
public class PapeleiraPlanoServico extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "papeleira_id", nullable = false)
	private Papeleira papeleira;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico;

	@Enumerated(EnumType.STRING)
	@Column(name = "regra_ciclo", nullable = false, length = 30)
	private RegraCicloPapeleira regraCiclo = RegraCicloPapeleira.INTERVALO_EXECUCAO;

	@Column(name = "periodicidade_dias", nullable = false)
	private Integer periodicidadeDias;

	@Column(name = "vigencia_inicio", nullable = false)
	private LocalDate vigenciaInicio;

	@Column(name = "vigencia_fim")
	private LocalDate vigenciaFim;

	@Column(name = "dias_aviso_previo", nullable = false)
	private Integer diasAvisoPrevio = 3;

	/** Origem da configuração: INDIVIDUAL ou LOTE_SETOR. */
	@Column(name = "origem_configuracao", nullable = false, length = 40)
	private String origemConfiguracao = "INDIVIDUAL";

	/** Atualizada somente após execução válida do serviço (RN-PAP-06). */
	@Column(name = "ultima_execucao_valida_em")
	private LocalDate ultimaExecucaoValidaEm;

	@Column(name = "proximo_vencimento")
	private LocalDate proximoVencimento;

	/** Controle para não duplicar notificações de aviso no mesmo vencimento (WEB-10 / RN-PAP-11). */
	@Column(name = "ultimo_aviso_enviado_em")
	private Instant ultimoAvisoEnviadoEm;

	@Column(name = "ultimo_aviso_vencimento_ref")
	private LocalDate ultimoAvisoVencimentoRef;

	@Column(nullable = false)
	private boolean ativo = true;
}
