package br.com.gop.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Demanda individual de vistoria/higienização de uma papeleira gerada pela publicação
 * de um {@link PlanejamentoPapeleira} (WEB-14 / WEB-15).
 * O campo {@code chaveDeduplicacao} garante publicação estritamente idempotente por planejamento.
 */
@Getter
@Setter
@Entity
@Table(
	name = "papeleira_demanda",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_papeleira_demanda_empresa_dedup",
		columnNames = {"empresa_id", "chave_deduplicacao"}
	)
)
public class PapeleiraDemanda extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "planejamento_id", nullable = false)
	private PlanejamentoPapeleira planejamento;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "escala_id")
	private Escala escala;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "papeleira_id", nullable = false)
	private Papeleira papeleira;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "plano_servico_id")
	private PapeleiraPlanoServico planoServico;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "checklist_versao_id", nullable = false)
	private ChecklistVersao checklistVersao;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "supervisor_usuario_id", nullable = false)
	private Usuario supervisor;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico = TipoServicoPapeleira.HIGIENIZACAO;

	@Column(name = "data_prevista", nullable = false)
	private LocalDate dataPrevista;

	@Column(name = "data_vencimento")
	private LocalDate dataVencimento;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private Turno turno = Turno.MANHA;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private StatusDemandaPapeleira status = StatusDemandaPapeleira.PENDENTE;

	@Column(name = "chave_deduplicacao", nullable = false, length = 120)
	private String chaveDeduplicacao;

	@Column(name = "motivo_reprogramacao", columnDefinition = "TEXT")
	private String motivoReprogramacao;

	@Column(name = "reprogramada_em")
	private Instant reprogramadaEm;

	@Column(name = "motivo_cancelamento", columnDefinition = "TEXT")
	private String motivoCancelamento;

	@Column(name = "cancelada_em")
	private Instant canceladaEm;

	@Column(name = "concluida_em")
	private Instant concluidaEm;
}
