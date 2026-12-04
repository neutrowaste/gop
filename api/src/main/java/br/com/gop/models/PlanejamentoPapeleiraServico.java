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

/**
 * Vínculo N:1 de serviços e respectivas versões publicadas de checklist em um {@link PlanejamentoPapeleira}.
 * Permite programar mais de um serviço (ex.: Higienização + Vistoria) para a mesma visita em campo,
 * mantendo resultado, checklist e vencimento independentes por serviço (PAP-001 §04).
 */
@Getter
@Setter
@Entity
@Table(
	name = "planejamento_papeleira_servico",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_plan_pap_servico_tipo",
		columnNames = {"planejamento_id", "tipo_servico"}
	)
)
public class PlanejamentoPapeleiraServico extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "planejamento_id", nullable = false)
	private PlanejamentoPapeleira planejamento;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "checklist_versao_id", nullable = false)
	private ChecklistVersao checklistVersao;
}
