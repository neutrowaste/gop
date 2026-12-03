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

/**
 * Modelo de checklist de Papeleiras (PAP-001 WEB-08).
 * Suas revisões vivem em {@link ChecklistVersao}, garantindo imutabilidade das execuções históricas.
 */
@Getter
@Setter
@Entity
@Table(
	name = "checklist_modelo",
	uniqueConstraints = {
		@UniqueConstraint(name = "uk_checklist_modelo_empresa_codigo", columnNames = {"empresa_id", "codigo"})
	},
	indexes = {
		@Index(name = "idx_checklist_modelo_empresa_servico", columnList = "empresa_id,tipo_servico,ativo")
	}
)
public class ChecklistModelo extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@Column(nullable = false, length = 60)
	private String codigo;

	@Column(nullable = false, length = 160)
	private String nome;

	@Column(length = 400)
	private String descricao;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_servico", nullable = false, length = 30)
	private TipoServicoPapeleira tipoServico;

	@Column(name = "codigo_contrato", length = 80)
	private String codigoContrato;

	@Column(nullable = false)
	private boolean ativo = true;
}
