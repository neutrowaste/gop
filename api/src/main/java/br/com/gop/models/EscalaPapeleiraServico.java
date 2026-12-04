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
 * Vínculo de serviço e versão publicada de checklist em uma Escala de Papeleiras
 * (tanto avulsa quanto modelo recorrente de frequência).
 */
@Getter
@Setter
@Entity
@Table(
	name = "escala_papeleira_servico",
	uniqueConstraints = @UniqueConstraint(
		name = "uk_escala_papeleira_servico",
		columnNames = {"escala_id", "tipo_servico"}
	)
)
public class EscalaPapeleiraServico extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "escala_id", nullable = false)
	private Escala escala;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "checklist_versao_id", nullable = false)
	private ChecklistVersao checklistVersao;
}
